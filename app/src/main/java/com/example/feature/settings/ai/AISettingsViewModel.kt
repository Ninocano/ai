package com.example.feature.settings.ai

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.ai.AICategory
import com.example.core.ai.AIResult
import com.example.core.ai.AuthType
import com.example.core.ai.CapabilityInspector
import com.example.core.ai.CategoryModelGroup
import com.example.core.ai.ModelCapability
import com.example.core.ai.ModelSlotConfig
import com.example.core.ai.ProviderConfig
import com.example.core.ai.ProviderType
import com.example.core.ai.SlotPriority
import com.example.data.repository.AIConfigurationSnapshot
import com.example.data.repository.AIRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ConnectionTestFeedback(
    val targetId: String,
    val isRunning: Boolean = false,
    val success: Boolean? = null,
    val message: String = "",
    val latencyMs: Long = 0L,
    val modelUsed: String = ""
)

data class AISettingsUiState(
    val snapshot: AIConfigurationSnapshot = AIConfigurationSnapshot(
        providers = emptyMap(),
        categories = emptyMap()
    ),
    val maskedKeys: Map<String, String> = emptyMap(),
    val selectedCategory: AICategory = AICategory.TEXT,
    val testFeedback: ConnectionTestFeedback? = null,
    val statusNotice: String? = null
) {
    fun getMaskedKeyForProvider(providerType: ProviderType): String {
        return maskedKeys[providerType.defaultKeyAlias].orEmpty()
    }

    fun getMaskedKeyForSlot(slot: ModelSlotConfig): String {
        val slotMasked = maskedKeys[slot.apiKeyRef]
            ?: maskedKeys[slot.slotKeyAlias()]
        if (!slotMasked.isNullOrBlank()) return slotMasked
        val providerMasked = maskedKeys[slot.provider.defaultKeyAlias]
        return if (!providerMasked.isNullOrBlank()) {
            "$providerMasked (Inherited from ${slot.provider.displayName})"
        } else {
            ""
        }
    }

    fun hasDedicatedSlotKey(slot: ModelSlotConfig): Boolean {
        return maskedKeys.containsKey(slot.apiKeyRef) || maskedKeys.containsKey(slot.slotKeyAlias())
    }
}

class AISettingsViewModel(
    private val aiRepository: AIRepository
) : ViewModel() {

    private val _selectedCategory = MutableStateFlow(AICategory.TEXT)
    private val _testFeedback = MutableStateFlow<ConnectionTestFeedback?>(null)
    private val _statusNotice = MutableStateFlow<String?>(null)
    private var activeTestJob: Job? = null

    val uiState: StateFlow<AISettingsUiState> = combine(
        aiRepository.configurationFlow,
        aiRepository.secureApiKeyStorage.maskedKeysFlow,
        _selectedCategory,
        _testFeedback,
        _statusNotice
    ) { snapshot, maskedKeys, selectedCat, testFeedback, notice ->
        AISettingsUiState(
            snapshot = snapshot,
            maskedKeys = maskedKeys,
            selectedCategory = selectedCat,
            testFeedback = testFeedback,
            statusNotice = notice
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AISettingsUiState()
    )

    fun selectCategory(category: AICategory) {
        _selectedCategory.value = category
    }

    fun dismissNotice() {
        _statusNotice.value = null
    }

    // ---- PROVIDER SETTINGS ACTIONS ----

    fun updateProviderConfig(
        providerType: ProviderType,
        baseUrl: String,
        authType: AuthType,
        enabled: Boolean,
        defaultTestModelId: String
    ) {
        viewModelScope.launch {
            val updated = ProviderConfig(
                providerType = providerType,
                baseUrl = baseUrl.trim().ifBlank { providerType.defaultBaseUrl },
                apiKeyRef = providerType.defaultKeyAlias,
                authType = authType,
                enabled = enabled,
                defaultTestModelId = defaultTestModelId.trim()
            )
            aiRepository.updateProviderConfig(updated)
            _statusNotice.value = "Konfigurasi ${providerType.displayName} disimpan."
        }
    }

    fun saveProviderApiKey(providerType: ProviderType, rawApiKey: String) {
        val trimmed = rawApiKey.trim()
        if (trimmed.isEmpty()) {
            _statusNotice.value = "Masukkan API key terlebih dahulu."
            return
        }
        aiRepository.saveApiKey(providerType.defaultKeyAlias, trimmed)
        _statusNotice.value =
            "API key ${providerType.displayName} disimpan secara aman di Android Keystore."
    }

    fun deleteProviderApiKey(providerType: ProviderType) {
        aiRepository.deleteApiKey(providerType.defaultKeyAlias)
        _statusNotice.value = "API key ${providerType.displayName} dihapus."
    }

    fun testProviderConnection(providerConfig: ProviderConfig, probeModelId: String) {
        activeTestJob?.cancel()
        val targetId = "provider_${providerConfig.providerType.name}"
        activeTestJob = viewModelScope.launch {
            _testFeedback.value = ConnectionTestFeedback(
                targetId = targetId,
                isRunning = true,
                message = "Menguji koneksi ke ${providerConfig.providerType.displayName}..."
            )
            val start = System.currentTimeMillis()
            val result = aiRepository.testProviderConnection(
                providerConfig = providerConfig,
                probeModelId = probeModelId
            )
            val elapsed = System.currentTimeMillis() - start
            when (result) {
                is AIResult.Success -> {
                    _testFeedback.value = ConnectionTestFeedback(
                        targetId = targetId,
                        isRunning = false,
                        success = true,
                        message = "Koneksi Berhasil! Respons: \"${result.response.text.take(80)}\"",
                        latencyMs = elapsed,
                        modelUsed = result.response.model
                    )
                }
                is AIResult.Failure -> {
                    _testFeedback.value = ConnectionTestFeedback(
                        targetId = targetId,
                        isRunning = false,
                        success = false,
                        message = result.error.userMessage,
                        latencyMs = elapsed,
                        modelUsed = result.response.model
                    )
                }
            }
        }
    }

    // ---- AI MODELS SLOT ACTIONS ----

    fun updateSlot(
        slot: ModelSlotConfig,
        newProvider: ProviderType = slot.provider,
        newModelId: String = slot.modelId,
        newBaseUrl: String = slot.baseUrl,
        newEnabled: Boolean = slot.enabled,
        newCapabilities: Set<ModelCapability>? = null
    ) {
        viewModelScope.launch {
            val resolvedCapabilities = newCapabilities
                ?: if (newModelId.trim() != slot.modelId.trim() && newModelId.isNotBlank()) {
                    CapabilityInspector.inferCapabilitiesFromModelId(newModelId, slot.category)
                } else {
                    slot.capabilities
                }

            val resolvedBaseUrl = if (newProvider != slot.provider &&
                newBaseUrl == slot.provider.defaultBaseUrl
            ) {
                newProvider.defaultBaseUrl
            } else {
                newBaseUrl.trim().ifBlank { newProvider.defaultBaseUrl }
            }

            val updatedSlot = slot.copy(
                provider = newProvider,
                modelId = newModelId.trim(),
                baseUrl = resolvedBaseUrl,
                enabled = newEnabled,
                capabilities = resolvedCapabilities
            )
            aiRepository.updateModelSlotConfig(updatedSlot)
        }
    }

    fun toggleSlotCapability(slot: ModelSlotConfig, capability: ModelCapability) {
        val current = slot.capabilities.toMutableSet()
        if (current.contains(capability)) {
            if (current.size > 1) current.remove(capability)
        } else {
            current.add(capability)
        }
        updateSlot(slot = slot, newCapabilities = current)
    }

    fun saveSlotApiKey(slot: ModelSlotConfig, rawApiKey: String) {
        val trimmed = rawApiKey.trim()
        if (trimmed.isEmpty()) {
            _statusNotice.value = "Masukkan API key terlebih dahulu."
            return
        }
        aiRepository.saveApiKey(slot.slotKeyAlias(), trimmed)
        // Also save to the selected provider's global key if the provider doesn't have one yet,
        // making setup seamless whether the user enters the key in Providers or AI Models.
        if (!aiRepository.secureApiKeyStorage.hasApiKey(slot.provider.defaultKeyAlias)) {
            aiRepository.saveApiKey(slot.provider.defaultKeyAlias, trimmed)
        }
        _statusNotice.value =
            "API key untuk ${slot.category.displayName} (${slot.priority.displayName}) disimpan di Keystore."
    }

    fun deleteSlotApiKey(slot: ModelSlotConfig) {
        aiRepository.deleteApiKey(slot.slotKeyAlias())
        aiRepository.deleteApiKey(slot.apiKeyRef)
        _statusNotice.value =
            "Override API key untuk ${slot.category.displayName} (${slot.priority.displayName}) dihapus."
    }

    fun testSlotConnection(slot: ModelSlotConfig) {
        activeTestJob?.cancel()
        val targetId = "slot_${slot.category.name}_${slot.priority.name}"
        activeTestJob = viewModelScope.launch {
            _testFeedback.value = ConnectionTestFeedback(
                targetId = targetId,
                isRunning = true,
                message = "Menguji ${slot.priority.displayName} (${slot.provider.displayName} • ${slot.modelId})..."
            )
            val start = System.currentTimeMillis()
            val result = aiRepository.testSlotConnection(slot)
            val elapsed = System.currentTimeMillis() - start
            when (result) {
                is AIResult.Success -> {
                    _testFeedback.value = ConnectionTestFeedback(
                        targetId = targetId,
                        isRunning = false,
                        success = true,
                        message = "Koneksi Berhasil! Respons: \"${result.response.text.take(80)}\"",
                        latencyMs = elapsed,
                        modelUsed = result.response.model
                    )
                }
                is AIResult.Failure -> {
                    _testFeedback.value = ConnectionTestFeedback(
                        targetId = targetId,
                        isRunning = false,
                        success = false,
                        message = result.error.userMessage,
                        latencyMs = elapsed,
                        modelUsed = result.response.model
                    )
                }
            }
        }
    }

    fun getCategoryGroupOrDefault(category: AICategory): CategoryModelGroup? {
        return uiState.value.snapshot.categories[category]
    }

    fun getProviderConfigOrDefault(providerType: ProviderType): ProviderConfig {
        return uiState.value.snapshot.providers[providerType]
            ?: ProviderConfig(providerType = providerType)
    }

    class Factory(
        private val aiRepository: AIRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return AISettingsViewModel(aiRepository) as T
        }
    }
}
