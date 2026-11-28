package com.example.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.common.SecureSecretStore
import com.example.core.memory.MemoryEngine
import com.example.core.notification.NotificationIntelligenceManager
import com.example.core.orchestrator.MasterOrchestrator
import com.example.core.vision.VisionController
import com.example.data.tools.AndroidMediaControllerHelper
import com.example.domain.model.CapkidiSettings
import com.example.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SettingsUiState(
    val settings: CapkidiSettings = CapkidiSettings(),
    val hasOverlayPermission: Boolean = false,
    val hasNotificationAccess: Boolean = false,
    val hasCameraPermission: Boolean = false,
    val hasMicrophonePermission: Boolean = false,
    val hasLocationPermission: Boolean = false,
    val isKeystoreReady: Boolean = false,
    val liveMemoryCount: Int = 0,
    val statusBannerMessage: String? = null
)

class SettingsViewModel(
    private val repository: SettingsRepository,
    private val secureSecretStore: SecureSecretStore,
    private val notificationManager: NotificationIntelligenceManager? = null,
    private val visionController: VisionController? = null,
    private val memoryEngine: MemoryEngine? = null,
    private val masterOrchestrator: MasterOrchestrator? = null
) : ViewModel() {

    private val _hasOverlayPermission = MutableStateFlow(false)
    private val _hasNotificationAccess = MutableStateFlow(false)
    private val _hasCameraPermission = MutableStateFlow(false)
    private val _hasMicrophonePermission = MutableStateFlow(false)
    private val _hasLocationPermission = MutableStateFlow(false)
    private val _liveMemoryCount = MutableStateFlow(0)
    private val _statusBannerMessage = MutableStateFlow<String?>(null)
    private val _isKeystoreReady = MutableStateFlow(secureSecretStore.isKeystoreReady())

    init {
        memoryEngine?.let { engine ->
            viewModelScope.launch {
                engine.observeActiveMemories().collect { items ->
                    _liveMemoryCount.value = items.size
                }
            }
        }
    }

    val uiState: StateFlow<SettingsUiState> = combine(
        repository.settingsFlow,
        _hasOverlayPermission,
        _hasNotificationAccess,
        _hasCameraPermission,
        _statusBannerMessage
    ) { settings, hasOverlay, hasNotif, hasCamera, bannerMessage ->
        // Sync live runtime policies with Notification, Media, Vision, Memory, and Orchestrator
        notificationManager?.updatePrivacyConfiguration(
            allowedKeys = settings.allowedNotificationApps,
            analysisEnabled = settings.notificationAnalysisEnabled
        )
        AndroidMediaControllerHelper.mediaControlEnabled = settings.mediaControlEnabled
        visionController?.setVisionAnalysisEnabled(settings.visionAnalysisEnabled && !settings.disableCamera)
        memoryEngine?.setMemoryEnabled(settings.memoryEnabled)
        memoryEngine?.setAllowMemoryContext(settings.allowMemoryContext)
        masterOrchestrator?.apply {
            webAccessEnabled = settings.webAccessEnabled
            newsSearchEnabled = settings.newsSearchEnabled
            weatherEnabled = settings.weatherEnabled
            researchEnabled = settings.researchEnabled
        }

        SettingsUiState(
            settings = settings,
            hasOverlayPermission = hasOverlay,
            hasNotificationAccess = hasNotif,
            hasCameraPermission = hasCamera,
            hasMicrophonePermission = _hasMicrophonePermission.value,
            hasLocationPermission = _hasLocationPermission.value,
            isKeystoreReady = _isKeystoreReady.value,
            liveMemoryCount = _liveMemoryCount.value,
            statusBannerMessage = bannerMessage
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SettingsUiState()
    )

    fun refreshOverlayPermission(granted: Boolean) {
        _hasOverlayPermission.value = granted
    }

    fun refreshStep5Permissions(
        notificationAccessGranted: Boolean,
        cameraPermissionGranted: Boolean,
        microphonePermissionGranted: Boolean = _hasMicrophonePermission.value,
        locationPermissionGranted: Boolean = _hasLocationPermission.value
    ) {
        _hasNotificationAccess.value = notificationAccessGranted
        _hasCameraPermission.value = cameraPermissionGranted
        _hasMicrophonePermission.value = microphonePermissionGranted
        _hasLocationPermission.value = locationPermissionGranted
    }

    fun setNotificationAnalysisEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setNotificationAnalysisEnabled(enabled)
            _statusBannerMessage.value =
                if (enabled) "Notification AI Analysis: ON" else "Notification AI Analysis: OFF"
        }
    }

    fun setNotificationAppAllowed(appKey: String, displayName: String, allowed: Boolean) {
        viewModelScope.launch {
            repository.setNotificationAppAllowed(appKey, allowed)
            _statusBannerMessage.value =
                "$displayName notification access: ${if (allowed) "ON" else "OFF"}"
        }
    }

    fun setMediaControlEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setMediaControlEnabled(enabled)
            AndroidMediaControllerHelper.mediaControlEnabled = enabled
            _statusBannerMessage.value =
                if (enabled) "Media Control: ON" else "Media Control: OFF"
        }
    }

    fun setVisionAnalysisEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setVisionAnalysisEnabled(enabled)
            visionController?.setVisionAnalysisEnabled(enabled)
            _statusBannerMessage.value =
                if (enabled) "Vision Analysis: ON" else "Vision Analysis: OFF"
        }
    }

    fun setDisableCamera(disabled: Boolean) {
        viewModelScope.launch {
            repository.setDisableCamera(disabled)
            visionController?.setVisionAnalysisEnabled(!disabled)
            _statusBannerMessage.value =
                if (disabled) "Privacy: Camera & Vision disabled" else "Privacy: Camera & Vision enabled"
        }
    }

    // STEP 6: Real-Time & Memory controls
    fun setWebAccessEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setWebAccessEnabled(enabled)
            masterOrchestrator?.webAccessEnabled = enabled
            _statusBannerMessage.value =
                if (enabled) "Web Access: ON" else "Web Access: OFF"
        }
    }

    fun setNewsSearchEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setNewsSearchEnabled(enabled)
            masterOrchestrator?.newsSearchEnabled = enabled
            _statusBannerMessage.value =
                if (enabled) "News Search: ON" else "News Search: OFF"
        }
    }

    fun setWeatherEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setWeatherEnabled(enabled)
            masterOrchestrator?.weatherEnabled = enabled
            _statusBannerMessage.value =
                if (enabled) "Weather Real-Time: ON" else "Weather Real-Time: OFF"
        }
    }

    fun setResearchEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setResearchEnabled(enabled)
            masterOrchestrator?.researchEnabled = enabled
            _statusBannerMessage.value =
                if (enabled) "Web Research Engine: ON" else "Web Research Engine: OFF"
        }
    }

    fun setAllowMemoryContext(allowed: Boolean) {
        viewModelScope.launch {
            repository.setAllowMemoryContext(allowed)
            memoryEngine?.setAllowMemoryContext(allowed)
            _statusBannerMessage.value =
                if (allowed) "Allow Memory Context: ON" else "Allow Memory Context: OFF"
        }
    }

    fun setWakeWordSensitivity(sensitivity: Float) {
        viewModelScope.launch {
            repository.setWakeWordSensitivity(sensitivity)
        }
    }

    fun cycleTheme(currentTheme: String) {
        val nextIndex = (THEMES.indexOf(currentTheme) + 1) % THEMES.size
        val nextTheme = THEMES[nextIndex]
        viewModelScope.launch {
            repository.setTheme(nextTheme)
            _statusBannerMessage.value = "Theme set to $nextTheme"
        }
    }

    fun cyclePersonality(currentPersonality: String) {
        val nextIndex = (PERSONALITIES.indexOf(currentPersonality) + 1) % PERSONALITIES.size
        val nextPersonality = PERSONALITIES[nextIndex]
        viewModelScope.launch {
            repository.setPersonality(nextPersonality)
            _statusBannerMessage.value = "Assistant personality set to $nextPersonality"
        }
    }

    fun setOnboardingCompleted(completed: Boolean) {
        viewModelScope.launch {
            repository.setOnboardingCompleted(completed)
        }
    }

    fun cycleModelOption(categoryKey: String, currentModel: String) {
        val options = MODEL_PRESETS[categoryKey] ?: listOf(currentModel)
        val nextIndex = (options.indexOf(currentModel) + 1) % options.size
        val nextModel = options[nextIndex]
        viewModelScope.launch {
            repository.setModelSelection(categoryKey, nextModel)
            _statusBannerMessage.value = "$categoryKey model updated to $nextModel"
        }
    }

    fun setWakeWordEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setWakeWordEnabled(enabled)
            _statusBannerMessage.value =
                if (enabled) "Wake word detector enabled (Foreground/Floating active)" else "Wake word detector disabled"
        }
    }

    fun setWakePhrase(phrase: String) {
        val clean = phrase.trim().ifEmpty { "Hey Cap" }
        viewModelScope.launch {
            repository.setWakePhrase(clean)
            _statusBannerMessage.value = "Wake phrase updated to \"$clean\""
        }
    }

    fun cycleWakePhrase(currentPhrase: String) {
        val nextIndex = (WAKE_PHRASES.indexOf(currentPhrase) + 1) % WAKE_PHRASES.size
        val nextPhrase = WAKE_PHRASES[nextIndex]
        setWakePhrase(nextPhrase)
    }

    fun cycleLanguage(currentLanguage: String) {
        val nextIndex = (LANGUAGES.indexOf(currentLanguage) + 1) % LANGUAGES.size
        val nextLang = LANGUAGES[nextIndex]
        viewModelScope.launch {
            repository.setSelectedLanguage(nextLang)
            _statusBannerMessage.value = "Language set to $nextLang"
        }
    }

    fun cycleVoice(currentVoice: String) {
        val nextIndex = (VOICES.indexOf(currentVoice) + 1) % VOICES.size
        val nextVoice = VOICES[nextIndex]
        viewModelScope.launch {
            repository.setVoiceSelection(nextVoice)
            _statusBannerMessage.value = "Voice profile set to $nextVoice"
        }
    }

    fun setVoiceSpeed(speed: Float) {
        viewModelScope.launch {
            repository.setVoiceSpeed(speed)
        }
    }

    fun setVoicePitch(pitch: Float) {
        viewModelScope.launch {
            repository.setVoicePitch(pitch)
        }
    }

    fun setAutoStopListening(enabled: Boolean) {
        viewModelScope.launch {
            repository.setAutoStopListening(enabled)
            _statusBannerMessage.value =
                if (enabled) "Auto Stop Listening on silence enabled" else "Auto Stop Listening disabled"
        }
    }

    fun cycleMaxRecordingDuration(currentSeconds: Int) {
        val nextIndex = (MAX_DURATIONS.indexOf(currentSeconds) + 1) % MAX_DURATIONS.size
        val nextSeconds = MAX_DURATIONS[nextIndex]
        viewModelScope.launch {
            repository.setMaxRecordingDurationSeconds(nextSeconds)
            _statusBannerMessage.value = "Max Recording Duration set to ${nextSeconds}s"
        }
    }

    fun setDisableVoice(disabled: Boolean) {
        viewModelScope.launch {
            repository.setDisableVoice(disabled)
            _statusBannerMessage.value =
                if (disabled) "Privacy: Voice (STT & TTS) disabled" else "Privacy: Voice (STT & TTS) active"
        }
    }

    fun setDisableWakeWord(disabled: Boolean) {
        viewModelScope.launch {
            repository.setDisableWakeWord(disabled)
            _statusBannerMessage.value =
                if (disabled) "Privacy: Wake Word disabled" else "Privacy: Wake Word allowed"
        }
    }

    fun setProviderEnabled(providerKey: String, enabled: Boolean) {
        viewModelScope.launch {
            repository.setProviderEnabled(providerKey, enabled)
            _statusBannerMessage.value =
                "$providerKey provider ${if (enabled) "enabled" else "disabled"}"
        }
    }

    fun setPermissionPlaceholder(permissionKey: String, enabled: Boolean) {
        viewModelScope.launch {
            repository.setPermissionPlaceholder(permissionKey, enabled)
            _statusBannerMessage.value = "$permissionKey permission toggle set to $enabled"
        }
    }

    fun setFloatingAssistantEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setFloatingAssistantEnabled(enabled)
        }
    }

    fun setMemoryEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setMemoryEnabled(enabled)
            memoryEngine?.setMemoryEnabled(enabled)
            _statusBannerMessage.value =
                if (enabled) "Personal Memory: ON (Consent Granted)" else "Personal Memory: OFF (New memory disabled)"
        }
    }

    fun clearAiHistory() {
        viewModelScope.launch {
            masterOrchestrator?.clearConversationHistory()
            repository.clearAiHistory()
            _statusBannerMessage.value = "AI Conversation History cleared"
        }
    }

    fun clearNotificationHistory() {
        viewModelScope.launch {
            notificationManager?.clearAllEphemeralNotifications()
            repository.clearNotificationHistory()
            _statusBannerMessage.value = "Ephemeral Notification History cleared"
        }
    }

    fun clearMemory() {
        viewModelScope.launch {
            memoryEngine?.clearAllMemories()
            repository.clearMemoryStore()
            _statusBannerMessage.value = "All Local Memory records cleared"
        }
    }

    fun clearApiKeys() {
        viewModelScope.launch {
            secureSecretStore.clearAllSecrets()
            _statusBannerMessage.value = "All API Keys cleared from Android Keystore"
        }
    }

    fun resetSettingsOnly() {
        viewModelScope.launch {
            repository.resetAllSettings()
            _statusBannerMessage.value = "All Capkidi settings reset to defaults"
        }
    }

    fun clearEverything() {
        viewModelScope.launch {
            masterOrchestrator?.clearConversationHistory()
            notificationManager?.clearAllEphemeralNotifications()
            memoryEngine?.clearAllMemories()
            secureSecretStore.clearAllSecrets()
            repository.resetAllSettings()
            _statusBannerMessage.value = "Capkidi completely reset (History, Notifications, Memory, API Keys & Settings cleared)"
        }
    }

    fun dismissBanner() {
        _statusBannerMessage.value = null
    }

    companion object {
        val WAKE_PHRASES = listOf(
            "Hey Cap",
            "Hei Cap",
            "Capkidi"
        )

        val MAX_DURATIONS = listOf(5, 10, 15, 20, 30)

        val LANGUAGES = listOf(
            "Indonesia (ID)",
            "English (US)",
            "Bilingual (ID + EN)",
            "Japanese (JA)"
        )

        val THEMES = listOf(
            "Dark Companion",
            "Cyber Obsidian",
            "AMOLED Pitch Black"
        )

        val PERSONALITIES = listOf(
            "Modern Companion (Default)",
            "Concise Executive",
            "Casual Jakarta (Gue/Lu)",
            "Technical Architect"
        )

        val VOICES = listOf(
            "Nova (Warm Companion)",
            "Orion (Deep Calm)",
            "Lyra (Crisp Neutral)",
            "Vega (Expressive)"
        )

        val MODEL_PRESETS: Map<String, List<String>> = mapOf(
            "Text" to listOf(
                "Claude 3.7 Sonnet (Default)",
                "Gemini 2.5 Pro",
                "GPT-4o"
            ),
            "Reasoning" to listOf(
                "DeepSeek R1 / o3-mini",
                "Claude 3.7 Thinking",
                "Gemini 2.5 Flash Thinking"
            ),
            "Tool" to listOf(
                "Gemini 2.5 Flash",
                "Claude 3.5 Haiku",
                "GPT-4o Mini"
            ),
            "Vision" to listOf(
                "Gemini 2.5 Pro Vision",
                "Claude 3.7 Vision",
                "Qwen 2.5 VL 72B"
            ),
            "Notification" to listOf(
                "Gemini 2.5 Flash-Lite",
                "Llama 3.3 70B Fast",
                "Claude 3.5 Haiku"
            ),
            "Research" to listOf(
                "Perplexity Sonar Pro",
                "Gemini Deep Research",
                "Claude 3.7 Sonnet"
            ),
            "Summary" to listOf(
                "Gemini 2.5 Flash",
                "Claude 3.5 Haiku",
                "Mistral Small 3"
            ),
            "Memory" to listOf(
                "Text-Embedding-3-Small",
                "Gemini Text-Embedding-004",
                "BGE-M3 Multilingual"
            ),
            "Speech To Text" to listOf(
                "Whisper Large v3 Turbo",
                "Gemini Multimodal Audio",
                "Deepgram Nova-2"
            ),
            "Text To Speech" to listOf(
                "Capkidi Neural Voice v1",
                "ElevenLabs Turbo v2.5",
                "Kokoro 82M Neural"
            )
        )
    }

    class Factory(
        private val repository: SettingsRepository,
        private val secureSecretStore: SecureSecretStore,
        private val notificationManager: NotificationIntelligenceManager? = null,
        private val visionController: VisionController? = null,
        private val memoryEngine: MemoryEngine? = null,
        private val masterOrchestrator: MasterOrchestrator? = null
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SettingsViewModel(
                repository = repository,
                secureSecretStore = secureSecretStore,
                notificationManager = notificationManager,
                visionController = visionController,
                memoryEngine = memoryEngine,
                masterOrchestrator = masterOrchestrator
            ) as T
        }
    }
}
