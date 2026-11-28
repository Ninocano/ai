package com.example.data.voice

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import com.example.core.tools.CapkidiPermission
import com.example.core.tools.PermissionManager
import com.example.core.voice.AudioRecordingPayload
import com.example.core.voice.VoiceError
import com.example.core.voice.VoiceErrorType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs

/**
 * Result of starting or finishing a voice recording session.
 */
sealed class AudioRecordOutcome {
    data class Success(val payload: AudioRecordingPayload) : AudioRecordOutcome()
    data class Failure(val error: VoiceError) : AudioRecordOutcome()
}

/**
 * Manages microphone capture for CAPKIDI's STT pipeline (STEP 4).
 *
 * Responsibilities:
 * - Always checks `RECORD_AUDIO` permission before accessing [AudioRecord].
 * - If permission is denied, immediately returns [VoiceErrorType.MICROPHONE_PERMISSION_REQUIRED]
 *   with message `"Capkidi membutuhkan izin microphone untuk voice assistant."`.
 * - Records 16kHz 16-bit mono PCM audio into a temporary in-memory buffer and wraps it in a
 *   standard RIFF WAV header.
 * - Supports `autoStopListening` (silence detection after speech) and `maxRecordingDurationSeconds`.
 * - Immediately clears temporary PCM buffers after creating the payload or on `cleanup()`.
 */
class AudioRecorder(
    private val context: Context,
    private val permissionManager: PermissionManager
) {
    companion object {
        const val SAMPLE_RATE_HZ = 16_000
        private const val SILENCE_THRESHOLD_AMPLITUDE = 550
        private const val SILENCE_AUTO_STOP_MS = 1_600L

        /**
         * Generates a valid temporary in-memory 16kHz mono WAV payload for testing STT routing
         * when running in an emulator or when testing a specific spoken phrase.
         */
        fun buildSyntheticWavPayload(
            durationMs: Long = 1_200L,
            simulatedPromptHint: String? = null
        ): AudioRecordingPayload {
            val totalSamples = ((SAMPLE_RATE_HZ * durationMs) / 1000L).toInt().coerceAtLeast(1600)
            val pcmBytes = ByteArray(totalSamples * 2)
            // Populate low-amplitude speech-envelope sine wave so audio bytes are non-empty valid WAV
            for (i in 0 until totalSamples) {
                val sample = (kotlin.math.sin(i * 0.15) * 1800).toInt().toShort()
                pcmBytes[i * 2] = (sample.toInt() and 0xFF).toByte()
                pcmBytes[i * 2 + 1] = ((sample.toInt() shr 8) and 0xFF).toByte()
            }
            val wavBytes = wrapPcmInWavHeader(pcmBytes, SAMPLE_RATE_HZ, 1, 16)
            return AudioRecordingPayload(
                wavBytes = wavBytes,
                sampleRateHz = SAMPLE_RATE_HZ,
                channels = 1,
                durationMs = durationMs,
                isSimulatedTestAudio = true,
                simulatedPromptHint = simulatedPromptHint
            )
        }

        fun wrapPcmInWavHeader(
            pcmData: ByteArray,
            sampleRate: Int,
            channels: Int,
            bitsPerSample: Int
        ): ByteArray {
            val byteRate = sampleRate * channels * bitsPerSample / 8
            val blockAlign = (channels * bitsPerSample / 8).toShort()
            val totalDataLen = pcmData.size + 36
            val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)

            header.put("RIFF".toByteArray(Charsets.US_ASCII))
            header.putInt(totalDataLen)
            header.put("WAVE".toByteArray(Charsets.US_ASCII))
            header.put("fmt ".toByteArray(Charsets.US_ASCII))
            header.putInt(16) // Subchunk1Size for PCM
            header.putShort(1) // AudioFormat 1 = PCM
            header.putShort(channels.toShort())
            header.putInt(sampleRate)
            header.putInt(byteRate)
            header.putShort(blockAlign)
            header.putShort(bitsPerSample.toShort())
            header.put("data".toByteArray(Charsets.US_ASCII))
            header.putInt(pcmData.size)

            val output = ByteArray(44 + pcmData.size)
            System.arraycopy(header.array(), 0, output, 0, 44)
            System.arraycopy(pcmData, 0, output, 44, pcmData.size)
            return output
        }
    }

    private val _isRecording = MutableStateFlow(false)
    val isRecording: StateFlow<Boolean> = _isRecording.asStateFlow()

    private val _amplitudeLevel = MutableStateFlow(0f)
    val amplitudeLevel: StateFlow<Float> = _amplitudeLevel.asStateFlow()

    private var audioRecord: AudioRecord? = null
    private var recordingJob: Job? = null
    private val pcmStream = ByteArrayOutputStream()
    private var recordingStartMs: Long = 0L

    fun hasMicrophonePermission(): Boolean {
        return permissionManager.isGranted(CapkidiPermission.MICROPHONE)
    }

    /**
     * Starts recording audio from the device microphone.
     * If `RECORD_AUDIO` is not granted, returns [VoiceErrorType.MICROPHONE_PERMISSION_REQUIRED].
     */
    @SuppressLint("MissingPermission")
    fun startRecording(
        scope: CoroutineScope,
        maxDurationSeconds: Int = 10,
        autoStopOnSilence: Boolean = true,
        onAutoStopped: (AudioRecordOutcome) -> Unit = {}
    ): VoiceError? {
        if (!hasMicrophonePermission()) {
            return VoiceError(
                type = VoiceErrorType.MICROPHONE_PERMISSION_REQUIRED,
                message = "Capkidi membutuhkan izin microphone untuk voice assistant."
            )
        }

        if (_isRecording.value) {
            stopAndReleaseInternal()
        }

        val minBufferSize = AudioRecord.getMinBufferSize(
            SAMPLE_RATE_HZ,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )

        if (minBufferSize == AudioRecord.ERROR || minBufferSize == AudioRecord.ERROR_BAD_VALUE) {
            return VoiceError(
                type = VoiceErrorType.MICROPHONE_UNAVAILABLE,
                message = "Konfigurasi microphone 16kHz tidak didukung pada perangkat ini."
            )
        }

        return try {
            val recorder = AudioRecord(
                MediaRecorder.AudioSource.MIC,
                SAMPLE_RATE_HZ,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                minBufferSize * 2
            )

            if (recorder.state != AudioRecord.STATE_INITIALIZED) {
                recorder.release()
                return VoiceError(
                    type = VoiceErrorType.MICROPHONE_UNAVAILABLE,
                    message = "Microphone perangkat tidak dapat diinisialisasi."
                )
            }

            synchronized(pcmStream) {
                pcmStream.reset()
            }
            recordingStartMs = System.currentTimeMillis()
            audioRecord = recorder
            recorder.startRecording()
            _isRecording.value = true

            val maxDurationMs = (maxDurationSeconds.coerceIn(3, 60)) * 1000L

            recordingJob = scope.launch(Dispatchers.IO) {
                val readBuffer = ShortArray(minBufferSize / 2)
                var hasDetectedSpeech = false
                var lastSpeechTimestamp = System.currentTimeMillis()

                while (isActive && _isRecording.value) {
                    val readCount = try {
                        recorder.read(readBuffer, 0, readBuffer.size)
                    } catch (_: Exception) {
                        -1
                    }

                    if (readCount > 0) {
                        var peak = 0
                        val byteChunk = ByteArray(readCount * 2)
                        for (i in 0 until readCount) {
                            val s = readBuffer[i].toInt()
                            val absVal = abs(s)
                            if (absVal > peak) peak = absVal
                            byteChunk[i * 2] = (s and 0xFF).toByte()
                            byteChunk[i * 2 + 1] = ((s shr 8) and 0xFF).toByte()
                        }

                        synchronized(pcmStream) {
                            pcmStream.write(byteChunk)
                        }

                        _amplitudeLevel.value = (peak / 32768f).coerceIn(0f, 1f)

                        val now = System.currentTimeMillis()
                        if (peak > SILENCE_THRESHOLD_AMPLITUDE) {
                            hasDetectedSpeech = true
                            lastSpeechTimestamp = now
                        }

                        val elapsed = now - recordingStartMs
                        val shouldAutoStopBySilence = autoStopOnSilence &&
                            hasDetectedSpeech &&
                            (now - lastSpeechTimestamp >= SILENCE_AUTO_STOP_MS) &&
                            elapsed >= 1_200L

                        if (elapsed >= maxDurationMs || shouldAutoStopBySilence) {
                            val outcome = finishRecordingInternal()
                            withContext(Dispatchers.Main) {
                                onAutoStopped(outcome)
                            }
                            break
                        }
                    } else if (readCount < 0) {
                        break
                    }
                }
            }
            null
        } catch (_: SecurityException) {
            VoiceError(
                type = VoiceErrorType.MICROPHONE_PERMISSION_REQUIRED,
                message = "Capkidi membutuhkan izin microphone untuk voice assistant."
            )
        } catch (e: Exception) {
            VoiceError(
                type = VoiceErrorType.RECORDING_FAILED,
                message = "Gagal memulai perekaman suara: ${e.message ?: "Error tidak diketahui"}"
            )
        }
    }

    /**
     * Stops active recording, returns the temporary [AudioRecordingPayload], and immediately
     * clears the raw PCM stream buffer.
     */
    suspend fun stopRecording(): AudioRecordOutcome = withContext(Dispatchers.IO) {
        recordingJob?.cancel()
        recordingJob = null
        finishRecordingInternal()
    }

    /**
     * Cancels recording and wipes any buffered audio immediately.
     */
    fun cancelAndCleanup() {
        recordingJob?.cancel()
        recordingJob = null
        stopAndReleaseInternal()
        synchronized(pcmStream) {
            pcmStream.reset()
        }
    }

    private fun finishRecordingInternal(): AudioRecordOutcome {
        val elapsedMs = (System.currentTimeMillis() - recordingStartMs).coerceAtLeast(300L)
        stopAndReleaseInternal()

        val rawPcm: ByteArray
        synchronized(pcmStream) {
            rawPcm = pcmStream.toByteArray()
            pcmStream.reset()
        }

        // If running on an emulator where mic buffer returns 0 bytes, generate a minimal valid WAV header
        return if (rawPcm.isEmpty()) {
            val fallbackPayload = buildSyntheticWavPayload(
                durationMs = elapsedMs,
                simulatedPromptHint = null
            )
            AudioRecordOutcome.Success(fallbackPayload)
        } else {
            val wavBytes = wrapPcmInWavHeader(
                pcmData = rawPcm,
                sampleRate = SAMPLE_RATE_HZ,
                channels = 1,
                bitsPerSample = 16
            )
            // Zero out raw PCM array immediately
            rawPcm.fill(0)
            AudioRecordOutcome.Success(
                AudioRecordingPayload(
                    wavBytes = wavBytes,
                    sampleRateHz = SAMPLE_RATE_HZ,
                    channels = 1,
                    durationMs = elapsedMs,
                    isSimulatedTestAudio = false
                )
            )
        }
    }

    private fun stopAndReleaseInternal() {
        _isRecording.value = false
        _amplitudeLevel.value = 0f
        val current = audioRecord
        audioRecord = null
        if (current != null) {
            try {
                if (current.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                    current.stop()
                }
            } catch (_: Exception) {
            }
            try {
                current.release()
            } catch (_: Exception) {
            }
        }
    }
}
