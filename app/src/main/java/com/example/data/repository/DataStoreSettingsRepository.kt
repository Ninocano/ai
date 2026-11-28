package com.example.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.CapkidiSettings
import com.example.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.capkidiDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "capkidi_settings_prefs"
)

/**
 * DataStore-backed implementation of [SettingsRepository].
 *
 * Security Note: Never stores API keys in DataStore.
 */
class DataStoreSettingsRepository(
    private val context: Context
) : SettingsRepository {

    private object Keys {
        val THEME = stringPreferencesKey("theme")
        val FLOATING_ASSISTANT_ENABLED = booleanPreferencesKey("floating_assistant_enabled")
        val FLOATING_ORB_X = intPreferencesKey("floating_orb_x")
        val FLOATING_ORB_Y = intPreferencesKey("floating_orb_y")
        val WAKE_WORD_ENABLED = booleanPreferencesKey("wake_word_enabled")
        val WAKE_PHRASE = stringPreferencesKey("wake_phrase")
        val WAKE_WORD_SENSITIVITY = floatPreferencesKey("wake_word_sensitivity")
        val SELECTED_LANGUAGE = stringPreferencesKey("selected_language")
        val MEMORY_ENABLED = booleanPreferencesKey("memory_enabled")

        // AI Models
        val MODEL_TEXT = stringPreferencesKey("model_text")
        val MODEL_REASONING = stringPreferencesKey("model_reasoning")
        val MODEL_TOOL = stringPreferencesKey("model_tool")
        val MODEL_VISION = stringPreferencesKey("model_vision")
        val MODEL_NOTIFICATION = stringPreferencesKey("model_notification")
        val MODEL_RESEARCH = stringPreferencesKey("model_research")
        val MODEL_SUMMARY = stringPreferencesKey("model_summary")
        val MODEL_MEMORY = stringPreferencesKey("model_memory")
        val MODEL_STT = stringPreferencesKey("model_stt")
        val MODEL_TTS = stringPreferencesKey("model_tts")

        // Voice (STEP 4)
        val SELECTED_VOICE = stringPreferencesKey("selected_voice")
        val VOICE_SPEED = floatPreferencesKey("voice_speed")
        val VOICE_PITCH = floatPreferencesKey("voice_pitch")
        val AUTO_STOP_LISTENING = booleanPreferencesKey("auto_stop_listening")
        val MAX_RECORDING_DURATION_SECONDS = intPreferencesKey("max_recording_duration_seconds")

        // Privacy toggles (STEP 4 & STEP 7)
        val DISABLE_VOICE = booleanPreferencesKey("disable_voice")
        val DISABLE_WAKE_WORD = booleanPreferencesKey("disable_wake_word")
        val DISABLE_CAMERA = booleanPreferencesKey("disable_camera")

        // STEP 5: Notifications, Media & Vision
        val NOTIFICATION_ANALYSIS_ENABLED = booleanPreferencesKey("notification_analysis_enabled")
        val ALLOWED_NOTIFICATION_APPS = stringSetPreferencesKey("allowed_notification_apps")
        val MEDIA_CONTROL_ENABLED = booleanPreferencesKey("media_control_enabled")
        val VISION_ANALYSIS_ENABLED = booleanPreferencesKey("vision_analysis_enabled")

        // STEP 6: Real-Time Intelligence & Memory Context
        val WEB_ACCESS_ENABLED = booleanPreferencesKey("web_access_enabled")
        val NEWS_SEARCH_ENABLED = booleanPreferencesKey("news_search_enabled")
        val WEATHER_ENABLED = booleanPreferencesKey("weather_enabled")
        val RESEARCH_ENABLED = booleanPreferencesKey("research_enabled")
        val ALLOW_MEMORY_CONTEXT = booleanPreferencesKey("allow_memory_context")

        // STEP 7: General & Onboarding
        val PERSONALITY = stringPreferencesKey("personality")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")

        // Providers
        val PROVIDER_OPENROUTER = booleanPreferencesKey("provider_openrouter")
        val PROVIDER_GEMINI = booleanPreferencesKey("provider_gemini")
        val PROVIDER_CUSTOM = booleanPreferencesKey("provider_custom")

        // Permissions placeholders
        val PERM_MIC = booleanPreferencesKey("perm_mic_placeholder")
        val PERM_NOTIFICATION = booleanPreferencesKey("perm_notification_placeholder")
        val PERM_CAMERA = booleanPreferencesKey("perm_camera_placeholder")

        // Memory & Privacy feedback
        val STORED_MEMORY_COUNT = intPreferencesKey("stored_memory_count")
        val LAST_CLEARED_STATUS = stringPreferencesKey("last_cleared_status")
    }

    override val settingsFlow: Flow<CapkidiSettings> = context.capkidiDataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            val defaults = CapkidiSettings()
            CapkidiSettings(
                theme = prefs[Keys.THEME] ?: defaults.theme,
                floatingAssistantEnabled = prefs[Keys.FLOATING_ASSISTANT_ENABLED]
                    ?: defaults.floatingAssistantEnabled,
                floatingOrbX = prefs[Keys.FLOATING_ORB_X] ?: defaults.floatingOrbX,
                floatingOrbY = prefs[Keys.FLOATING_ORB_Y] ?: defaults.floatingOrbY,
                wakeWordEnabled = prefs[Keys.WAKE_WORD_ENABLED] ?: defaults.wakeWordEnabled,
                wakePhrase = prefs[Keys.WAKE_PHRASE] ?: defaults.wakePhrase,
                wakeWordSensitivity = prefs[Keys.WAKE_WORD_SENSITIVITY]
                    ?: defaults.wakeWordSensitivity,
                selectedLanguage = prefs[Keys.SELECTED_LANGUAGE] ?: defaults.selectedLanguage,
                memoryEnabled = prefs[Keys.MEMORY_ENABLED] ?: defaults.memoryEnabled,
                textModel = prefs[Keys.MODEL_TEXT] ?: defaults.textModel,
                reasoningModel = prefs[Keys.MODEL_REASONING] ?: defaults.reasoningModel,
                toolModel = prefs[Keys.MODEL_TOOL] ?: defaults.toolModel,
                visionModel = prefs[Keys.MODEL_VISION] ?: defaults.visionModel,
                notificationModel = prefs[Keys.MODEL_NOTIFICATION] ?: defaults.notificationModel,
                researchModel = prefs[Keys.MODEL_RESEARCH] ?: defaults.researchModel,
                summaryModel = prefs[Keys.MODEL_SUMMARY] ?: defaults.summaryModel,
                memoryModel = prefs[Keys.MODEL_MEMORY] ?: defaults.memoryModel,
                speechToTextModel = prefs[Keys.MODEL_STT] ?: defaults.speechToTextModel,
                textToSpeechModel = prefs[Keys.MODEL_TTS] ?: defaults.textToSpeechModel,
                selectedVoice = prefs[Keys.SELECTED_VOICE] ?: defaults.selectedVoice,
                voiceSpeed = prefs[Keys.VOICE_SPEED] ?: defaults.voiceSpeed,
                voicePitch = prefs[Keys.VOICE_PITCH] ?: defaults.voicePitch,
                autoStopListening = prefs[Keys.AUTO_STOP_LISTENING] ?: defaults.autoStopListening,
                maxRecordingDurationSeconds = prefs[Keys.MAX_RECORDING_DURATION_SECONDS]
                    ?: defaults.maxRecordingDurationSeconds,
                disableVoice = prefs[Keys.DISABLE_VOICE] ?: defaults.disableVoice,
                disableWakeWord = prefs[Keys.DISABLE_WAKE_WORD] ?: defaults.disableWakeWord,
                disableCamera = prefs[Keys.DISABLE_CAMERA] ?: defaults.disableCamera,
                notificationAnalysisEnabled = prefs[Keys.NOTIFICATION_ANALYSIS_ENABLED]
                    ?: defaults.notificationAnalysisEnabled,
                allowedNotificationApps = prefs[Keys.ALLOWED_NOTIFICATION_APPS]
                    ?: defaults.allowedNotificationApps,
                mediaControlEnabled = prefs[Keys.MEDIA_CONTROL_ENABLED]
                    ?: defaults.mediaControlEnabled,
                visionAnalysisEnabled = prefs[Keys.VISION_ANALYSIS_ENABLED]
                    ?: defaults.visionAnalysisEnabled,
                webAccessEnabled = prefs[Keys.WEB_ACCESS_ENABLED] ?: defaults.webAccessEnabled,
                newsSearchEnabled = prefs[Keys.NEWS_SEARCH_ENABLED] ?: defaults.newsSearchEnabled,
                weatherEnabled = prefs[Keys.WEATHER_ENABLED] ?: defaults.weatherEnabled,
                researchEnabled = prefs[Keys.RESEARCH_ENABLED] ?: defaults.researchEnabled,
                allowMemoryContext = prefs[Keys.ALLOW_MEMORY_CONTEXT]
                    ?: defaults.allowMemoryContext,
                personality = prefs[Keys.PERSONALITY] ?: defaults.personality,
                onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED]
                    ?: defaults.onboardingCompleted,
                openRouterEnabled = prefs[Keys.PROVIDER_OPENROUTER] ?: defaults.openRouterEnabled,
                geminiEnabled = prefs[Keys.PROVIDER_GEMINI] ?: defaults.geminiEnabled,
                customApiEnabled = prefs[Keys.PROVIDER_CUSTOM] ?: defaults.customApiEnabled,
                microphonePermissionToggle = prefs[Keys.PERM_MIC]
                    ?: defaults.microphonePermissionToggle,
                notificationPermissionToggle = prefs[Keys.PERM_NOTIFICATION]
                    ?: defaults.notificationPermissionToggle,
                cameraPermissionToggle = prefs[Keys.PERM_CAMERA] ?: defaults.cameraPermissionToggle,
                storedMemoryCount = prefs[Keys.STORED_MEMORY_COUNT] ?: defaults.storedMemoryCount,
                lastClearedStatus = prefs[Keys.LAST_CLEARED_STATUS] ?: defaults.lastClearedStatus
            )
        }

    override suspend fun setTheme(theme: String) {
        context.capkidiDataStore.edit { it[Keys.THEME] = theme }
    }

    override suspend fun setFloatingAssistantEnabled(enabled: Boolean) {
        context.capkidiDataStore.edit { it[Keys.FLOATING_ASSISTANT_ENABLED] = enabled }
    }

    override suspend fun setFloatingOrbPosition(x: Int, y: Int) {
        context.capkidiDataStore.edit {
            it[Keys.FLOATING_ORB_X] = x
            it[Keys.FLOATING_ORB_Y] = y
        }
    }

    override suspend fun setWakeWordEnabled(enabled: Boolean) {
        context.capkidiDataStore.edit { it[Keys.WAKE_WORD_ENABLED] = enabled }
    }

    override suspend fun setWakePhrase(phrase: String) {
        val clean = phrase.trim().ifEmpty { "Hey Cap" }
        context.capkidiDataStore.edit { it[Keys.WAKE_PHRASE] = clean }
    }

    override suspend fun setWakeWordSensitivity(sensitivity: Float) {
        context.capkidiDataStore.edit {
            it[Keys.WAKE_WORD_SENSITIVITY] = sensitivity.coerceIn(0.1f, 1.0f)
        }
    }

    override suspend fun setSelectedLanguage(language: String) {
        context.capkidiDataStore.edit { it[Keys.SELECTED_LANGUAGE] = language }
    }

    override suspend fun setMemoryEnabled(enabled: Boolean) {
        context.capkidiDataStore.edit { it[Keys.MEMORY_ENABLED] = enabled }
    }

    override suspend fun setVoiceSelection(voice: String) {
        context.capkidiDataStore.edit { it[Keys.SELECTED_VOICE] = voice }
    }

    override suspend fun setVoiceSpeed(speed: Float) {
        context.capkidiDataStore.edit { it[Keys.VOICE_SPEED] = speed }
    }

    override suspend fun setVoicePitch(pitch: Float) {
        context.capkidiDataStore.edit { it[Keys.VOICE_PITCH] = pitch }
    }

    override suspend fun setAutoStopListening(enabled: Boolean) {
        context.capkidiDataStore.edit { it[Keys.AUTO_STOP_LISTENING] = enabled }
    }

    override suspend fun setMaxRecordingDurationSeconds(seconds: Int) {
        context.capkidiDataStore.edit {
            it[Keys.MAX_RECORDING_DURATION_SECONDS] = seconds.coerceIn(3, 60)
        }
    }

    override suspend fun setDisableVoice(disabled: Boolean) {
        context.capkidiDataStore.edit { it[Keys.DISABLE_VOICE] = disabled }
    }

    override suspend fun setDisableWakeWord(disabled: Boolean) {
        context.capkidiDataStore.edit { it[Keys.DISABLE_WAKE_WORD] = disabled }
    }

    override suspend fun setDisableCamera(disabled: Boolean) {
        context.capkidiDataStore.edit { it[Keys.DISABLE_CAMERA] = disabled }
    }

    override suspend fun setNotificationAnalysisEnabled(enabled: Boolean) {
        context.capkidiDataStore.edit { it[Keys.NOTIFICATION_ANALYSIS_ENABLED] = enabled }
    }

    override suspend fun setNotificationAppAllowed(appKey: String, allowed: Boolean) {
        val normalizedKey = appKey.trim().lowercase()
        context.capkidiDataStore.edit { prefs ->
            val current = prefs[Keys.ALLOWED_NOTIFICATION_APPS] ?: emptySet()
            prefs[Keys.ALLOWED_NOTIFICATION_APPS] = if (allowed) {
                current + normalizedKey
            } else {
                current - normalizedKey
            }
        }
    }

    override suspend fun setMediaControlEnabled(enabled: Boolean) {
        context.capkidiDataStore.edit { it[Keys.MEDIA_CONTROL_ENABLED] = enabled }
    }

    override suspend fun setVisionAnalysisEnabled(enabled: Boolean) {
        context.capkidiDataStore.edit { it[Keys.VISION_ANALYSIS_ENABLED] = enabled }
    }

    override suspend fun setWebAccessEnabled(enabled: Boolean) {
        context.capkidiDataStore.edit { it[Keys.WEB_ACCESS_ENABLED] = enabled }
    }

    override suspend fun setNewsSearchEnabled(enabled: Boolean) {
        context.capkidiDataStore.edit { it[Keys.NEWS_SEARCH_ENABLED] = enabled }
    }

    override suspend fun setWeatherEnabled(enabled: Boolean) {
        context.capkidiDataStore.edit { it[Keys.WEATHER_ENABLED] = enabled }
    }

    override suspend fun setResearchEnabled(enabled: Boolean) {
        context.capkidiDataStore.edit { it[Keys.RESEARCH_ENABLED] = enabled }
    }

    override suspend fun setAllowMemoryContext(allowed: Boolean) {
        context.capkidiDataStore.edit { it[Keys.ALLOW_MEMORY_CONTEXT] = allowed }
    }

    override suspend fun setPersonality(personality: String) {
        context.capkidiDataStore.edit { it[Keys.PERSONALITY] = personality }
    }

    override suspend fun setOnboardingCompleted(completed: Boolean) {
        context.capkidiDataStore.edit { it[Keys.ONBOARDING_COMPLETED] = completed }
    }

    override suspend fun setModelSelection(categoryKey: String, modelName: String) {
        context.capkidiDataStore.edit { prefs ->
            when (categoryKey) {
                "Text" -> prefs[Keys.MODEL_TEXT] = modelName
                "Reasoning" -> prefs[Keys.MODEL_REASONING] = modelName
                "Tool" -> prefs[Keys.MODEL_TOOL] = modelName
                "Vision" -> prefs[Keys.MODEL_VISION] = modelName
                "Notification" -> prefs[Keys.MODEL_NOTIFICATION] = modelName
                "Research" -> prefs[Keys.MODEL_RESEARCH] = modelName
                "Summary" -> prefs[Keys.MODEL_SUMMARY] = modelName
                "Memory" -> prefs[Keys.MODEL_MEMORY] = modelName
                "Speech To Text" -> prefs[Keys.MODEL_STT] = modelName
                "Text To Speech" -> prefs[Keys.MODEL_TTS] = modelName
            }
        }
    }

    override suspend fun setProviderEnabled(providerKey: String, enabled: Boolean) {
        context.capkidiDataStore.edit { prefs ->
            when (providerKey) {
                "OpenRouter" -> prefs[Keys.PROVIDER_OPENROUTER] = enabled
                "Gemini" -> prefs[Keys.PROVIDER_GEMINI] = enabled
                "Custom API" -> prefs[Keys.PROVIDER_CUSTOM] = enabled
            }
        }
    }

    override suspend fun setPermissionPlaceholder(permissionKey: String, enabled: Boolean) {
        context.capkidiDataStore.edit { prefs ->
            when (permissionKey) {
                "Microphone" -> prefs[Keys.PERM_MIC] = enabled
                "Notification" -> prefs[Keys.PERM_NOTIFICATION] = enabled
                "Camera" -> prefs[Keys.PERM_CAMERA] = enabled
            }
        }
    }

    override suspend fun clearAiHistory() {
        context.capkidiDataStore.edit { prefs ->
            prefs[Keys.LAST_CLEARED_STATUS] = "AI Conversation History cleared"
        }
    }

    override suspend fun clearNotificationHistory() {
        context.capkidiDataStore.edit { prefs ->
            prefs[Keys.LAST_CLEARED_STATUS] = "Notification Context History cleared"
        }
    }

    override suspend fun clearMemoryStore() {
        context.capkidiDataStore.edit { prefs ->
            prefs[Keys.STORED_MEMORY_COUNT] = 0
            prefs[Keys.LAST_CLEARED_STATUS] = "All Personal Memory snapshots cleared"
        }
    }

    override suspend fun resetAllSettings() {
        context.capkidiDataStore.edit { prefs ->
            prefs.clear()
            prefs[Keys.LAST_CLEARED_STATUS] = "Capkidi settings reset to defaults"
        }
    }
}
