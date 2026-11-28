package com.example.feature.voice_test

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.ai.AICategory
import com.example.core.ai.ModelCapability
import com.example.core.ai.ProviderType
import com.example.core.ai.SlotPriority
import com.example.core.tools.CapkidiPermission
import com.example.core.tools.PermissionManager
import com.example.core.voice.SpeechSynthesisResult
import com.example.core.voice.TranscriptionResult
import com.example.core.voice.VoiceController
import com.example.core.voice.VoiceError
import com.example.core.voice.VoicePipelineReport
import com.example.core.voice.VoiceRuntimeSettings
import com.example.core.voice.VoiceState
import com.example.core.voice.WakeWordLifecycleState
import com.example.data.repository.AIRepository
import com.example.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class VoiceTestUiState(
    val voiceState: VoiceState = VoiceState.IDLE,
    val wakeWordState: WakeWordLifecycleState = WakeWordLifecycleState.STOPPED,
    val wakePhrase: String = "Hey Cap",
    val hasMicPermission: Boolean = false,
    val isRecording: Boolean = false,
    val sttPromptHint: String = "nyalakan senter",
    val lastSttResult: TranscriptionResult? = null,
    val ttsInputText: String = "Hello, saya Capkidi.",
    val lastTtsResult: SpeechSynthesisResult? = null,
    val wakeCommandInput: String = "Hey Cap, nyalakan senter",
    val lastPipelineReport: VoicePipelineReport? = null,
    val lastError: VoiceError? = null,
    val sttConfiguredSummary: String = "",
    val ttsConfiguredSummary: String = "",
    val statusNotice: String? = null
)

class VoiceTestViewModel(
    val voiceController: VoiceController,
    private val aiRepository: AIRepository,
    private val settingsRepository: SettingsRepository,
    private val permissionManager: PermissionManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        VoiceTestUiState(
            hasMicPermission = permissionManager.isGranted(CapkidiPermission.MICROPHONE)
        )
    )
    val uiState: StateFlow<VoiceTestUiState> = _uiState.asStateFlow()

    val voiceState: StateFlow<VoiceState> = voiceController.voiceState

    init {
        viewModelScope.launch {
            settingsRepository.settingsFlow.collect { s ->
                val langCode = if (s.selectedLanguage.lowercase().contains("english")) "en" else "id"
                voiceController.applySettings(
                    VoiceRuntimeSettings(
                        wakeWordEnabled = s.wakeWordEnabled,
                        wakePhrase = s.wakePhrase,
                        languageCode = langCode,
                        voiceName = s.selectedVoice,
                        speed = s.voiceSpeed,
                        pitch = s.voicePitch,
                        autoStopListening = s.autoStopListening,
                        maxRecordingDurationSeconds = s.maxRecordingDurationSeconds,
                        disableVoice = s.disableVoice,
                        disableWakeWord = s.disableWakeWord
                    )
                )
            }
        }

        viewModelScope.launch {
            voiceController.voiceState.collect { vState ->
                _uiState.update { it.copy(voiceState = vState) }
            }
        }

        viewModelScope.launch {
            voiceController.wakeWordEngine.state.collect { wState ->
                _uiState.update { it.copy(wakeWordState = wState) }
            }
        }

        viewModelScope.launch {
            voiceController.wakeWordEngine.currentWakePhrase.collect { phrase ->
                _uiState.update { it.copy(wakePhrase = phrase) }
            }
        }

        viewModelScope.launch {
            voiceController.lastPipelineReport.collect { report ->
                _uiState.update { it.copy(lastPipelineReport = report) }
            }
        }

        viewModelScope.launch {
            voiceController.lastVoiceError.collect { err ->
                _uiState.update { it.copy(lastError = err) }
            }
        }

        viewModelScope.launch {
            aiRepository.configurationFlow.collect { snapshot ->
                val sttGroup = snapshot.categories[AICategory.STT]
                val ttsGroup = snapshot.categories[AICategory.TTS]
                val sttSummary = sttGroup?.orderedSlots()
                    ?.filter { it.enabled && it.modelId.isNotBlank() }
                    ?.joinToString(" -> ") { "${it.priority.displayName}: ${it.provider.displayName} (${it.modelId})" }
                    ?.ifBlank { "Belum ada slot STT aktif" }
                    ?: "Belum ada slot STT aktif"
                val ttsSummary = ttsGroup?.orderedSlots()
                    ?.filter { it.enabled && it.modelId.isNotBlank() }
                    ?.joinToString(" -> ") { "${it.priority.displayName}: ${it.provider.displayName} (${it.modelId})" }
                    ?.ifBlank { "Belum ada slot TTS aktif" }
                    ?: "Belum ada slot TTS aktif"

                _uiState.update {
                    it.copy(
                        sttConfiguredSummary = sttSummary,
                        ttsConfiguredSummary = ttsSummary
                    )
                }
            }
        }
    }

    fun refreshMicPermission() {
        val granted = permissionManager.isGranted(CapkidiPermission.MICROPHONE)
        _uiState.update { it.copy(hasMicPermission = granted) }
    }

    fun updateSttPromptHint(hint: String) {
        _uiState.update { it.copy(sttPromptHint = hint) }
    }

    fun updateTtsInputText(text: String) {
        _uiState.update { it.copy(ttsInputText = text) }
    }

    fun updateWakeCommandInput(text: String) {
        _uiState.update { it.copy(wakeCommandInput = text) }
    }

    fun applyQuickLocalTestVoiceSlots() {
        viewModelScope.launch {
            val sttGroup = aiRepository.getCategoryGroup(AICategory.STT)
            val ttsGroup = aiRepository.getCategoryGroup(AICategory.TTS)

            aiRepository.updateModelSlotConfig(
                sttGroup.primary.copy(
                    provider = ProviderType.OPENROUTER,
                    modelId = "local/capkidi-local-stt",
                    enabled = true,
                    capabilities = setOf(ModelCapability.AUDIO_INPUT, ModelCapability.TEXT_OUTPUT)
                )
            )
            aiRepository.updateModelSlotConfig(
                ttsGroup.primary.copy(
                    provider = ProviderType.OPENROUTER,
                    modelId = "local/capkidi-local-tts",
                    enabled = true,
                    capabilities = setOf(ModelCapability.TEXT_INPUT, ModelCapability.AUDIO_OUTPUT)
                )
            )
            _uiState.update {
                it.copy(
                    statusNotice = "Configured Primary STT (local/capkidi-local-stt) & Primary TTS (local/capkidi-local-tts) for instant testing."
                )
            }
        }
    }

    fun configureFailoverDemoSlots() {
        viewModelScope.launch {
            val sttGroup = aiRepository.getCategoryGroup(AICategory.STT)
            val ttsGroup = aiRepository.getCategoryGroup(AICategory.TTS)

            aiRepository.updateModelSlotConfig(
                sttGroup.primary.copy(
                    priority = SlotPriority.PRIMARY,
                    provider = ProviderType.OPENROUTER,
                    modelId = "openai/gpt-4o-mini-text-only",
                    enabled = true,
                    capabilities = setOf(ModelCapability.TEXT_INPUT, ModelCapability.TEXT_OUTPUT)
                )
            )
            aiRepository.updateModelSlotConfig(
                sttGroup.fallback.copy(
                    priority = SlotPriority.FALLBACK,
                    provider = ProviderType.OPENROUTER,
                    modelId = "local/capkidi-local-stt-whisper",
                    enabled = true,
                    capabilities = setOf(ModelCapability.AUDIO_INPUT, ModelCapability.TEXT_OUTPUT)
                )
            )

            aiRepository.updateModelSlotConfig(
                ttsGroup.primary.copy(
                    priority = SlotPriority.PRIMARY,
                    provider = ProviderType.OPENROUTER,
                    modelId = "meta-llama/llama-3-8b-text",
                    enabled = true,
                    capabilities = setOf(ModelCapability.TEXT_INPUT, ModelCapability.TEXT_OUTPUT)
                )
            )
            aiRepository.updateModelSlotConfig(
                ttsGroup.fallback.copy(
                    priority = SlotPriority.FALLBACK,
                    provider = ProviderType.OPENROUTER,
                    modelId = "local/capkidi-local-tts-voice",
                    enabled = true,
                    capabilities = setOf(ModelCapability.TEXT_INPUT, ModelCapability.AUDIO_OUTPUT)
                )
            )
            _uiState.update {
                it.copy(
                    statusNotice = "Failover Demo Configured: Primary STT/TTS set to unsupported text-only models; Fallback STT/TTS set to audio-capable models."
                )
            }
        }
    }

    fun onStartOrStopSttRecording() {
        refreshMicPermission()
        val current = _uiState.value
        if (current.isRecording || voiceController.voiceState.value == VoiceState.LISTENING) {
            _uiState.update { it.copy(isRecording = false) }
            viewModelScope.launch {
                val res = voiceController.stopListeningAndTranscribe(
                    continueToOrchestratorAndTts = false,
                    simulatedPromptHint = current.sttPromptHint
                )
                _uiState.update { it.copy(lastSttResult = res) }
            }
        } else {
            val err = voiceController.startListeningFromMicrophone()
            if (err == null) {
                _uiState.update {
                    it.copy(
                        isRecording = true,
                        statusNotice = "Recording microphone audio... Tap STOP RECORDING to transcribe."
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        isRecording = false,
                        lastSttResult = TranscriptionResult(
                            success = false,
                            text = "",
                            error = err
                        )
                    )
                }
            }
        }
    }

    fun runSttTestWithSimulatedAudio() {
        viewModelScope.launch {
            ensureDefaultVoiceModelIfBlank()
            val res = voiceController.stopListeningAndTranscribe(
                continueToOrchestratorAndTts = false,
                simulatedPromptHint = _uiState.value.sttPromptHint
            )
            _uiState.update { it.copy(lastSttResult = res) }
        }
    }

    fun runTtsSpeakTest() {
        val text = _uiState.value.ttsInputText.trim().ifEmpty { "Hello, saya Capkidi." }
        viewModelScope.launch {
            ensureDefaultVoiceModelIfBlank()
            val res = voiceController.speakText(text)
            _uiState.update { it.copy(lastTtsResult = res) }
        }
    }

    fun runWakeWordAndFullPipelineTest(utterance: String = _uiState.value.wakeCommandInput) {
        viewModelScope.launch {
            ensureDefaultVoiceModelIfBlank()
            val report = voiceController.processWakeWordUtterance(utterance)
            _uiState.update { state ->
                state.copy(
                    lastSttResult = report.sttResult ?: state.lastSttResult,
                    lastTtsResult = report.ttsResult ?: state.lastTtsResult
                )
            }
        }
    }

    fun onOrbTapped() {
        refreshMicPermission()
        voiceController.onOrbTapped()
        _uiState.update {
            it.copy(isRecording = voiceController.voiceState.value == VoiceState.LISTENING)
        }
    }

    fun cancelActiveVoiceSession() {
        voiceController.cancelOrInterrupt()
        _uiState.update {
            it.copy(
                isRecording = false,
                statusNotice = "Voice session cancelled & returned to IDLE."
            )
        }
    }

    private suspend fun ensureDefaultVoiceModelIfBlank() {
        val sttGroup = aiRepository.getCategoryGroup(AICategory.STT)
        val hasStt = sttGroup.orderedSlots().any { it.enabled && it.modelId.isNotBlank() }
        if (!hasStt) {
            aiRepository.updateModelSlotConfig(
                sttGroup.primary.copy(
                    modelId = "local/capkidi-local-stt",
                    enabled = true,
                    capabilities = setOf(ModelCapability.AUDIO_INPUT, ModelCapability.TEXT_OUTPUT)
                )
            )
        }

        val ttsGroup = aiRepository.getCategoryGroup(AICategory.TTS)
        val hasTts = ttsGroup.orderedSlots().any { it.enabled && it.modelId.isNotBlank() }
        if (!hasTts) {
            aiRepository.updateModelSlotConfig(
                ttsGroup.primary.copy(
                    modelId = "local/capkidi-local-tts",
                    enabled = true,
                    capabilities = setOf(ModelCapability.TEXT_INPUT, ModelCapability.AUDIO_OUTPUT)
                )
            )
        }
    }

    class Factory(
        private val voiceController: VoiceController,
        private val aiRepository: AIRepository,
        private val settingsRepository: SettingsRepository,
        private val permissionManager: PermissionManager
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return VoiceTestViewModel(
                voiceController = voiceController,
                aiRepository = aiRepository,
                settingsRepository = settingsRepository,
                permissionManager = permissionManager
            ) as T
        }
    }
}
