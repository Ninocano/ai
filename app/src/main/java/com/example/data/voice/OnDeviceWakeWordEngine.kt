package com.example.data.voice

import com.example.core.tools.CapkidiPermission
import com.example.core.tools.PermissionManager
import com.example.core.voice.VoiceError
import com.example.core.voice.VoiceErrorType
import com.example.core.voice.WakeWordEngine
import com.example.core.voice.WakeWordEvent
import com.example.core.voice.WakeWordLifecycleState
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Local/on-device implementation of [WakeWordEngine] for CAPKIDI (STEP 4).
 *
 * Key architecture guarantees:
 * 1. Default wake phrase: `"Hey Cap"`.
 * 2. Decoupled from STT: never streams continuous microphone audio to OpenRouter or cloud AI APIs.
 * 3. Respects Android background microphone restrictions honestly:
 *    - Only runs when CAPKIDI is in the foreground or when `CapkidiFloatingService` is active
 *      with user-granted `RECORD_AUDIO` permission and visible foreground notification.
 *    - Never claims 24/7 unrestricted background listening across all Android versions.
 */
class OnDeviceWakeWordEngine(
    private val permissionManager: PermissionManager,
    initialWakePhrase: String = DEFAULT_WAKE_PHRASE
) : WakeWordEngine {

    companion object {
        const val DEFAULT_WAKE_PHRASE = "Hey Cap"

        /**
         * Extracts the trailing command if [utterance] begins with [wakePhrase].
         * Example:
         * - `utterance = "Hey Cap, bangunin gua jam 6"`, `wakePhrase = "Hey Cap"`
         *   -> returns `"bangunin gua jam 6"`
         * - `utterance = "Hey Cap"`
         *   -> returns `""`
         * - `utterance = "Halo dunia"`
         *   -> returns `null` (wake word not matched)
         */
        fun matchWakePhraseAndExtractCommand(
            utterance: String,
            wakePhrase: String = DEFAULT_WAKE_PHRASE
        ): String? {
            val cleanedUtterance = utterance.trim()
            val cleanedWake = wakePhrase.trim().ifEmpty { DEFAULT_WAKE_PHRASE }
            if (cleanedUtterance.isEmpty()) return null

            val normalizedUtterance = cleanedUtterance.lowercase()
            val normalizedWake = cleanedWake.lowercase()

            // Support common acoustic variations for "Hey Cap" ("hey cap", "hei cap", "hi cap", "hey kap")
            val acceptedPrefixes = buildList {
                add(normalizedWake)
                if (normalizedWake == "hey cap") {
                    add("hei cap")
                    add("hi cap")
                    add("hey kap")
                    add("hei kap")
                }
            }

            val matchedPrefix = acceptedPrefixes.firstOrNull { prefix ->
                normalizedUtterance == prefix ||
                    normalizedUtterance.startsWith("$prefix ") ||
                    normalizedUtterance.startsWith("$prefix,") ||
                    normalizedUtterance.startsWith("$prefix.") ||
                    normalizedUtterance.startsWith("$prefix!")
            } ?: return null

            val remainder = cleanedUtterance.substring(matchedPrefix.length)
                .trimStart(' ', ',', '.', '!', ':', '-', ';')
                .trim()
            return remainder
        }
    }

    private val _state = MutableStateFlow(WakeWordLifecycleState.STOPPED)
    override val state: StateFlow<WakeWordLifecycleState> = _state.asStateFlow()

    private val _events = MutableSharedFlow<WakeWordEvent>(extraBufferCapacity = 16)
    override val events: SharedFlow<WakeWordEvent> = _events.asSharedFlow()

    private val _currentWakePhrase = MutableStateFlow(
        initialWakePhrase.trim().ifEmpty { DEFAULT_WAKE_PHRASE }
    )
    override val currentWakePhrase: StateFlow<String> = _currentWakePhrase.asStateFlow()

    override fun start(): Result<Unit> {
        if (!permissionManager.isGranted(CapkidiPermission.MICROPHONE)) {
            val err = VoiceError(
                type = VoiceErrorType.MICROPHONE_PERMISSION_REQUIRED,
                message = "Capkidi membutuhkan izin microphone untuk mendeteksi wake word \"${_currentWakePhrase.value}\"."
            )
            _state.value = WakeWordLifecycleState.ERROR
            _events.tryEmit(WakeWordEvent.Error(err))
            return Result.failure(IllegalStateException(err.message))
        }

        _state.value = WakeWordLifecycleState.LISTENING_FOR_WAKE_WORD
        _events.tryEmit(
            WakeWordEvent.StateChanged(
                state = WakeWordLifecycleState.LISTENING_FOR_WAKE_WORD,
                statusNote = "On-device wake word \"${_currentWakePhrase.value}\" aktif (Foreground / Floating Service)."
            )
        )
        return Result.success(Unit)
    }

    override fun stop() {
        _state.value = WakeWordLifecycleState.STOPPED
        _events.tryEmit(
            WakeWordEvent.StateChanged(
                state = WakeWordLifecycleState.STOPPED,
                statusNote = "Wake word engine dihentikan."
            )
        )
    }

    override fun pause() {
        if (_state.value == WakeWordLifecycleState.LISTENING_FOR_WAKE_WORD) {
            _state.value = WakeWordLifecycleState.PAUSED
            _events.tryEmit(
                WakeWordEvent.StateChanged(
                    state = WakeWordLifecycleState.PAUSED,
                    statusNote = "Wake word dijeda sementara selama sesi STT/TTS berlangsung."
                )
            )
        }
    }

    override fun resume() {
        if (_state.value == WakeWordLifecycleState.PAUSED) {
            if (permissionManager.isGranted(CapkidiPermission.MICROPHONE)) {
                _state.value = WakeWordLifecycleState.LISTENING_FOR_WAKE_WORD
                _events.tryEmit(
                    WakeWordEvent.StateChanged(
                        state = WakeWordLifecycleState.LISTENING_FOR_WAKE_WORD,
                        statusNote = "Wake word \"${_currentWakePhrase.value}\" dilanjutkan."
                    )
                )
            } else {
                _state.value = WakeWordLifecycleState.ERROR
            }
        }
    }

    override fun setWakePhrase(phrase: String) {
        val sanitized = phrase.trim().ifEmpty { DEFAULT_WAKE_PHRASE }
        _currentWakePhrase.value = sanitized
    }

    override suspend fun evaluateLocalUtterance(utterance: String): Boolean {
        val trailing = matchWakePhraseAndExtractCommand(
            utterance = utterance,
            wakePhrase = _currentWakePhrase.value
        ) ?: return false

        _events.emit(
            WakeWordEvent.WakeWordDetected(
                wakePhrase = _currentWakePhrase.value,
                trailingCommandHint = trailing.ifEmpty { null }
            )
        )
        return true
    }
}
