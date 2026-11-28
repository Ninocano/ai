package com.example.core.voice

import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Lifecycle states of the local/on-device [WakeWordEngine].
 */
enum class WakeWordLifecycleState(val displayName: String) {
    STOPPED("Stopped"),
    LISTENING_FOR_WAKE_WORD("Active (Listening for Wake Word)"),
    PAUSED("Paused (STT/TTS Active)"),
    ERROR("Unavailable / Permission Required")
}

/**
 * Events emitted by [WakeWordEngine].
 */
sealed class WakeWordEvent {
    /**
     * Emitted when the wake word (default: "Hey Cap") is detected locally.
     * [trailingCommandHint] holds any trailing command spoken in the same breath
     * (e.g. "Hey Cap, nyalakan senter" -> "nyalakan senter") when available.
     */
    data class WakeWordDetected(
        val wakePhrase: String,
        val trailingCommandHint: String? = null,
        val timestampMs: Long = System.currentTimeMillis()
    ) : WakeWordEvent()

    data class StateChanged(
        val state: WakeWordLifecycleState,
        val statusNote: String
    ) : WakeWordEvent()

    data class Error(
        val error: VoiceError
    ) : WakeWordEvent()
}

/**
 * Abstraction for CAPKIDI's Wake Word detector (STEP 4).
 *
 * Design principles:
 * - Default wake phrase: "Hey Cap"
 * - Separate from STT: never streams continuous microphone audio to external AI APIs
 * - Respects Android background microphone restrictions honestly
 */
interface WakeWordEngine {
    val state: StateFlow<WakeWordLifecycleState>
    val events: SharedFlow<WakeWordEvent>
    val currentWakePhrase: StateFlow<String>

    fun start(): Result<Unit>
    fun stop()
    fun pause()
    fun resume()
    fun setWakePhrase(phrase: String)

    /**
     * Evaluates a local phrase or triggers wake word detection for development/emulator testing.
     * If [utterance] starts with the configured wake phrase (e.g., "Hey Cap, bangunin gua jam 6"),
     * emits [WakeWordEvent.WakeWordDetected] with the extracted command ("bangunin gua jam 6").
     */
    suspend fun evaluateLocalUtterance(utterance: String): Boolean
}
