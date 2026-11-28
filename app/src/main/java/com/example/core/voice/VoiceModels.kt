package com.example.core.voice

import com.example.core.ai.ProviderType
import com.example.core.ai.SlotPriority
import com.example.core.model.OrbState
import com.example.core.orchestrator.OrchestratorExecutionReport

/**
 * Voice execution states for CAPKIDI (STEP 4).
 * Synchronizes directly with [OrbState] so the central AI Orb reflects
 * live voice assistant activity.
 */
enum class VoiceState(val displayName: String, val statusSubtitle: String) {
    IDLE("IDLE", "Tap Orb or say \"Hey Cap\" to interact"),
    LISTENING("LISTENING", "Listening to your voice..."),
    PROCESSING_STT("PROCESSING_STT", "Transcribing speech (STT)..."),
    THINKING("THINKING", "Analyzing command with MasterOrchestrator..."),
    EXECUTING("EXECUTING", "Executing Android action..."),
    SPEAKING("SPEAKING", "Speaking response (TTS)..."),
    ERROR("ERROR", "Voice system error");

    fun toOrbState(): OrbState = when (this) {
        IDLE -> OrbState.IDLE
        LISTENING -> OrbState.LISTENING
        PROCESSING_STT -> OrbState.PROCESSING_STT
        THINKING -> OrbState.THINKING
        EXECUTING -> OrbState.EXECUTING
        SPEAKING -> OrbState.SPEAKING
        ERROR -> OrbState.ERROR
    }
}

/**
 * Structured error types for the CAPKIDI Voice System (STEP 4).
 */
enum class VoiceErrorType(val defaultMessage: String) {
    MICROPHONE_PERMISSION_REQUIRED("Capkidi membutuhkan izin microphone untuk voice assistant."),
    MICROPHONE_UNAVAILABLE("Microphone perangkat tidak tersedia atau sedang digunakan aplikasi lain."),
    RECORDING_FAILED("Gagal merekam suara dari microphone."),
    STT_FAILED("Gagal mengubah suara menjadi teks (Speech-To-Text)."),
    STT_UNSUPPORTED("Model STT yang dipilih tidak mendukung audio input."),
    TTS_FAILED("Gagal menghasilkan suara dari teks (Text-To-Speech)."),
    TTS_UNSUPPORTED("Model TTS yang dipilih tidak mendukung audio output."),
    WAKE_WORD_UNAVAILABLE("Fitur Wake Word tidak tersedia atau dinonaktifkan."),
    AUDIO_PLAYBACK_FAILED("Gagal memutar audio respons."),
    NETWORK_ERROR("Gagal terhubung ke server voice provider. Periksa koneksi internet."),
    TIMEOUT("Permintaan voice melebihi batas waktu (timeout)."),
    PROVIDER_ERROR("Terjadi kesalahan pada layanan voice provider.")
}

/**
 * Structured voice error details with human-readable Indonesian message.
 */
data class VoiceError(
    val type: VoiceErrorType,
    val message: String = type.defaultMessage,
    val provider: ProviderType? = null,
    val modelId: String? = null
)

/**
 * Temporary recorded audio payload in memory (WAV/PCM bytes).
 * Cleared immediately after STT processing to preserve user privacy.
 */
data class AudioRecordingPayload(
    val wavBytes: ByteArray,
    val sampleRateHz: Int = 16_000,
    val channels: Int = 1,
    val durationMs: Long,
    val isSimulatedTestAudio: Boolean = false,
    val simulatedPromptHint: String? = null
) {
    fun clearSensitiveBytes() {
        wavBytes.fill(0)
    }
}

/**
 * Audit trail for a single slot attempt (PRIMARY, FALLBACK, or BACKUP) in [VoiceModelRouter].
 */
data class VoiceSlotAttempt(
    val slot: SlotPriority,
    val provider: ProviderType,
    val modelId: String,
    val success: Boolean,
    val latencyMs: Long,
    val errorType: VoiceErrorType? = null,
    val errorMessage: String? = null
)

/**
 * Result produced by a [SpeechToTextProvider] or [VoiceModelRouter.transcribe].
 */
data class TranscriptionResult(
    val success: Boolean,
    val text: String,
    val language: String = "id",
    val confidence: Float = 0.0f,
    val durationMs: Long = 0L,
    val latencyMs: Long = 0L,
    val provider: ProviderType? = null,
    val model: String = "",
    val slotUsed: SlotPriority? = null,
    val fallbackUsed: Boolean = false,
    val attempts: List<VoiceSlotAttempt> = emptyList(),
    val error: VoiceError? = null
)

/**
 * Result produced by a [TextToSpeechProvider] or [VoiceModelRouter.synthesizeSpeech].
 */
data class SpeechSynthesisResult(
    val success: Boolean,
    val text: String,
    val audioBytes: ByteArray? = null,
    val mimeType: String = "audio/wav",
    val useOnDeviceEngineFallback: Boolean = false,
    val latencyMs: Long = 0L,
    val provider: ProviderType? = null,
    val model: String = "",
    val slotUsed: SlotPriority? = null,
    val fallbackUsed: Boolean = false,
    val attempts: List<VoiceSlotAttempt> = emptyList(),
    val error: VoiceError? = null
)

/**
 * Complete end-to-end execution report of the CAPKIDI Voice Pipeline:
 * Wake Word -> STT -> MasterOrchestrator -> Tool / AI Response -> TTS -> Speaker.
 */
data class VoicePipelineReport(
    val wakeWordTriggered: Boolean = false,
    val wakePhraseUsed: String = "Hey Cap",
    val sttResult: TranscriptionResult? = null,
    val orchestratorReport: OrchestratorExecutionReport? = null,
    val responseText: String = "",
    val ttsResult: SpeechSynthesisResult? = null,
    val textOnlyFallbackDisplayed: Boolean = false,
    val finalVoiceState: VoiceState = VoiceState.IDLE,
    val error: VoiceError? = null,
    val totalPipelineLatencyMs: Long = 0L
)
