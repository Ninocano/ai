package com.example.core.ai

/**
 * All 10 AI functional categories supported by CAPKIDI.
 */
enum class AICategory(
    val displayName: String,
    val description: String
) {
    TEXT(
        displayName = "Text",
        description = "General conversational assistant & daily tasks"
    ),
    REASONING(
        displayName = "Reasoning",
        description = "Deep analytical thinking, logic, & problem solving"
    ),
    TOOL(
        displayName = "Tool",
        description = "Function & structured action calling"
    ),
    VISION(
        displayName = "Vision",
        description = "Image understanding & visual question answering"
    ),
    NOTIFICATION(
        displayName = "Notification",
        description = "Smart notification triage & quick context classification"
    ),
    RESEARCH(
        displayName = "Research",
        description = "In-depth synthesis & multi-source research"
    ),
    SUMMARY(
        displayName = "Summary",
        description = "Concise text & article summarization"
    ),
    MEMORY(
        displayName = "Memory",
        description = "Long-term personal context extraction & recall"
    ),
    STT(
        displayName = "Speech To Text",
        description = "Audio transcription & speech recognition"
    ),
    TTS(
        displayName = "Text To Speech",
        description = "Natural voice synthesis output"
    );

    /**
     * Minimum required capabilities for a model assigned to this category.
     */
    fun requiredCapabilities(): Set<ModelCapability> = when (this) {
        TEXT -> setOf(ModelCapability.TEXT_INPUT, ModelCapability.TEXT_OUTPUT)
        REASONING -> setOf(ModelCapability.TEXT_INPUT, ModelCapability.TEXT_OUTPUT)
        TOOL -> setOf(
            ModelCapability.TEXT_INPUT,
            ModelCapability.TEXT_OUTPUT,
            ModelCapability.TOOL_CALLING
        )
        VISION -> setOf(
            ModelCapability.TEXT_INPUT,
            ModelCapability.IMAGE_INPUT,
            ModelCapability.TEXT_OUTPUT
        )
        NOTIFICATION -> setOf(ModelCapability.TEXT_INPUT, ModelCapability.TEXT_OUTPUT)
        RESEARCH -> setOf(ModelCapability.TEXT_INPUT, ModelCapability.TEXT_OUTPUT)
        SUMMARY -> setOf(ModelCapability.TEXT_INPUT, ModelCapability.TEXT_OUTPUT)
        MEMORY -> setOf(
            ModelCapability.TEXT_INPUT,
            ModelCapability.TEXT_OUTPUT,
            ModelCapability.STRUCTURED_OUTPUT
        )
        STT -> setOf(ModelCapability.AUDIO_INPUT, ModelCapability.TEXT_OUTPUT)
        TTS -> setOf(ModelCapability.TEXT_INPUT, ModelCapability.AUDIO_OUTPUT)
    }
}

/**
 * Capability flags describing what a specific AI model supports.
 */
enum class ModelCapability(val displayName: String) {
    TEXT_INPUT("Text Input"),
    TEXT_OUTPUT("Text Output"),
    IMAGE_INPUT("Image Input"),
    AUDIO_INPUT("Audio Input"),
    AUDIO_OUTPUT("Audio Output"),
    TOOL_CALLING("Tool Calling"),
    STRUCTURED_OUTPUT("Structured Output"),
    STREAMING("Streaming")
}

/**
 * Supported AI Provider types in CAPKIDI Step 2.
 */
enum class ProviderType(
    val displayName: String,
    val defaultBaseUrl: String,
    val defaultKeyAlias: String
) {
    OPENROUTER(
        displayName = "OpenRouter",
        defaultBaseUrl = "https://openrouter.ai/api/v1",
        defaultKeyAlias = "provider_key_openrouter"
    ),
    GEMINI(
        displayName = "Gemini",
        defaultBaseUrl = "https://generativelanguage.googleapis.com/v1beta/openai",
        defaultKeyAlias = "provider_key_gemini"
    ),
    CUSTOM_API(
        displayName = "Custom API",
        defaultBaseUrl = "https://api.openai.com/v1",
        defaultKeyAlias = "provider_key_custom_api"
    )
}

/**
 * Routing slot priority inside each [AICategory].
 */
enum class SlotPriority(val displayName: String) {
    PRIMARY("Primary"),
    FALLBACK("Fallback"),
    BACKUP("Backup")
}

/**
 * Authentication header mechanism for providers (especially Custom API).
 */
enum class AuthType(val displayName: String) {
    BEARER_TOKEN("Bearer Token"),
    X_API_KEY("X-API-Key Header")
}

/**
 * Global configuration for an AI Provider (Base URL, key reference, auth scheme).
 */
data class ProviderConfig(
    val providerType: ProviderType,
    val baseUrl: String = providerType.defaultBaseUrl,
    val apiKeyRef: String = providerType.defaultKeyAlias,
    val authType: AuthType = AuthType.BEARER_TOKEN,
    val enabled: Boolean = true,
    val defaultTestModelId: String = ""
)

/**
 * Configuration for one routing slot (PRIMARY, FALLBACK, or BACKUP) within an [AICategory].
 */
data class ModelSlotConfig(
    val category: AICategory,
    val priority: SlotPriority,
    val provider: ProviderType,
    val modelId: String,
    val baseUrl: String,
    val apiKeyRef: String,
    val enabled: Boolean,
    val capabilities: Set<ModelCapability>
) {
    fun slotKeyAlias(): String =
        "slot_key_${category.name.lowercase()}_${priority.name.lowercase()}"
}

/**
 * Holds PRIMARY, FALLBACK, and BACKUP slot configurations for a single [AICategory].
 */
data class CategoryModelGroup(
    val category: AICategory,
    val primary: ModelSlotConfig,
    val fallback: ModelSlotConfig,
    val backup: ModelSlotConfig
) {
    fun orderedSlots(): List<ModelSlotConfig> = listOf(primary, fallback, backup)

    fun slot(priority: SlotPriority): ModelSlotConfig = when (priority) {
        SlotPriority.PRIMARY -> primary
        SlotPriority.FALLBACK -> fallback
        SlotPriority.BACKUP -> backup
    }
}

/**
 * Heuristic & explicit metadata helper for OpenRouter and multi-provider model capabilities.
 * Detects missing capabilities and produces clear user-facing warnings without assuming all
 * OpenRouter models share identical capabilities.
 */
object CapabilityInspector {

    /**
     * Infers default capabilities from a user-entered [modelId] so users get sensible defaults,
     * while still allowing explicit capability toggles per slot.
     */
    fun inferCapabilitiesFromModelId(
        modelId: String,
        category: AICategory
    ): Set<ModelCapability> {
        val lower = modelId.trim().lowercase()
        if (lower.isEmpty()) {
            return category.requiredCapabilities() + ModelCapability.STREAMING
        }

        val caps = mutableSetOf<ModelCapability>()

        val isTtsModel = lower.contains("tts") ||
            lower.contains("elevenlabs") ||
            lower.contains("kokoro") ||
            lower.contains("voice")
        val isSttModel = lower.contains("whisper") ||
            lower.contains("stt") ||
            lower.contains("deepgram") ||
            lower.contains("transcribe")

        if (isTtsModel) {
            caps.add(ModelCapability.TEXT_INPUT)
            caps.add(ModelCapability.AUDIO_OUTPUT)
            return caps
        }

        if (isSttModel) {
            caps.add(ModelCapability.AUDIO_INPUT)
            caps.add(ModelCapability.TEXT_OUTPUT)
            return caps
        }

        // Standard LLM / multimodal chat models
        caps.add(ModelCapability.TEXT_INPUT)
        caps.add(ModelCapability.TEXT_OUTPUT)
        caps.add(ModelCapability.STREAMING)

        // Vision / image input heuristic detection
        val supportsVision = lower.contains("vision") ||
            lower.contains("vl") ||
            lower.contains("gemini") ||
            lower.contains("gpt-4o") ||
            lower.contains("claude-3") ||
            lower.contains("pixtral") ||
            lower.contains("llava")
        if (supportsVision) {
            caps.add(ModelCapability.IMAGE_INPUT)
        }

        // Audio input detection for multimodal audio models
        val supportsAudioIn = lower.contains("audio") ||
            lower.contains("gemini-1.5") ||
            lower.contains("gemini-2") ||
            lower.contains("gpt-4o-audio")
        if (supportsAudioIn) {
            caps.add(ModelCapability.AUDIO_INPUT)
        }

        // Tool calling & structured output detection
        val isReasoningOnly = lower.contains("r1") || lower.contains("qwq")
        if (!isReasoningOnly) {
            caps.add(ModelCapability.TOOL_CALLING)
            caps.add(ModelCapability.STRUCTURED_OUTPUT)
        }

        return caps
    }

    /**
     * Checks if [slot] satisfies all capabilities required by its [AICategory] (plus heuristic
     * checks on [ModelSlotConfig.modelId]) and returns a human-readable Indonesian warning if any
     * capability is missing.
     */
    fun getCapabilityWarning(slot: ModelSlotConfig): String? {
        val required = slot.category.requiredCapabilities()
        val effectiveCaps = if (slot.modelId.isNotBlank()) {
            slot.capabilities.intersect(
                inferCapabilitiesFromModelId(slot.modelId, slot.category) + slot.capabilities
            )
        } else {
            slot.capabilities
        }

        val heuristicCaps = if (slot.modelId.isNotBlank()) {
            inferCapabilitiesFromModelId(slot.modelId, slot.category)
        } else {
            slot.capabilities
        }

        // Check both explicit slot capability flags and model ID compatibility
        val missingExplicit = required - effectiveCaps
        val missingHeuristic = if (slot.modelId.isNotBlank()) {
            required - (slot.capabilities.intersect(heuristicCaps))
        } else {
            emptySet()
        }

        val allMissing = missingExplicit + missingHeuristic
        if (allMissing.isEmpty()) return null

        return when {
            ModelCapability.IMAGE_INPUT in allMissing ->
                "Model ini tidak terdeteksi mendukung image input."
            ModelCapability.AUDIO_INPUT in allMissing ->
                "Model ini tidak terdeteksi mendukung audio input (STT)."
            ModelCapability.AUDIO_OUTPUT in allMissing ->
                "Model ini tidak terdeteksi mendukung audio output (TTS)."
            ModelCapability.TOOL_CALLING in allMissing ->
                "Model ini tidak terdeteksi mendukung tool calling."
            ModelCapability.STRUCTURED_OUTPUT in allMissing ->
                "Model ini tidak terdeteksi mendukung structured output."
            else ->
                "Model ini belum memiliki capability: ${allMissing.joinToString { it.displayName }}."
        }
    }
}
