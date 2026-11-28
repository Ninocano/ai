package com.example.core.ai

/**
 * Token usage metadata returned by an AI provider.
 */
data class AIUsage(
    val promptTokens: Int = 0,
    val completionTokens: Int = 0,
    val totalTokens: Int = 0
)

/**
 * Audit trace for a single slot attempt (PRIMARY, FALLBACK, or BACKUP) during [AIEngine] routing.
 */
data class SlotAttemptRecord(
    val priority: SlotPriority,
    val provider: ProviderType,
    val modelId: String,
    val success: Boolean,
    val latencyMs: Long,
    val error: AIError? = null
)

/**
 * Unified AI response model returned by [AIEngine].
 */
data class AIResponse(
    val success: Boolean,
    val text: String,
    val provider: ProviderType?,
    val model: String,
    val usage: AIUsage? = null,
    val error: AIError? = null,
    val rawResponse: String? = null,
    val latencyMs: Long = 0L,
    val usedSlot: SlotPriority? = null,
    val attempts: List<SlotAttemptRecord> = emptyList()
)

/**
 * Sealed result wrapper for safe error handling across [AIProvider], [AIEngine], and [AIRepository].
 */
sealed interface AIResult {
    val response: AIResponse

    data class Success(
        override val response: AIResponse
    ) : AIResult

    data class Failure(
        val error: AIError,
        override val response: AIResponse
    ) : AIResult
}

/**
 * Streaming state emissions for progressive AI responses ("Thinking..." -> chunks -> complete).
 */
sealed interface AIStreamChunk {
    data class Thinking(
        val slotPriority: SlotPriority,
        val provider: ProviderType,
        val modelId: String
    ) : AIStreamChunk

    data class Delta(
        val textChunk: String,
        val accumulatedText: String,
        val provider: ProviderType,
        val modelId: String
    ) : AIStreamChunk

    data class Completed(
        val response: AIResponse
    ) : AIStreamChunk

    data class Failed(
        val error: AIError,
        val response: AIResponse
    ) : AIStreamChunk
}
