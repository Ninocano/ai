package com.example.domain.repository

import com.example.domain.model.CapkidiSettings
import kotlinx.coroutines.flow.Flow

/**
 * Repository abstraction for reading and updating user settings.
 */
interface SettingsRepository {
    val settingsFlow: Flow<CapkidiSettings>

    suspend fun setTheme(theme: String)
    suspend fun setFloatingAssistantEnabled(enabled: Boolean)
    suspend fun setFloatingOrbPosition(x: Int, y: Int)
    suspend fun setWakeWordEnabled(enabled: Boolean)
    suspend fun setWakePhrase(phrase: String)
    suspend fun setWakeWordSensitivity(sensitivity: Float)
    suspend fun setSelectedLanguage(language: String)
    suspend fun setMemoryEnabled(enabled: Boolean)

    suspend fun setVoiceSelection(voice: String)
    suspend fun setVoiceSpeed(speed: Float)
    suspend fun setVoicePitch(pitch: Float)
    suspend fun setAutoStopListening(enabled: Boolean)
    suspend fun setMaxRecordingDurationSeconds(seconds: Int)

    suspend fun setDisableVoice(disabled: Boolean)
    suspend fun setDisableWakeWord(disabled: Boolean)
    suspend fun setDisableCamera(disabled: Boolean)

    // STEP 5: Notifications, Media & Vision settings
    suspend fun setNotificationAnalysisEnabled(enabled: Boolean)
    suspend fun setNotificationAppAllowed(appKey: String, allowed: Boolean)
    suspend fun setMediaControlEnabled(enabled: Boolean)
    suspend fun setVisionAnalysisEnabled(enabled: Boolean)

    // STEP 6: Real-Time Intelligence & Memory Context settings
    suspend fun setWebAccessEnabled(enabled: Boolean)
    suspend fun setNewsSearchEnabled(enabled: Boolean)
    suspend fun setWeatherEnabled(enabled: Boolean)
    suspend fun setResearchEnabled(enabled: Boolean)
    suspend fun setAllowMemoryContext(allowed: Boolean)

    // STEP 7: General & Onboarding settings
    suspend fun setPersonality(personality: String)
    suspend fun setOnboardingCompleted(completed: Boolean)

    suspend fun setModelSelection(categoryKey: String, modelName: String)
    suspend fun setProviderEnabled(providerKey: String, enabled: Boolean)
    suspend fun setPermissionPlaceholder(permissionKey: String, enabled: Boolean)

    suspend fun clearAiHistory()
    suspend fun clearNotificationHistory()
    suspend fun clearMemoryStore()
    suspend fun resetAllSettings()
}
