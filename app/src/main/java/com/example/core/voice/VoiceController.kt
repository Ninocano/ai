package com.example.core.voice

import com.example.core.orchestrator.MasterOrchestrator
import com.example.data.voice.AudioPlayer
import com.example.data.voice.AudioRecordOutcome
import com.example.data.voice.AudioRecorder
import com.example.data.voice.LockScreenVoiceHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Runtime voice preferences snapshot used by [VoiceController].
 */
data class VoiceRuntimeSettings(
    val wakeWordEnabled: Boolean = false,
    val wakePhrase: String = "Hey Cap",
    val languageCode: String = "id",
    val voiceName: String = "Nova (Warm Companion)",
    val speed: Float = 1.0f,
    val pitch: Float = 1.0f,
    val autoStopListening: Boolean = true,
    val maxRecordingDurationSeconds: Int = 10,
    val disableVoice: Boolean = false,
    val disableWakeWord: Boolean = false
)

/**
 * Central Voice Pipeline Coordinator for CAPKIDI (STEP 4).
 *
 * Connects:
 * User speaks -> WakeWordEngine ("Hey Cap") -> AudioRecorder -> VoiceModelRouter (STT)
 * -> MasterOrchestrator -> AIEngine / ToolExecutor -> VoiceModelRouter (TTS) -> AudioPlayer (Speaker)
 *
 * Also manages:
 * - Reactive [VoiceState] (`IDLE`, `LISTENING`, `PROCESSING_STT`, `THINKING`, `EXECUTING`, `SPEAKING`, `ERROR`)
 * - User Cancel / Interrupt (e.g., tapping `CapkidiOrb` while `SPEAKING` or `LISTENING` stops TTS/recording and resets to `IDLE`)
 * - Privacy controls (`disableVoice` and `disableWakeWord`)
 * - Lock-screen safety check via [LockScreenVoiceHelper]
 */
class VoiceController(
    private val scope: CoroutineScope,
    val wakeWordEngine: WakeWordEngine,
    val voiceModelRouter: VoiceModelRouter,
    val masterOrchestrator: MasterOrchestrator,
    private val audioRecorder: AudioRecorder? = null,
    private val audioPlayer: AudioPlayer? = null,
    private val lockScreenVoiceHelper: LockScreenVoiceHelper? = null
) {
    private val _voiceState = MutableStateFlow(VoiceState.IDLE)
    val voiceState: StateFlow<VoiceState> = _voiceState.asStateFlow()

    private val _lastPipelineReport = MutableStateFlow<VoicePipelineReport?>(null)
    val lastPipelineReport: StateFlow<VoicePipelineReport?> = _lastPipelineReport.asStateFlow()

    private val _lastVoiceError = MutableStateFlow<VoiceError?>(null)
    val lastVoiceError: StateFlow<VoiceError?> = _lastVoiceError.asStateFlow()

    private val _runtimeSettings = MutableStateFlow(VoiceRuntimeSettings())
    val runtimeSettings: StateFlow<VoiceRuntimeSettings> = _runtimeSettings.asStateFlow()

    private var activePipelineJob: Job? = null

    init {
        scope.launch {
            wakeWordEngine.events.collect { event ->
                when (event) {
                    is WakeWordEvent.WakeWordDetected -> {
                        onWakeWordDetected(event)
                    }
                    is WakeWordEvent.Error -> {
                        _lastVoiceError.value = event.error
                    }
                    is WakeWordEvent.StateChanged -> Unit
                }
            }
        }
    }

    /**
     * Synchronizes user settings from DataStore into the live voice controller.
     */
    fun applySettings(settings: VoiceRuntimeSettings) {
        _runtimeSettings.value = settings
        wakeWordEngine.setWakePhrase(settings.wakePhrase)

        if (settings.disableWakeWord || settings.disableVoice || !settings.wakeWordEnabled) {
            wakeWordEngine.stop()
        } else {
            if (wakeWordEngine.state.value == WakeWordLifecycleState.STOPPED) {
                wakeWordEngine.start()
            }
        }
    }

    /**
     * Handles tap on the central `CapkidiOrb` or Floating Assistant Orb:
     * - If currently `SPEAKING`, `LISTENING`, `PROCESSING_STT`, `THINKING`, or `EXECUTING`,
     *   immediately cancels/interrupts and returns to `IDLE`.
     * - If `IDLE` or `ERROR`, starts listening via microphone.
     */
    fun onOrbTapped() {
        when (_voiceState.value) {
            VoiceState.SPEAKING,
            VoiceState.LISTENING,
            VoiceState.PROCESSING_STT,
            VoiceState.THINKING,
            VoiceState.EXECUTING -> {
                cancelOrInterrupt()
            }
            VoiceState.IDLE,
            VoiceState.ERROR -> {
                startListeningFromMicrophone()
            }
        }
    }

    /**
     * Cancels any active recording, STT/AI coroutine, or TTS audio playback,
     * and resets [voiceState] to [VoiceState.IDLE].
     */
    fun cancelOrInterrupt() {
        activePipelineJob?.cancel()
        activePipelineJob = null
        audioRecorder?.cancelAndCleanup()
        audioPlayer?.stop()
        _lastVoiceError.value = null
        _voiceState.value = VoiceState.IDLE

        val cfg = _runtimeSettings.value
        if (cfg.wakeWordEnabled && !cfg.disableWakeWord && !cfg.disableVoice) {
            wakeWordEngine.resume()
        }
    }

    /**
     * Starts live microphone recording for STT.
     */
    fun startListeningFromMicrophone(): VoiceError? {
        val cfg = _runtimeSettings.value
        if (cfg.disableVoice) {
            val err = VoiceError(
                type = VoiceErrorType.MICROPHONE_UNAVAILABLE,
                message = "Fitur Voice sedang dinonaktifkan melalui pengaturan Privacy (Disable Voice)."
            )
            _lastVoiceError.value = err
            _voiceState.value = VoiceState.ERROR
            return err
        }

        val recorder = audioRecorder ?: return VoiceError(
            type = VoiceErrorType.MICROPHONE_UNAVAILABLE,
            message = "AudioRecorder tidak tersedia."
        )

        // Stop any active TTS playback before opening microphone
        audioPlayer?.stop()
        wakeWordEngine.pause()

        val startErr = recorder.startRecording(
            scope = scope,
            maxDurationSeconds = cfg.maxRecordingDurationSeconds,
            autoStopOnSilence = cfg.autoStopListening,
            onAutoStopped = { outcome ->
                handleRecordedAudioOutcome(outcome, wakeTriggered = false)
            }
        )

        if (startErr != null) {
            _lastVoiceError.value = startErr
            _voiceState.value = VoiceState.ERROR
            wakeWordEngine.resume()
            return startErr
        }

        _lastVoiceError.value = null
        _voiceState.value = VoiceState.LISTENING
        return null
    }

    /**
     * Stops active microphone recording and runs ONLY the STT stage (used by `VOICE TEST -> STT TEST`)
     * or runs the full pipeline if [continueToOrchestratorAndTts] is true.
     */
    suspend fun stopListeningAndTranscribe(
        continueToOrchestratorAndTts: Boolean = true,
        simulatedPromptHint: String? = null
    ): TranscriptionResult {
        val cfg = _runtimeSettings.value
        if (cfg.disableVoice) {
            val err = VoiceError(
                type = VoiceErrorType.STT_FAILED,
                message = "Fitur Voice dinonaktifkan di pengaturan Privacy (Disable Voice)."
            )
            _lastVoiceError.value = err
            _voiceState.value = VoiceState.ERROR
            return TranscriptionResult(
                success = false,
                text = "",
                error = err
            )
        }

        val recorder = audioRecorder
        val payload: AudioRecordingPayload = if (recorder != null && recorder.isRecording.value) {
            when (val outcome = recorder.stopRecording()) {
                is AudioRecordOutcome.Success -> {
                    if (simulatedPromptHint != null && outcome.payload.isSimulatedTestAudio) {
                        outcome.payload.copy(simulatedPromptHint = simulatedPromptHint)
                    } else {
                        outcome.payload
                    }
                }
                is AudioRecordOutcome.Failure -> {
                    _lastVoiceError.value = outcome.error
                    _voiceState.value = VoiceState.ERROR
                    wakeWordEngine.resume()
                    return TranscriptionResult(
                        success = false,
                        text = "",
                        error = outcome.error
                    )
                }
            }
        } else {
            AudioRecorder.buildSyntheticWavPayload(
                durationMs = 1_200L,
                simulatedPromptHint = simulatedPromptHint
            )
        }

        _voiceState.value = VoiceState.PROCESSING_STT
        val sttResult = try {
            voiceModelRouter.routeSpeechToText(
                audioPayload = payload,
                language = cfg.languageCode
            )
        } finally {
            // Immediately wipe temporary audio buffer in memory for user privacy
            payload.clearSensitiveBytes()
        }

        if (!sttResult.success) {
            _lastVoiceError.value = sttResult.error
            _voiceState.value = VoiceState.ERROR
            wakeWordEngine.resume()
            return sttResult
        }

        if (continueToOrchestratorAndTts) {
            executeOrchestratorAndTtsFromStt(
                sttResult = sttResult,
                wakeWordTriggered = false
            )
        } else {
            _voiceState.value = VoiceState.IDLE
            wakeWordEngine.resume()
        }

        return sttResult
    }

    /**
     * Synthesizes and plays [text] using [VoiceModelRouter] (`PRIMARY` -> `FALLBACK` -> `BACKUP`)
     * and [AudioPlayer].
     */
    suspend fun speakText(text: String): SpeechSynthesisResult {
        val cfg = _runtimeSettings.value
        if (cfg.disableVoice) {
            val err = VoiceError(
                type = VoiceErrorType.TTS_FAILED,
                message = "Fitur Voice dinonaktifkan di pengaturan Privacy (Disable Voice)."
            )
            _lastVoiceError.value = err
            _voiceState.value = VoiceState.ERROR
            return SpeechSynthesisResult(
                success = false,
                text = text,
                error = err
            )
        }

        wakeWordEngine.pause()
        _voiceState.value = VoiceState.SPEAKING

        val ttsResult = voiceModelRouter.routeTextToSpeech(
            text = text,
            language = cfg.languageCode,
            voiceName = cfg.voiceName,
            speed = cfg.speed,
            pitch = cfg.pitch
        )

        if (!ttsResult.success) {
            // Note: Per STEP 4 requirement, if all TTS slots fail, we still display the text
            // response to the user without crashing.
            _lastVoiceError.value = ttsResult.error
            _voiceState.value = VoiceState.IDLE
            if (cfg.wakeWordEnabled && !cfg.disableWakeWord) {
                wakeWordEngine.resume()
            }
            return ttsResult
        }

        val playbackError = audioPlayer?.playSpeech(
            audioBytes = ttsResult.audioBytes,
            fallbackText = text,
            useOnDeviceEngine = ttsResult.useOnDeviceEngineFallback,
            languageTag = if (cfg.languageCode.startsWith("en")) "en-US" else "id-ID",
            speed = cfg.speed,
            pitch = cfg.pitch
        )

        if (playbackError != null) {
            _lastVoiceError.value = playbackError
            _voiceState.value = VoiceState.ERROR
            if (cfg.wakeWordEnabled && !cfg.disableWakeWord) {
                wakeWordEngine.resume()
            }
            return ttsResult.copy(
                success = false,
                error = playbackError
            )
        }

        _voiceState.value = VoiceState.IDLE
        if (cfg.wakeWordEnabled && !cfg.disableWakeWord) {
            wakeWordEngine.resume()
        }
        return ttsResult
    }

    /**
     * Executes the complete voice pipeline end-to-end:
     * `[Optional Wake Word ("Hey Cap")] -> STT -> MasterOrchestrator -> Tool/Response -> TTS -> Speaker`.
     */
    suspend fun executeFullVoicePipeline(
        audioPayload: AudioRecordingPayload,
        wakeWordTriggered: Boolean = false
    ): VoicePipelineReport {
        val pipelineStartMs = System.currentTimeMillis()
        val cfg = _runtimeSettings.value

        if (cfg.disableVoice) {
            val err = VoiceError(
                type = VoiceErrorType.STT_FAILED,
                message = "Fitur Voice dinonaktifkan di pengaturan Privacy (Disable Voice)."
            )
            _lastVoiceError.value = err
            _voiceState.value = VoiceState.ERROR
            return VoicePipelineReport(
                wakeWordTriggered = wakeWordTriggered,
                wakePhraseUsed = cfg.wakePhrase,
                finalVoiceState = VoiceState.ERROR,
                error = err
            )
        }

        wakeWordEngine.pause()
        audioPlayer?.stop()

        // 1. STT Stage
        _voiceState.value = VoiceState.PROCESSING_STT
        val sttResult = try {
            voiceModelRouter.routeSpeechToText(
                audioPayload = audioPayload,
                language = cfg.languageCode
            )
        } finally {
            audioPayload.clearSensitiveBytes()
        }

        if (!sttResult.success || sttResult.text.isBlank()) {
            val err = sttResult.error ?: VoiceError(VoiceErrorType.STT_FAILED)
            _lastVoiceError.value = err
            _voiceState.value = VoiceState.ERROR
            if (cfg.wakeWordEnabled && !cfg.disableWakeWord) {
                wakeWordEngine.resume()
            }
            val failedReport = VoicePipelineReport(
                wakeWordTriggered = wakeWordTriggered,
                wakePhraseUsed = cfg.wakePhrase,
                sttResult = sttResult,
                finalVoiceState = VoiceState.ERROR,
                error = err,
                totalPipelineLatencyMs = System.currentTimeMillis() - pipelineStartMs
            )
            _lastPipelineReport.value = failedReport
            return failedReport
        }

        // 2. Orchestrator + TTS Stage
        return executeOrchestratorAndTtsFromStt(
            sttResult = sttResult,
            wakeWordTriggered = wakeWordTriggered,
            pipelineStartMs = pipelineStartMs
        )
    }

    /**
     * Triggers wake word evaluation on a spoken utterance (e.g. `"Hey Cap, nyalakan senter"`).
     * If the wake phrase matches, executes the full pipeline (`Wake Word -> STT -> MasterOrchestrator -> Tool -> TTS`).
     */
    suspend fun processWakeWordUtterance(utterance: String): VoicePipelineReport {
        val cfg = _runtimeSettings.value
        if (cfg.disableVoice || cfg.disableWakeWord) {
            val err = VoiceError(
                type = VoiceErrorType.WAKE_WORD_UNAVAILABLE,
                message = "Wake Word sedang dinonaktifkan melalui pengaturan Privacy."
            )
            _lastVoiceError.value = err
            _voiceState.value = VoiceState.ERROR
            return VoicePipelineReport(
                wakeWordTriggered = false,
                wakePhraseUsed = cfg.wakePhrase,
                finalVoiceState = VoiceState.ERROR,
                error = err
            )
        }

        val extractedCommand = com.example.data.voice.OnDeviceWakeWordEngine
            .matchWakePhraseAndExtractCommand(utterance, cfg.wakePhrase)

        if (extractedCommand == null) {
            val err = VoiceError(
                type = VoiceErrorType.WAKE_WORD_UNAVAILABLE,
                message = "Kalimat tidak diawali wake word \"${cfg.wakePhrase}\"."
            )
            return VoicePipelineReport(
                wakeWordTriggered = false,
                wakePhraseUsed = cfg.wakePhrase,
                finalVoiceState = VoiceState.IDLE,
                error = err
            )
        }

        val syntheticAudio = AudioRecorder.buildSyntheticWavPayload(
            durationMs = 1_100L,
            simulatedPromptHint = extractedCommand.ifBlank { "Halo Capkidi" }
        )
        return executeFullVoicePipeline(
            audioPayload = syntheticAudio,
            wakeWordTriggered = true
        )
    }

    private suspend fun executeOrchestratorAndTtsFromStt(
        sttResult: TranscriptionResult,
        wakeWordTriggered: Boolean,
        pipelineStartMs: Long = System.currentTimeMillis()
    ): VoicePipelineReport {
        val cfg = _runtimeSettings.value

        // Check lock screen constraint before executing sensitive commands
        if (lockScreenVoiceHelper?.isDeviceLocked() == true &&
            lockScreenVoiceHelper.isCommandSensitiveOnLockScreen(sttResult.text)
        ) {
            val lockedMessage = "Silakan buka kunci layar terlebih dahulu untuk menjalankan perintah sensitif ini."
            val ttsResult = speakText(lockedMessage)
            val report = VoicePipelineReport(
                wakeWordTriggered = wakeWordTriggered,
                wakePhraseUsed = cfg.wakePhrase,
                sttResult = sttResult,
                responseText = lockedMessage,
                ttsResult = ttsResult,
                textOnlyFallbackDisplayed = !ttsResult.success,
                finalVoiceState = VoiceState.IDLE,
                totalPipelineLatencyMs = System.currentTimeMillis() - pipelineStartMs
            )
            _lastPipelineReport.value = report
            return report
        }

        // 2. MasterOrchestrator Stage (THINKING -> EXECUTING)
        _voiceState.value = VoiceState.THINKING
        val orchestratorReport = masterOrchestrator.processUserInput(sttResult.text)
        if (orchestratorReport.toolCall != null) {
            _voiceState.value = VoiceState.EXECUTING
        }

        val replyText = orchestratorReport.finalResponse

        // 3. TTS + AudioPlayer Stage (SPEAKING -> IDLE)
        val ttsResult = speakText(replyText)
        val textOnlyFallback = !ttsResult.success

        val report = VoicePipelineReport(
            wakeWordTriggered = wakeWordTriggered,
            wakePhraseUsed = cfg.wakePhrase,
            sttResult = sttResult,
            orchestratorReport = orchestratorReport,
            responseText = replyText,
            ttsResult = ttsResult,
            textOnlyFallbackDisplayed = textOnlyFallback,
            finalVoiceState = _voiceState.value,
            error = if (textOnlyFallback) ttsResult.error else null,
            totalPipelineLatencyMs = System.currentTimeMillis() - pipelineStartMs
        )
        _lastPipelineReport.value = report
        return report
    }

    private fun onWakeWordDetected(event: WakeWordEvent.WakeWordDetected) {
        val cfg = _runtimeSettings.value
        if (cfg.disableVoice || cfg.disableWakeWord) return

        // Stop any ongoing TTS immediately when user says "Hey Cap"
        audioPlayer?.stop()

        val commandHint = event.trailingCommandHint
        if (!commandHint.isNullOrBlank()) {
            activePipelineJob?.cancel()
            activePipelineJob = scope.launch {
                val payload = AudioRecorder.buildSyntheticWavPayload(
                    durationMs = 1_100L,
                    simulatedPromptHint = commandHint
                )
                executeFullVoicePipeline(
                    audioPayload = payload,
                    wakeWordTriggered = true
                )
            }
        } else {
            // Wake word detected alone ("Hey Cap") -> transition to LISTENING for the user's command
            val err = startListeningFromMicrophone()
            if (err == null) {
                _voiceState.value = VoiceState.LISTENING
            }
        }
    }

    private fun handleRecordedAudioOutcome(
        outcome: AudioRecordOutcome,
        wakeTriggered: Boolean
    ) {
        when (outcome) {
            is AudioRecordOutcome.Success -> {
                activePipelineJob?.cancel()
                activePipelineJob = scope.launch {
                    executeFullVoicePipeline(
                        audioPayload = outcome.payload,
                        wakeWordTriggered = wakeTriggered
                    )
                }
            }
            is AudioRecordOutcome.Failure -> {
                _lastVoiceError.value = outcome.error
                _voiceState.value = VoiceState.ERROR
                wakeWordEngine.resume()
            }
        }
    }
}
