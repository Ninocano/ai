package com.example.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.core.ai.AICategory
import com.example.core.ai.AIEngine
import com.example.core.ai.AIEngineConfigSource
import com.example.core.ai.AIError
import com.example.core.ai.AIProvider
import com.example.core.ai.AIRequest
import com.example.core.ai.AIResponse
import com.example.core.ai.AIResult
import com.example.core.ai.AIStreamChunk
import com.example.core.ai.AuthType
import com.example.core.ai.CapabilityInspector
import com.example.core.ai.CategoryModelGroup
import com.example.core.ai.ModelCapability
import com.example.core.ai.ModelSlotConfig
import com.example.core.ai.ProviderConfig
import com.example.core.ai.ProviderType
import com.example.core.ai.SafeAILogger
import com.example.core.ai.SlotPriority
import com.example.data.ai.CustomApiProvider
import com.example.data.ai.GeminiProvider
import com.example.data.ai.OpenRouterProvider
import com.example.data.security.SecureApiKeyStorage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException

private val Context.aiConfigDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "capkidi_ai_engine_config"
)

/**
 * Snapshot of all non-secret AI configurations (Providers + 10 Category Model Groups).
 * API keys are NEVER stored here; they live exclusively in [SecureApiKeyStorage].
 */
data class AIConfigurationSnapshot(
    val providers: Map<ProviderType, ProviderConfig>,
    val categories: Map<AICategory, CategoryModelGroup>
)

/**
 * Repository coordinating AI configuration persistence, [SecureApiKeyStorage],
 * [AIEngine] execution, and connection testing.
 *
 * Architecture flow:
 * UI -> ViewModel -> AIRepository -> AIEngine -> AIProvider -> API
 */
class AIRepository(
    private val context: Context,
    val secureApiKeyStorage: SecureApiKeyStorage,
    private val providersMap: Map<ProviderType, AIProvider> = mapOf(
        ProviderType.OPENROUTER to OpenRouterProvider(),
        ProviderType.GEMINI to GeminiProvider(),
        ProviderType.CUSTOM_API to CustomApiProvider()
    )
) : AIEngineConfigSource {

    private object Keys {
        val PROVIDERS_JSON = stringPreferencesKey("providers_config_json_v2")
        val CATEGORIES_JSON = stringPreferencesKey("categories_config_json_v2")
    }

    val aiEngine: AIEngine = AIEngine(
        providers = providersMap,
        configSource = this
    )

    val configurationFlow: Flow<AIConfigurationSnapshot> = context.aiConfigDataStore.data
        .catch { e ->
            if (e is IOException) emit(emptyPreferences()) else throw e
        }
        .map { prefs ->
            val providers = parseProvidersJson(prefs[Keys.PROVIDERS_JSON])
            val categories = parseCategoriesJson(prefs[Keys.CATEGORIES_JSON], providers)
            AIConfigurationSnapshot(
                providers = providers,
                categories = categories
            )
        }

    override suspend fun getCategoryGroup(category: AICategory): CategoryModelGroup {
        val snapshot = configurationFlow.first()
        return snapshot.categories[category] ?: defaultCategoryGroup(category, snapshot.providers)
    }

    override suspend fun getProviderConfig(providerType: ProviderType): ProviderConfig {
        val snapshot = configurationFlow.first()
        return snapshot.providers[providerType] ?: ProviderConfig(providerType = providerType)
    }

    /**
     * Resolves the decrypted API key for a [ModelSlotConfig].
     * First checks if a slot-specific API key override exists in [SecureApiKeyStorage];
     * if not, falls back to the selected [ProviderType]'s global API key in [SecureApiKeyStorage].
     */
    override fun resolveApiKey(
        slot: ModelSlotConfig,
        providerConfig: ProviderConfig
    ): String? {
        val slotSpecificKey = secureApiKeyStorage.getApiKey(slot.apiKeyRef)
        if (!slotSpecificKey.isNullOrBlank()) {
            return slotSpecificKey
        }
        val slotAliasKey = secureApiKeyStorage.getApiKey(slot.slotKeyAlias())
        if (!slotAliasKey.isNullOrBlank()) {
            return slotAliasKey
        }
        return secureApiKeyStorage.getApiKey(providerConfig.apiKeyRef)
            ?: secureApiKeyStorage.getApiKey(slot.provider.defaultKeyAlias)
    }

    /**
     * Executes an [AIRequest] through [AIEngine] with automatic `PRIMARY` -> `FALLBACK` -> `BACKUP`
     * routing and capability validation.
     */
    suspend fun executeRequest(request: AIRequest, timeoutMs: Long = 25_000L): AIResult {
        return aiEngine.execute(request = request, timeoutMs = timeoutMs)
    }

    /**
     * Executes a streaming [AIRequest] through [AIEngine].
     */
    fun streamRequest(request: AIRequest, timeoutMs: Long = 30_000L): Flow<AIStreamChunk> {
        return aiEngine.stream(request = request, timeoutMs = timeoutMs)
    }

    /**
     * Updates a [ProviderConfig] (Base URL, AuthType, Enabled, Default Test Model ID).
     */
    suspend fun updateProviderConfig(updated: ProviderConfig) {
        context.aiConfigDataStore.edit { prefs ->
            val current = parseProvidersJson(prefs[Keys.PROVIDERS_JSON]).toMutableMap()
            current[updated.providerType] = updated
            prefs[Keys.PROVIDERS_JSON] = serializeProvidersJson(current)
        }
    }

    /**
     * Updates a single [ModelSlotConfig] (`PRIMARY`, `FALLBACK`, or `BACKUP`) inside an [AICategory].
     */
    suspend fun updateModelSlotConfig(updatedSlot: ModelSlotConfig) {
        context.aiConfigDataStore.edit { prefs ->
            val providers = parseProvidersJson(prefs[Keys.PROVIDERS_JSON])
            val categories = parseCategoriesJson(prefs[Keys.CATEGORIES_JSON], providers).toMutableMap()
            val group = categories[updatedSlot.category]
                ?: defaultCategoryGroup(updatedSlot.category, providers)

            val newGroup = when (updatedSlot.priority) {
                SlotPriority.PRIMARY -> group.copy(primary = updatedSlot)
                SlotPriority.FALLBACK -> group.copy(fallback = updatedSlot)
                SlotPriority.BACKUP -> group.copy(backup = updatedSlot)
            }
            categories[updatedSlot.category] = newGroup
            prefs[Keys.CATEGORIES_JSON] = serializeCategoriesJson(categories)
        }
    }

    /**
     * Saves or updates an API key securely inside [SecureApiKeyStorage].
     */
    fun saveApiKey(alias: String, plainApiKey: String) {
        secureApiKeyStorage.saveApiKey(alias, plainApiKey)
    }

    /**
     * Deletes an API key from [SecureApiKeyStorage].
     */
    fun deleteApiKey(alias: String) {
        secureApiKeyStorage.deleteApiKey(alias)
    }

    /**
     * Tests connection directly against a specific [ModelSlotConfig].
     */
    suspend fun testSlotConnection(slot: ModelSlotConfig): AIResult {
        val startMs = System.currentTimeMillis()
        val providerConfig = getProviderConfig(slot.provider)
        val providerImpl = providersMap[slot.provider]
            ?: return AIResult.Failure(
                error = AIError.ProviderError("Provider tidak ditemukan."),
                response = AIResponse(
                    success = false,
                    text = "",
                    provider = slot.provider,
                    model = slot.modelId
                )
            )

        val apiKey = resolveApiKey(slot, providerConfig).orEmpty()
        if (apiKey.isBlank()) {
            val err = AIError.AuthenticationError(
                userMessage = "API key untuk ${slot.provider.displayName} belum diatur.",
                providerName = slot.provider.displayName
            )
            return AIResult.Failure(
                error = err,
                response = AIResponse(
                    success = false,
                    text = "",
                    provider = slot.provider,
                    model = slot.modelId,
                    error = err
                )
            )
        }

        if (slot.modelId.isBlank()) {
            val err = AIError.InvalidRequestError(
                userMessage = "Masukkan Model ID terlebih dahulu sebelum Test Connection."
            )
            return AIResult.Failure(
                error = err,
                response = AIResponse(
                    success = false,
                    text = "",
                    provider = slot.provider,
                    model = "",
                    error = err
                )
            )
        }

        val targetBaseUrl = slot.baseUrl.ifBlank { providerConfig.baseUrl }
        val result = providerImpl.testConnection(
            baseUrl = targetBaseUrl,
            apiKey = apiKey,
            modelId = slot.modelId,
            authType = providerConfig.authType
        )
        val latency = System.currentTimeMillis() - startMs
        SafeAILogger.logAttempt(
            category = slot.category,
            slot = slot.priority,
            provider = slot.provider,
            modelId = slot.modelId,
            latencyMs = latency,
            success = result is AIResult.Success,
            error = (result as? AIResult.Failure)?.error
        )
        return result
    }

    /**
     * Tests connection for a global [ProviderConfig] in the Providers settings screen.
     * Uses [probeModelId] or the user's configured Primary TEXT model for that provider.
     */
    suspend fun testProviderConnection(
        providerConfig: ProviderConfig,
        probeModelId: String
    ): AIResult {
        val providerImpl = providersMap[providerConfig.providerType]
            ?: return AIResult.Failure(
                error = AIError.ProviderError("Provider tidak ditemukan."),
                response = AIResponse(
                    success = false,
                    text = "",
                    provider = providerConfig.providerType,
                    model = probeModelId
                )
            )

        val apiKey = secureApiKeyStorage.getApiKey(providerConfig.apiKeyRef).orEmpty()
        if (apiKey.isBlank()) {
            val err = AIError.AuthenticationError(
                userMessage = "API key untuk ${providerConfig.providerType.displayName} belum disimpan.",
                providerName = providerConfig.providerType.displayName
            )
            return AIResult.Failure(
                error = err,
                response = AIResponse(
                    success = false,
                    text = "",
                    provider = providerConfig.providerType,
                    model = probeModelId,
                    error = err
                )
            )
        }

        // Resolve model ID to test with: user-supplied probeModelId -> configured TEXT slot for this provider -> sensible default fallback
        val effectiveModelId = probeModelId.trim().ifBlank {
            val textGroup = getCategoryGroup(AICategory.TEXT)
            textGroup.orderedSlots()
                .firstOrNull { it.provider == providerConfig.providerType && it.modelId.isNotBlank() }
                ?.modelId
                .orEmpty()
        }

        if (effectiveModelId.isBlank()) {
            val err = AIError.InvalidRequestError(
                userMessage = "Masukkan Model ID pada kolom Test Model ID atau di menu AI Models untuk menguji koneksi ${providerConfig.providerType.displayName}."
            )
            return AIResult.Failure(
                error = err,
                response = AIResponse(
                    success = false,
                    text = "",
                    provider = providerConfig.providerType,
                    model = "",
                    error = err
                )
            )
        }

        val startMs = System.currentTimeMillis()
        val result = providerImpl.testConnection(
            baseUrl = providerConfig.baseUrl,
            apiKey = apiKey,
            modelId = effectiveModelId,
            authType = providerConfig.authType
        )
        val latency = System.currentTimeMillis() - startMs
        SafeAILogger.logAttempt(
            category = AICategory.TEXT,
            slot = SlotPriority.PRIMARY,
            provider = providerConfig.providerType,
            modelId = effectiveModelId,
            latencyMs = latency,
            success = result is AIResult.Success,
            error = (result as? AIResult.Failure)?.error
        )
        return result
    }

    private fun parseProvidersJson(rawJson: String?): Map<ProviderType, ProviderConfig> {
        val defaults = ProviderType.entries.associateWith { type ->
            ProviderConfig(
                providerType = type,
                baseUrl = type.defaultBaseUrl,
                apiKeyRef = type.defaultKeyAlias,
                authType = AuthType.BEARER_TOKEN,
                enabled = true,
                defaultTestModelId = ""
            )
        }.toMutableMap()

        if (rawJson.isNullOrBlank()) return defaults

        return try {
            val root = JSONObject(rawJson)
            for (type in ProviderType.entries) {
                val obj = root.optJSONObject(type.name) ?: continue
                val baseUrl = obj.optString("baseUrl", type.defaultBaseUrl).ifBlank {
                    type.defaultBaseUrl
                }
                val authTypeName = obj.optString("authType", AuthType.BEARER_TOKEN.name)
                val authType = AuthType.entries.firstOrNull { it.name == authTypeName }
                    ?: AuthType.BEARER_TOKEN
                val enabled = obj.optBoolean("enabled", true)
                val testModel = obj.optString("defaultTestModelId", "")
                defaults[type] = ProviderConfig(
                    providerType = type,
                    baseUrl = baseUrl,
                    apiKeyRef = type.defaultKeyAlias,
                    authType = authType,
                    enabled = enabled,
                    defaultTestModelId = testModel
                )
            }
            defaults
        } catch (_: Exception) {
            defaults
        }
    }

    private fun serializeProvidersJson(map: Map<ProviderType, ProviderConfig>): String {
        val root = JSONObject()
        map.forEach { (type, cfg) ->
            root.put(
                type.name,
                JSONObject().apply {
                    put("baseUrl", cfg.baseUrl)
                    put("authType", cfg.authType.name)
                    put("enabled", cfg.enabled)
                    put("defaultTestModelId", cfg.defaultTestModelId)
                }
            )
        }
        return root.toString()
    }

    private fun parseCategoriesJson(
        rawJson: String?,
        providers: Map<ProviderType, ProviderConfig>
    ): Map<AICategory, CategoryModelGroup> {
        val defaults = AICategory.entries.associateWith { category ->
            defaultCategoryGroup(category, providers)
        }.toMutableMap()

        if (rawJson.isNullOrBlank()) return defaults

        return try {
            val root = JSONObject(rawJson)
            for (category in AICategory.entries) {
                val catObj = root.optJSONObject(category.name) ?: continue
                val defaultGroup = defaults.getValue(category)
                val primary = parseSlotJson(
                    category = category,
                    priority = SlotPriority.PRIMARY,
                    obj = catObj.optJSONObject(SlotPriority.PRIMARY.name),
                    fallbackSlot = defaultGroup.primary
                )
                val fallback = parseSlotJson(
                    category = category,
                    priority = SlotPriority.FALLBACK,
                    obj = catObj.optJSONObject(SlotPriority.FALLBACK.name),
                    fallbackSlot = defaultGroup.fallback
                )
                val backup = parseSlotJson(
                    category = category,
                    priority = SlotPriority.BACKUP,
                    obj = catObj.optJSONObject(SlotPriority.BACKUP.name),
                    fallbackSlot = defaultGroup.backup
                )
                defaults[category] = CategoryModelGroup(
                    category = category,
                    primary = primary,
                    fallback = fallback,
                    backup = backup
                )
            }
            defaults
        } catch (_: Exception) {
            defaults
        }
    }

    private fun parseSlotJson(
        category: AICategory,
        priority: SlotPriority,
        obj: JSONObject?,
        fallbackSlot: ModelSlotConfig
    ): ModelSlotConfig {
        if (obj == null) return fallbackSlot
        val providerName = obj.optString("provider", fallbackSlot.provider.name)
        val provider = ProviderType.entries.firstOrNull { it.name == providerName }
            ?: fallbackSlot.provider
        val modelId = obj.optString("modelId", fallbackSlot.modelId)
        val baseUrl = obj.optString("baseUrl", provider.defaultBaseUrl)
            .ifBlank { provider.defaultBaseUrl }
        val apiKeyRef = obj.optString("apiKeyRef", fallbackSlot.apiKeyRef)
            .ifBlank { fallbackSlot.slotKeyAlias() }
        val enabled = obj.optBoolean("enabled", fallbackSlot.enabled)

        val capsArray = obj.optJSONArray("capabilities")
        val caps = if (capsArray != null && capsArray.length() > 0) {
            val set = mutableSetOf<ModelCapability>()
            for (i in 0 until capsArray.length()) {
                val name = capsArray.optString(i)
                ModelCapability.entries.firstOrNull { it.name == name }?.let { set.add(it) }
            }
            set.ifEmpty { fallbackSlot.capabilities }
        } else {
            CapabilityInspector.inferCapabilitiesFromModelId(modelId, category)
        }

        return ModelSlotConfig(
            category = category,
            priority = priority,
            provider = provider,
            modelId = modelId,
            baseUrl = baseUrl,
            apiKeyRef = apiKeyRef,
            enabled = enabled,
            capabilities = caps
        )
    }

    private fun serializeCategoriesJson(map: Map<AICategory, CategoryModelGroup>): String {
        val root = JSONObject()
        map.forEach { (category, group) ->
            val catObj = JSONObject()
            for (slot in group.orderedSlots()) {
                val capsArr = JSONArray()
                slot.capabilities.forEach { capsArr.put(it.name) }
                catObj.put(
                    slot.priority.name,
                    JSONObject().apply {
                        put("provider", slot.provider.name)
                        put("modelId", slot.modelId)
                        put("baseUrl", slot.baseUrl)
                        put("apiKeyRef", slot.apiKeyRef)
                        put("enabled", slot.enabled)
                        put("capabilities", capsArr)
                    }
                )
            }
            root.put(category.name, catObj)
        }
        return root.toString()
    }

    private fun defaultCategoryGroup(
        category: AICategory,
        providers: Map<ProviderType, ProviderConfig>
    ): CategoryModelGroup {
        val defaultCaps = category.requiredCapabilities() + ModelCapability.STREAMING
        val openRouterUrl = providers[ProviderType.OPENROUTER]?.baseUrl
            ?: ProviderType.OPENROUTER.defaultBaseUrl
        val customApiUrl = providers[ProviderType.CUSTOM_API]?.baseUrl
            ?: ProviderType.CUSTOM_API.defaultBaseUrl

        // Per specification:
        // PRIMARY: OpenRouter, user-defined modelId
        // FALLBACK: OpenRouter, user-defined modelId
        // BACKUP: Custom API, user-defined modelId
        return CategoryModelGroup(
            category = category,
            primary = ModelSlotConfig(
                category = category,
                priority = SlotPriority.PRIMARY,
                provider = ProviderType.OPENROUTER,
                modelId = "",
                baseUrl = openRouterUrl,
                apiKeyRef = "slot_key_${category.name.lowercase()}_primary",
                enabled = true,
                capabilities = defaultCaps
            ),
            fallback = ModelSlotConfig(
                category = category,
                priority = SlotPriority.FALLBACK,
                provider = ProviderType.OPENROUTER,
                modelId = "",
                baseUrl = openRouterUrl,
                apiKeyRef = "slot_key_${category.name.lowercase()}_fallback",
                enabled = true,
                capabilities = defaultCaps
            ),
            backup = ModelSlotConfig(
                category = category,
                priority = SlotPriority.BACKUP,
                provider = ProviderType.CUSTOM_API,
                modelId = "",
                baseUrl = customApiUrl,
                apiKeyRef = "slot_key_${category.name.lowercase()}_backup",
                enabled = false,
                capabilities = defaultCaps
            )
        )
    }
}
