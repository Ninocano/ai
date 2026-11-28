package com.example.core.ai

import android.util.Log
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Abstraction for any AI Provider (OpenRouter, Gemini, Custom OpenAI-compatible API).
 * UI and ViewModels never interact with [AIProvider] directly; they call `AIRepository` -> `AIEngine`.
 */
interface AIProvider {
    val providerType: ProviderType

    suspend fun execute(
        request: AIRequest,
        slotConfig: ModelSlotConfig,
        apiKey: String,
        authType: AuthType = AuthType.BEARER_TOKEN,
        timeoutMs: Long = 25_000L
    ): AIResult

    fun stream(
        request: AIRequest,
        slotConfig: ModelSlotConfig,
        apiKey: String,
        authType: AuthType = AuthType.BEARER_TOKEN,
        timeoutMs: Long = 35_000L
    ): Flow<AIStreamChunk>

    suspend fun testConnection(
        baseUrl: String,
        apiKey: String,
        modelId: String,
        authType: AuthType = AuthType.BEARER_TOKEN,
        timeoutMs: Long = 15_000L
    ): AIResult
}

/**
 * Privacy gate that determines whether an [AIRequest] is permitted to be transmitted
 * to an external AI provider.
 *
 * In STEP 2, notifications, camera images, microphone audio, and personal memory are blocked
 * by default until their respective privacy modules are enabled in later steps.
 */
class AIPrivacyGuard(
    private val policyProvider: () -> AIPrivacyPolicy = { AIPrivacyPolicy() }
) {
    fun validateRequest(request: AIRequest): AIError? {
        val policy = policyProvider()
        if (!policy.allowExternalText) {
            return AIError.InvalidRequestError(
                userMessage = "Pengiriman data ke AI eksternal dinonaktifkan oleh pengaturan privasi."
            )
        }
        if (request.image != null && !policy.allowCameraImage) {
            return AIError.InvalidRequestError(
                userMessage = "Privasi: Pengiriman gambar kamera belum diizinkan pada tahap ini."
            )
        }
        if (request.audio != null && !policy.allowMicrophoneAudio) {
            return AIError.InvalidRequestError(
                userMessage = "Privasi: Pengiriman audio mikrofon belum diizinkan pada tahap ini."
            )
        }
        if (request.containsNotificationData && !policy.allowNotificationContent) {
            return AIError.InvalidRequestError(
                userMessage = "Privasi: Pengiriman konten notifikasi pribadi diblokir."
            )
        }
        if (request.containsPersonalMemoryData && !policy.allowPersonalMemory) {
            return AIError.InvalidRequestError(
                userMessage = "Privasi: Pengiriman memori personal diblokir pada tahap ini."
            )
        }
        return null
    }
}

/**
 * Safe audit log entry that NEVER contains API keys, authentication headers,
 * sensitive user messages, or private notification content.
 */
data class SafeAILogEntry(
    val timestampMs: Long,
    val category: String,
    val slot: String,
    val provider: String,
    val model: String,
    val latencyMs: Long,
    val success: Boolean,
    val errorType: String? = null
)

/**
 * Privacy-preserving logger for AI requests.
 *
 * Strictly logs ONLY:
 * - request category
 * - provider
 * - model
 * - latency
 * - success/failure
 * - error type
 *
 * NEVER logs API keys, user prompt text, notification content, or auth headers.
 */
object SafeAILogger {
    private const val TAG = "CapkidiSafeAI"
    private const val MAX_LOG_ENTRIES = 40

    private val _recentLogs = MutableStateFlow<List<SafeAILogEntry>>(emptyList())
    val recentLogs: StateFlow<List<SafeAILogEntry>> = _recentLogs.asStateFlow()

    fun logAttempt(
        category: AICategory,
        slot: SlotPriority,
        provider: ProviderType,
        modelId: String,
        latencyMs: Long,
        success: Boolean,
        error: AIError? = null
    ) {
        val safeModelId = sanitizeIdentifier(modelId)
        val entry = SafeAILogEntry(
            timestampMs = System.currentTimeMillis(),
            category = category.name,
            slot = slot.name,
            provider = provider.displayName,
            model = safeModelId,
            latencyMs = latencyMs,
            success = success,
            errorType = error?.typeName
        )

        val updated = (listOf(entry) + _recentLogs.value).take(MAX_LOG_ENTRIES)
        _recentLogs.value = updated

        val summary = buildString {
            append("category=").append(entry.category)
            append(" slot=").append(entry.slot)
            append(" provider=").append(entry.provider)
            append(" model=").append(entry.model)
            append(" latencyMs=").append(entry.latencyMs)
            append(" success=").append(entry.success)
            if (entry.errorType != null) {
                append(" errorType=").append(entry.errorType)
            }
        }
        try {
            Log.i(TAG, summary)
        } catch (_: Exception) {
            // Ignored in local unit test JVM when android.util.Log is stubbed
        }
    }

    fun clearLogs() {
        _recentLogs.value = emptyList()
    }

    private fun sanitizeIdentifier(raw: String): String {
        val trimmed = raw.trim()
        // Guard against accidental API key paste into modelId field
        if (trimmed.startsWith("sk-") || trimmed.startsWith("AIza") || trimmed.length > 90) {
            return "[REDACTED_MODEL_ID]"
        }
        return trimmed.ifEmpty { "(unset)" }
    }
}
