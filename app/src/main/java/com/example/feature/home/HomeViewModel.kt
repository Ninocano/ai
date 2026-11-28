package com.example.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.model.OrbState
import com.example.core.orchestrator.MasterOrchestrator
import com.example.core.orchestrator.OrchestratorExecutionReport
import com.example.core.realtime.WebSourceCitation
import com.example.core.voice.VoiceController
import com.example.core.voice.VoicePipelineReport
import com.example.core.voice.VoiceRuntimeSettings
import com.example.core.voice.VoiceState
import com.example.domain.model.CapkidiSettings
import com.example.domain.repository.SettingsRepository
import com.example.domain.usecase.ObserveSettingsUseCase
import com.example.service.floating.CapkidiFloatingService
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

data class HomeChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val isUser: Boolean,
    val text: String,
    val timestamp: Long = System.currentTimeMillis(),
    val sources: List<WebSourceCitation> = emptyList()
)

data class HomeUiState(
    val orbState: OrbState = OrbState.IDLE,
    val messages: List<HomeChatMessage> = emptyList(),
    val inputText: String = "",
    val isVoiceModeActive: Boolean = false,
    val isQuickActionSheetOpen: Boolean = false,
    val isOnline: Boolean = true,
    val voiceStatusMessage: String? = null,
    val hasOverlayPermission: Boolean = false,
    val isFloatingServiceActive: Boolean = false,
    val settings: CapkidiSettings = CapkidiSettings(),
    val lastOrchestratorReport: OrchestratorExecutionReport? = null
)

class HomeViewModel(
    observeSettingsUseCase: ObserveSettingsUseCase,
    private val settingsRepository: SettingsRepository,
    private val masterOrchestrator: MasterOrchestrator? = null,
    private val voiceController: VoiceController? = null
) : ViewModel() {

    private val _orbState = MutableStateFlow(OrbState.IDLE)
    private val _messages = MutableStateFlow<List<HomeChatMessage>>(emptyList())
    private val _inputText = MutableStateFlow("")
    private val _isVoiceModeActive = MutableStateFlow(false)
    private val _isQuickActionSheetOpen = MutableStateFlow(false)
    private val _voiceStatusMessage = MutableStateFlow<String?>(null)
    private val _hasOverlayPermission = MutableStateFlow(false)
    private val _lastReport = MutableStateFlow<OrchestratorExecutionReport?>(null)

    private var lastHandledVoiceReport: VoicePipelineReport? = null

    init {
        if (voiceController != null) {
            viewModelScope.launch {
                voiceController.voiceState.collect { vState ->
                    val mapped = vState.toOrbState()
                    _orbState.value = mapped
                    CapkidiFloatingService.updateFloatingOrbState(mapped)

                    // Automatically enter voice overlay if wake word triggers listening
                    if (vState == VoiceState.LISTENING && !_isVoiceModeActive.value) {
                        _isVoiceModeActive.value = true
                    }
                }
            }
            viewModelScope.launch {
                voiceController.lastPipelineReport.collect { report ->
                    if (report != null && report !== lastHandledVoiceReport) {
                        lastHandledVoiceReport = report
                        if (report.orchestratorReport != null) {
                            _lastReport.value = report.orchestratorReport
                        }
                        val userTranscript = report.sttResult?.text?.trim().orEmpty()
                        val assistantReply = report.responseText.trim()

                        if (userTranscript.isNotEmpty()) {
                            appendMessage(
                                HomeChatMessage(
                                    isUser = true,
                                    text = userTranscript
                                )
                            )
                        }
                        if (assistantReply.isNotEmpty()) {
                            appendMessage(
                                HomeChatMessage(
                                    isUser = false,
                                    text = assistantReply,
                                    sources = report.orchestratorReport?.sources.orEmpty()
                                )
                            )
                        }
                        // Return from voice mode to normal conversation view when finished
                        _isVoiceModeActive.value = false
                        _voiceStatusMessage.value = null
                    }
                }
            }
            viewModelScope.launch {
                voiceController.lastVoiceError.collect { err ->
                    _voiceStatusMessage.value = err?.message
                }
            }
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
        }
    }

    private val coreFlow = combine(
        _orbState,
        _messages,
        _inputText,
        _isVoiceModeActive,
        _isQuickActionSheetOpen
    ) { orbState, messages, inputText, isVoiceMode, isQuickSheet ->
        HomeUiState(
            orbState = orbState,
            messages = messages,
            inputText = inputText,
            isVoiceModeActive = isVoiceMode,
            isQuickActionSheetOpen = isQuickSheet
        )
    }

    val uiState: StateFlow<HomeUiState> = combine(
        coreFlow,
        _voiceStatusMessage,
        _hasOverlayPermission,
        CapkidiFloatingService.isFloatingActive,
        observeSettingsUseCase()
    ) { base, voiceMsg, hasOverlay, isFloatingActive, settings ->
        base.copy(
            voiceStatusMessage = voiceMsg,
            hasOverlayPermission = hasOverlay,
            isFloatingServiceActive = isFloatingActive,
            settings = settings,
            lastOrchestratorReport = _lastReport.value
        )
    }.combine(_lastReport) { state, report ->
        state.copy(lastOrchestratorReport = report)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HomeUiState()
    )

    fun onInputTextChanged(newText: String) {
        _inputText.value = newText
    }

    fun sendMessage(overrideText: String? = null) {
        val rawText = overrideText ?: _inputText.value
        val trimmed = rawText.trim()
        if (trimmed.isEmpty()) return

        if (overrideText == null) {
            _inputText.value = ""
        }
        _isQuickActionSheetOpen.value = false

        appendMessage(
            HomeChatMessage(
                isUser = true,
                text = trimmed
            )
        )

        val orchestrator = masterOrchestrator
        if (orchestrator == null) {
            appendMessage(
                HomeChatMessage(
                    isUser = false,
                    text = "Sistem AI Capkidi belum siap. Silakan periksa pengaturan model AI."
                )
            )
            return
        }

        viewModelScope.launch {
            setOrbState(OrbState.THINKING)
            val report = orchestrator.processUserInput(trimmed)
            _lastReport.value = report

            if (report.toolCall != null) {
                setOrbState(OrbState.EXECUTING)
                delay(240L)
            }

            val reply = report.finalResponse.ifBlank {
                "Siap, perintah sudah diproses."
            }

            appendMessage(
                HomeChatMessage(
                    isUser = false,
                    text = reply,
                    sources = report.sources
                )
            )

            val failed = report.toolResult != null && !report.toolResult.success
            if (failed) {
                setOrbState(OrbState.ERROR)
                delay(900L)
            }
            setOrbState(OrbState.IDLE)
        }
    }

    fun startVoiceMode() {
        _isQuickActionSheetOpen.value = false
        _voiceStatusMessage.value = null
        _isVoiceModeActive.value = true

        val vc = voiceController
        if (vc != null) {
            val err = vc.startListeningFromMicrophone()
            if (err != null) {
                _voiceStatusMessage.value = err.message
            }
        } else {
            setOrbState(OrbState.LISTENING)
        }
    }

    fun onVoiceModeOrbTapped() {
        val vc = voiceController
        if (vc != null) {
            when (vc.voiceState.value) {
                VoiceState.LISTENING -> {
                    viewModelScope.launch {
                        vc.stopListeningAndTranscribe(continueToOrchestratorAndTts = true)
                    }
                }
                VoiceState.IDLE,
                VoiceState.ERROR -> {
                    val err = vc.startListeningFromMicrophone()
                    if (err != null) {
                        _voiceStatusMessage.value = err.message
                    }
                }
                VoiceState.SPEAKING -> {
                    cancelVoiceMode()
                }
                else -> Unit
            }
        } else {
            cancelVoiceMode()
        }
    }

    fun cancelVoiceMode() {
        voiceController?.cancelOrInterrupt()
        _isVoiceModeActive.value = false
        _voiceStatusMessage.value = null
        setOrbState(OrbState.IDLE)
    }

    fun clearConversation() {
        _messages.value = emptyList()
        _lastReport.value = null
        _isQuickActionSheetOpen.value = false
        setOrbState(OrbState.IDLE)
    }

    fun openQuickActionSheet() {
        _isQuickActionSheetOpen.value = true
    }

    fun dismissQuickActionSheet() {
        _isQuickActionSheetOpen.value = false
    }

    fun setOrbState(newState: OrbState) {
        if (newState == OrbState.IDLE && voiceController != null &&
            voiceController.voiceState.value != VoiceState.IDLE
        ) {
            voiceController.cancelOrInterrupt()
        }
        _orbState.value = newState
        CapkidiFloatingService.updateFloatingOrbState(newState)
    }

    fun cycleOrbState() {
        val vc = voiceController
        if (vc != null && vc.voiceState.value in setOf(
                VoiceState.SPEAKING,
                VoiceState.LISTENING,
                VoiceState.PROCESSING_STT,
                VoiceState.THINKING,
                VoiceState.EXECUTING
            )
        ) {
            vc.cancelOrInterrupt()
            setOrbState(OrbState.IDLE)
            return
        }
        val next = _orbState.value.next()
        setOrbState(next)
    }

    fun onOrbLongPressed() {
        startVoiceMode()
    }

    fun refreshOverlayPermission(granted: Boolean) {
        _hasOverlayPermission.value = granted
    }

    fun setFloatingAssistantEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setFloatingAssistantEnabled(enabled)
        }
    }

    fun sendCommandToOrchestrator(userInput: String) {
        sendMessage(userInput)
    }

    private fun appendMessage(message: HomeChatMessage) {
        _messages.update { current -> current + message }
    }

    class Factory(
        private val observeSettingsUseCase: ObserveSettingsUseCase,
        private val settingsRepository: SettingsRepository,
        private val masterOrchestrator: MasterOrchestrator? = null,
        private val voiceController: VoiceController? = null
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return HomeViewModel(
                observeSettingsUseCase = observeSettingsUseCase,
                settingsRepository = settingsRepository,
                masterOrchestrator = masterOrchestrator,
                voiceController = voiceController
            ) as T
        }
    }
}
