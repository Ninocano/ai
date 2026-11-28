package com.example.core.ai

/**
 * Single conversation message inside an [AIRequest].
 */
data class AIMessage(
    val role: String, // "system", "user", "assistant"
    val content: String
)

/**
 * Tool specification metadata for future tool-calling workflows.
 */
data class AIToolDefinition(
    val name: String,
    val description: String,
    val parametersSchemaJson: String = "{}"
)

/**
 * Privacy policy gate evaluated by [AIPrivacyGuard] before any external AI call.
 *
 * In STEP 2, only standard text prompts are permitted; notifications, camera images,
 * microphone audio, and personal memory are strictly blocked from automatic transmission.
 */
data class AIPrivacyPolicy(
    val allowExternalText: Boolean = true,
    val allowNotificationContent: Boolean = true,
    val allowCameraImage: Boolean = true,
    val allowMicrophoneAudio: Boolean = true,
    val allowPersonalMemory: Boolean = false
)

/**
 * Unified AI request payload processed by [AIEngine].
 */
data class AIRequest(
    val category: AICategory = AICategory.TEXT,
    val messages: List<AIMessage>,
    val systemPrompt: String? = null,
    val temperature: Double = 0.7,
    val maxTokens: Int = 512,
    val image: ByteArray? = null,
    val audio: ByteArray? = null,
    val tools: List<AIToolDefinition> = emptyList(),
    val structuredOutput: Boolean = false,
    val stream: Boolean = false,
    val containsNotificationData: Boolean = false,
    val containsPersonalMemoryData: Boolean = false
) {
    /**
     * Determines all capabilities required to execute this specific [AIRequest].
     */
    fun requiredCapabilities(): Set<ModelCapability> {
        val caps = mutableSetOf<ModelCapability>()
        caps.addAll(category.requiredCapabilities())
        if (messages.any { it.content.isNotBlank() }) {
            caps.add(ModelCapability.TEXT_INPUT)
        }
        if (image != null) {
            caps.add(ModelCapability.IMAGE_INPUT)
        }
        if (audio != null) {
            caps.add(ModelCapability.AUDIO_INPUT)
        }
        if (tools.isNotEmpty()) {
            caps.add(ModelCapability.TOOL_CALLING)
        }
        if (structuredOutput) {
            caps.add(ModelCapability.STRUCTURED_OUTPUT)
        }
        if (stream) {
            caps.add(ModelCapability.STREAMING)
        }
        return caps
    }
}
