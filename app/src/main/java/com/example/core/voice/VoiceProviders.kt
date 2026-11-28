package com.example.core.voice

import com.example.core.ai.AuthType
import com.example.core.ai.ProviderType
import com.example.core.ai.SlotPriority

/**
 * Request parameters for a single STT provider call.
 */
data class STTProviderRequest(
    val audioPayload: AudioRecordingPayload,
    val modelId: String,
    val baseUrl: String,
    val apiKey: String,
    val authType: AuthType = AuthType.BEARER_TOKEN,
    val language: String = "id"
)

/**
 * Request parameters for a single TTS provider call.
 */
data class TTSProviderRequest(
    val text: String,
    val modelId: String,
    val baseUrl: String,
    val apiKey: String,
    val authType: AuthType = AuthType.BEARER_TOKEN,
    val language: String = "id",
    val voiceName: String = "alloy",
    val speed: Float = 1.0f,
    val pitch: Float = 1.0f
)

/**
 * Abstraction for Speech-To-Text providers (OpenRouter, Gemini, Custom API).
 */
interface SpeechToTextProvider {
    val providerType: ProviderType

    suspend fun transcribe(request: STTProviderRequest): TranscriptionResult
}

/**
 * Abstraction for Text-To-Speech providers (OpenRouter, Gemini, Custom API).
 */
interface TextToSpeechProvider {
    val providerType: ProviderType

    suspend fun synthesize(request: TTSProviderRequest): SpeechSynthesisResult
}

/**
 * Privacy-preserving voice logger.
 *
 * STRICT PRIVACY RULES (STEP 4):
 * - NEVER log raw audio bytes
 * - NEVER log full sensitive transcriptions
 * - NEVER log API keys or Authorization headers
 */
object SafeVoiceLogger {

    data class VoiceLogEntry(
        val timestampMs: Long,
        val operation: String,
        val slot: SlotPriority?,
        val provider: ProviderType?,
        val modelId: String,
        val latencyMs: Long,
        val success: Boolean,
        val errorType: VoiceErrorType?,
        val safeSummary: String
    )

    private val recentLogs = ArrayDeque<VoiceLogEntry>(40)

    @Synchronized
    fun logVoiceAttempt(
        operation: String,
        slot: SlotPriority?,
        provider: ProviderType?,
        modelId: String,
        latencyMs: Long,
        success: Boolean,
        errorType: VoiceErrorType? = null,
        safeSummary: String = ""
    ) {
        val sanitizedSummary = sanitizeSummary(safeSummary)
        val entry = VoiceLogEntry(
            timestampMs = System.currentTimeMillis(),
            operation = operation,
            slot = slot,
            provider = provider,
            modelId = modelId.ifBlank { "(unset)" },
            latencyMs = latencyMs,
            success = success,
            errorType = errorType,
            safeSummary = sanitizedSummary
        )
        if (recentLogs.size >= 40) {
            recentLogs.removeFirst()
        }
        recentLogs.addLast(entry)
    }

    @Synchronized
    fun getRecentLogs(): List<VoiceLogEntry> = recentLogs.toList()

    @Synchronized
    fun clearLogs() {
        recentLogs.clear()
    }

    private fun sanitizeSummary(input: String): String {
        return input
            .replace(Regex("(sk-[A-Za-z0-9_-]{6,})"), "[REDACTED_KEY]")
            .replace(Regex("(AIza[A-Za-z0-9_-]{6,})"), "[REDACTED_KEY]")
            .replace(Regex("(?i)(bearer\\s+[A-Za-z0-9._-]+)"), "Bearer [REDACTED]")
            .take(120)
    }
}
