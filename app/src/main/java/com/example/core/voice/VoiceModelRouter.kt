package com.example.core.voice

import com.example.core.ai.AICategory
import com.example.core.ai.AIEngineConfigSource
import com.example.core.ai.CapabilityInspector
import com.example.core.ai.ModelCapability
import com.example.core.ai.ModelSlotConfig
import com.example.core.ai.ProviderType
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Routes STT ([AICategory.STT]) and TTS ([AICategory.TTS]) requests across
 * `PRIMARY` -> `FALLBACK` -> `BACKUP` slots with strict capability validation.
 *
 * Important rules enforced:
 * 1. Never assumes all OpenRouter models support voice.
 * 2. Before invoking an STT slot, verifies `AUDIO_INPUT` capability (both explicit slot flags
 *    and model ID compatibility). If unsupported, returns [VoiceErrorType.STT_UNSUPPORTED] with
 *    `"Model STT yang dipilih tidak mendukung audio input."` and falls back to the next slot.
 * 3. Before invoking a TTS slot, verifies `AUDIO_OUTPUT` capability. If unsupported, returns
 *    [VoiceErrorType.TTS_UNSUPPORTED] with `"Model TTS yang dipilih tidak mendukung audio output."`
 *    and falls back to the next slot.
 * 4. Performs automatic failover on network error, timeout, invalid API key, rate limit,
 *    unsupported audio capability, malformed response, or provider error.
 * 5. Never falls back if a slot succeeds.
 */
class VoiceModelRouter(
    private val configSource: AIEngineConfigSource,
    private val sttProviders: Map<ProviderType, SpeechToTextProvider>,
    private val ttsProviders: Map<ProviderType, TextToSpeechProvider>
) {

    /**
     * Checks whether [slot] supports [ModelCapability.AUDIO_INPUT] for STT.
     */
    fun supportsAudioInput(slot: ModelSlotConfig): Boolean {
        if (ModelCapability.AUDIO_INPUT !in slot.capabilities) {
            return false
        }
        val trimmedId = slot.modelId.trim()
        if (trimmedId.isEmpty()) return false
        val inferred = CapabilityInspector.inferCapabilitiesFromModelId(trimmedId, AICategory.STT)
        return ModelCapability.AUDIO_INPUT in inferred
    }

    /**
     * Checks whether [slot] supports [ModelCapability.AUDIO_OUTPUT] for TTS.
     */
    fun supportsAudioOutput(slot: ModelSlotConfig): Boolean {
        if (ModelCapability.AUDIO_OUTPUT !in slot.capabilities) {
            return false
        }
        val trimmedId = slot.modelId.trim()
        if (trimmedId.isEmpty()) return false
        val inferred = CapabilityInspector.inferCapabilitiesFromModelId(trimmedId, AICategory.TTS)
        return ModelCapability.AUDIO_OUTPUT in inferred
    }

    /**
     * Routes an audio recording through `STT PRIMARY` -> `STT FALLBACK` -> `STT BACKUP`.
     */
    suspend fun routeSpeechToText(
        audioPayload: AudioRecordingPayload,
        language: String = "id",
        timeoutMs: Long = 20_000L
    ): TranscriptionResult {
        val startMs = System.currentTimeMillis()
        val group = configSource.getCategoryGroup(AICategory.STT)
        val attempts = mutableListOf<VoiceSlotAttempt>()
        var lastError: VoiceError? = null

        val candidateSlots = group.orderedSlots().filter { it.enabled && it.modelId.isNotBlank() }
        if (candidateSlots.isEmpty()) {
            val err = VoiceError(
                type = VoiceErrorType.STT_FAILED,
                message = "Belum ada model STT (Primary/Fallback/Backup) yang dikonfigurasi di Settings -> AI Models -> Speech To Text."
            )
            return TranscriptionResult(
                success = false,
                text = "",
                language = language,
                durationMs = audioPayload.durationMs,
                latencyMs = System.currentTimeMillis() - startMs,
                attempts = attempts,
                error = err
            )
        }

        for ((index, slot) in candidateSlots.withIndex()) {
            val slotStart = System.currentTimeMillis()

            // 1. Validate AUDIO_INPUT capability before making network call
            if (!supportsAudioInput(slot)) {
                val errMsg = "Model STT yang dipilih tidak mendukung audio input."
                val err = VoiceError(
                    type = VoiceErrorType.STT_UNSUPPORTED,
                    message = errMsg,
                    provider = slot.provider,
                    modelId = slot.modelId
                )
                lastError = err
                val slotLatency = System.currentTimeMillis() - slotStart
                attempts.add(
                    VoiceSlotAttempt(
                        slot = slot.priority,
                        provider = slot.provider,
                        modelId = slot.modelId,
                        success = false,
                        latencyMs = slotLatency,
                        errorType = VoiceErrorType.STT_UNSUPPORTED,
                        errorMessage = errMsg
                    )
                )
                SafeVoiceLogger.logVoiceAttempt(
                    operation = "STT",
                    slot = slot.priority,
                    provider = slot.provider,
                    modelId = slot.modelId,
                    latencyMs = slotLatency,
                    success = false,
                    errorType = VoiceErrorType.STT_UNSUPPORTED,
                    safeSummary = errMsg
                )
                continue
            }

            // 2. Check provider & API key availability
            val providerConfig = configSource.getProviderConfig(slot.provider)
            if (!providerConfig.enabled) {
                val err = VoiceError(
                    type = VoiceErrorType.PROVIDER_ERROR,
                    message = "Provider ${slot.provider.displayName} sedang dinonaktifkan.",
                    provider = slot.provider,
                    modelId = slot.modelId
                )
                lastError = err
                attempts.add(
                    VoiceSlotAttempt(
                        slot = slot.priority,
                        provider = slot.provider,
                        modelId = slot.modelId,
                        success = false,
                        latencyMs = System.currentTimeMillis() - slotStart,
                        errorType = err.type,
                        errorMessage = err.message
                    )
                )
                continue
            }

            val sttProvider = sttProviders[slot.provider]
            if (sttProvider == null) {
                val err = VoiceError(
                    type = VoiceErrorType.PROVIDER_ERROR,
                    message = "STT Provider ${slot.provider.displayName} tidak terdaftar.",
                    provider = slot.provider,
                    modelId = slot.modelId
                )
                lastError = err
                attempts.add(
                    VoiceSlotAttempt(
                        slot = slot.priority,
                        provider = slot.provider,
                        modelId = slot.modelId,
                        success = false,
                        latencyMs = System.currentTimeMillis() - slotStart,
                        errorType = err.type,
                        errorMessage = err.message
                    )
                )
                continue
            }

            val apiKey = configSource.resolveApiKey(slot, providerConfig).orEmpty()
            val targetBaseUrl = slot.baseUrl.ifBlank { providerConfig.baseUrl }

            val request = STTProviderRequest(
                audioPayload = audioPayload,
                modelId = slot.modelId.trim(),
                baseUrl = targetBaseUrl,
                apiKey = apiKey,
                authType = providerConfig.authType,
                language = language
            )

            val rawResult = withTimeoutOrNull(timeoutMs) {
                sttProvider.transcribe(request)
            }

            val slotLatency = System.currentTimeMillis() - slotStart

            if (rawResult == null) {
                val timeoutError = VoiceError(
                    type = VoiceErrorType.TIMEOUT,
                    message = "Permintaan STT ke ${slot.provider.displayName} (${slot.modelId}) timeout.",
                    provider = slot.provider,
                    modelId = slot.modelId
                )
                lastError = timeoutError
                attempts.add(
                    VoiceSlotAttempt(
                        slot = slot.priority,
                        provider = slot.provider,
                        modelId = slot.modelId,
                        success = false,
                        latencyMs = slotLatency,
                        errorType = VoiceErrorType.TIMEOUT,
                        errorMessage = timeoutError.message
                    )
                )
                SafeVoiceLogger.logVoiceAttempt(
                    operation = "STT",
                    slot = slot.priority,
                    provider = slot.provider,
                    modelId = slot.modelId,
                    latencyMs = slotLatency,
                    success = false,
                    errorType = VoiceErrorType.TIMEOUT,
                    safeSummary = timeoutError.message
                )
                continue
            }

            if (rawResult.success && rawResult.text.isNotBlank()) {
                attempts.add(
                    VoiceSlotAttempt(
                        slot = slot.priority,
                        provider = slot.provider,
                        modelId = slot.modelId,
                        success = true,
                        latencyMs = slotLatency
                    )
                )
                SafeVoiceLogger.logVoiceAttempt(
                    operation = "STT",
                    slot = slot.priority,
                    provider = slot.provider,
                    modelId = slot.modelId,
                    latencyMs = slotLatency,
                    success = true,
                    safeSummary = "STT transcribed (${rawResult.text.length} chars)"
                )
                return rawResult.copy(
                    provider = slot.provider,
                    model = slot.modelId,
                    slotUsed = slot.priority,
                    fallbackUsed = index > 0,
                    latencyMs = System.currentTimeMillis() - startMs,
                    attempts = attempts.toList(),
                    error = null
                )
            } else {
                val err = rawResult.error ?: VoiceError(
                    type = VoiceErrorType.STT_FAILED,
                    message = "STT gagal menghasilkan teks dari ${slot.provider.displayName}.",
                    provider = slot.provider,
                    modelId = slot.modelId
                )
                lastError = err
                attempts.add(
                    VoiceSlotAttempt(
                        slot = slot.priority,
                        provider = slot.provider,
                        modelId = slot.modelId,
                        success = false,
                        latencyMs = slotLatency,
                        errorType = err.type,
                        errorMessage = err.message
                    )
                )
                SafeVoiceLogger.logVoiceAttempt(
                    operation = "STT",
                    slot = slot.priority,
                    provider = slot.provider,
                    modelId = slot.modelId,
                    latencyMs = slotLatency,
                    success = false,
                    errorType = err.type,
                    safeSummary = err.message
                )
            }
        }

        val finalError = lastError ?: VoiceError(
            type = VoiceErrorType.STT_FAILED,
            message = "Semua slot STT (Primary, Fallback, Backup) gagal memproses audio."
        )
        return TranscriptionResult(
            success = false,
            text = "",
            language = language,
            durationMs = audioPayload.durationMs,
            latencyMs = System.currentTimeMillis() - startMs,
            fallbackUsed = attempts.size > 1,
            attempts = attempts.toList(),
            error = finalError
        )
    }

    /**
     * Routes text synthesis through `TTS PRIMARY` -> `TTS FALLBACK` -> `TTS BACKUP`.
     */
    suspend fun routeTextToSpeech(
        text: String,
        language: String = "id",
        voiceName: String = "Nova",
        speed: Float = 1.0f,
        pitch: Float = 1.0f,
        timeoutMs: Long = 20_000L
    ): SpeechSynthesisResult {
        val startMs = System.currentTimeMillis()
        val trimmedText = text.trim()
        if (trimmedText.isEmpty()) {
            return SpeechSynthesisResult(
                success = false,
                text = "",
                error = VoiceError(
                    type = VoiceErrorType.TTS_FAILED,
                    message = "Teks untuk TTS tidak boleh kosong."
                )
            )
        }

        val group = configSource.getCategoryGroup(AICategory.TTS)
        val attempts = mutableListOf<VoiceSlotAttempt>()
        var lastError: VoiceError? = null

        val candidateSlots = group.orderedSlots().filter { it.enabled && it.modelId.isNotBlank() }
        if (candidateSlots.isEmpty()) {
            val err = VoiceError(
                type = VoiceErrorType.TTS_FAILED,
                message = "Belum ada model TTS (Primary/Fallback/Backup) yang dikonfigurasi di Settings -> AI Models -> Text To Speech."
            )
            return SpeechSynthesisResult(
                success = false,
                text = trimmedText,
                latencyMs = System.currentTimeMillis() - startMs,
                attempts = attempts,
                error = err
            )
        }

        for ((index, slot) in candidateSlots.withIndex()) {
            val slotStart = System.currentTimeMillis()

            // 1. Validate AUDIO_OUTPUT capability before sending network request
            if (!supportsAudioOutput(slot)) {
                val errMsg = "Model TTS yang dipilih tidak mendukung audio output."
                val err = VoiceError(
                    type = VoiceErrorType.TTS_UNSUPPORTED,
                    message = errMsg,
                    provider = slot.provider,
                    modelId = slot.modelId
                )
                lastError = err
                val slotLatency = System.currentTimeMillis() - slotStart
                attempts.add(
                    VoiceSlotAttempt(
                        slot = slot.priority,
                        provider = slot.provider,
                        modelId = slot.modelId,
                        success = false,
                        latencyMs = slotLatency,
                        errorType = VoiceErrorType.TTS_UNSUPPORTED,
                        errorMessage = errMsg
                    )
                )
                SafeVoiceLogger.logVoiceAttempt(
                    operation = "TTS",
                    slot = slot.priority,
                    provider = slot.provider,
                    modelId = slot.modelId,
                    latencyMs = slotLatency,
                    success = false,
                    errorType = VoiceErrorType.TTS_UNSUPPORTED,
                    safeSummary = errMsg
                )
                continue
            }

            // 2. Check provider & API key
            val providerConfig = configSource.getProviderConfig(slot.provider)
            if (!providerConfig.enabled) {
                val err = VoiceError(
                    type = VoiceErrorType.PROVIDER_ERROR,
                    message = "Provider ${slot.provider.displayName} sedang dinonaktifkan.",
                    provider = slot.provider,
                    modelId = slot.modelId
                )
                lastError = err
                attempts.add(
                    VoiceSlotAttempt(
                        slot = slot.priority,
                        provider = slot.provider,
                        modelId = slot.modelId,
                        success = false,
                        latencyMs = System.currentTimeMillis() - slotStart,
                        errorType = err.type,
                        errorMessage = err.message
                    )
                )
                continue
            }

            val ttsProvider = ttsProviders[slot.provider]
            if (ttsProvider == null) {
                val err = VoiceError(
                    type = VoiceErrorType.PROVIDER_ERROR,
                    message = "TTS Provider ${slot.provider.displayName} tidak terdaftar.",
                    provider = slot.provider,
                    modelId = slot.modelId
                )
                lastError = err
                attempts.add(
                    VoiceSlotAttempt(
                        slot = slot.priority,
                        provider = slot.provider,
                        modelId = slot.modelId,
                        success = false,
                        latencyMs = System.currentTimeMillis() - slotStart,
                        errorType = err.type,
                        errorMessage = err.message
                    )
                )
                continue
            }

            val apiKey = configSource.resolveApiKey(slot, providerConfig).orEmpty()
            val targetBaseUrl = slot.baseUrl.ifBlank { providerConfig.baseUrl }

            val request = TTSProviderRequest(
                text = trimmedText,
                modelId = slot.modelId.trim(),
                baseUrl = targetBaseUrl,
                apiKey = apiKey,
                authType = providerConfig.authType,
                language = language,
                voiceName = voiceName,
                speed = speed,
                pitch = pitch
            )

            val rawResult = withTimeoutOrNull(timeoutMs) {
                ttsProvider.synthesize(request)
            }

            val slotLatency = System.currentTimeMillis() - slotStart

            if (rawResult == null) {
                val timeoutError = VoiceError(
                    type = VoiceErrorType.TIMEOUT,
                    message = "Permintaan TTS ke ${slot.provider.displayName} (${slot.modelId}) timeout.",
                    provider = slot.provider,
                    modelId = slot.modelId
                )
                lastError = timeoutError
                attempts.add(
                    VoiceSlotAttempt(
                        slot = slot.priority,
                        provider = slot.provider,
                        modelId = slot.modelId,
                        success = false,
                        latencyMs = slotLatency,
                        errorType = VoiceErrorType.TIMEOUT,
                        errorMessage = timeoutError.message
                    )
                )
                SafeVoiceLogger.logVoiceAttempt(
                    operation = "TTS",
                    slot = slot.priority,
                    provider = slot.provider,
                    modelId = slot.modelId,
                    latencyMs = slotLatency,
                    success = false,
                    errorType = VoiceErrorType.TIMEOUT,
                    safeSummary = timeoutError.message
                )
                continue
            }

            if (rawResult.success) {
                attempts.add(
                    VoiceSlotAttempt(
                        slot = slot.priority,
                        provider = slot.provider,
                        modelId = slot.modelId,
                        success = true,
                        latencyMs = slotLatency
                    )
                )
                SafeVoiceLogger.logVoiceAttempt(
                    operation = "TTS",
                    slot = slot.priority,
                    provider = slot.provider,
                    modelId = slot.modelId,
                    latencyMs = slotLatency,
                    success = true,
                    safeSummary = "TTS synthesized (${trimmedText.length} chars)"
                )
                return rawResult.copy(
                    provider = slot.provider,
                    model = slot.modelId,
                    slotUsed = slot.priority,
                    fallbackUsed = index > 0,
                    latencyMs = System.currentTimeMillis() - startMs,
                    attempts = attempts.toList(),
                    error = null
                )
            } else {
                val err = rawResult.error ?: VoiceError(
                    type = VoiceErrorType.TTS_FAILED,
                    message = "TTS gagal menghasilkan audio dari ${slot.provider.displayName}.",
                    provider = slot.provider,
                    modelId = slot.modelId
                )
                lastError = err
                attempts.add(
                    VoiceSlotAttempt(
                        slot = slot.priority,
                        provider = slot.provider,
                        modelId = slot.modelId,
                        success = false,
                        latencyMs = slotLatency,
                        errorType = err.type,
                        errorMessage = err.message
                    )
                )
                SafeVoiceLogger.logVoiceAttempt(
                    operation = "TTS",
                    slot = slot.priority,
                    provider = slot.provider,
                    modelId = slot.modelId,
                    latencyMs = slotLatency,
                    success = false,
                    errorType = err.type,
                    safeSummary = err.message
                )
            }
        }

        val finalError = lastError ?: VoiceError(
            type = VoiceErrorType.TTS_FAILED,
            message = "Semua slot TTS (Primary, Fallback, Backup) gagal menghasilkan audio."
        )
        return SpeechSynthesisResult(
            success = false,
            text = trimmedText,
            latencyMs = System.currentTimeMillis() - startMs,
            fallbackUsed = attempts.size > 1,
            attempts = attempts.toList(),
            error = finalError
        )
    }
}
