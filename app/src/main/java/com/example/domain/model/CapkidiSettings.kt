package com.example.domain.model

/**
 * Domain model holding CAPKIDI settings persisted in DataStore.
 *
 * Note: No API keys are stored here. API keys live exclusively in Android Keystore
 * ([com.example.data.security.SecureApiKeyStorage]).
 */
data class CapkidiSettings(
    // Core DataStore settings
    val theme: String = "Dark Companion",
    val floatingAssistantEnabled: Boolean = false,
    val floatingOrbX: Int = -1,
    val floatingOrbY: Int = -1,
    val wakeWordEnabled: Boolean = false,
    val selectedLanguage: String = "Indonesia (ID)",
    val memoryEnabled: Boolean = true,

    // AI Models section placeholders
    val textModel: String = "Claude 3.7 Sonnet (Default)",
    val reasoningModel: String = "DeepSeek R1 / o3-mini",
    val toolModel: String = "Gemini 2.5 Flash",
    val visionModel: String = "Gemini 2.5 Pro Vision",
    val notificationModel: String = "Gemini 2.5 Flash-Lite",
    val researchModel: String = "Perplexity Sonar Pro",
    val summaryModel: String = "Gemini 2.5 Flash",
    val memoryModel: String = "Text-Embedding-3-Small",
    val speechToTextModel: String = "Whisper Large v3 Turbo",
    val textToSpeechModel: String = "Capkidi Neural Voice v1",

    // Voice section settings (STEP 4 & STEP 7)
    val wakePhrase: String = "Hey Cap",
    val wakeWordSensitivity: Float = 0.5f,
    val selectedVoice: String = "Nova (Warm Companion)",
    val voiceSpeed: Float = 1.0f,
    val voicePitch: Float = 1.0f,
    val autoStopListening: Boolean = true,
    val maxRecordingDurationSeconds: Int = 10,

    // Privacy controls for Voice, Wake Word & Camera (STEP 4 & STEP 7)
    val disableVoice: Boolean = false,
    val disableWakeWord: Boolean = false,
    val disableCamera: Boolean = false,

    // STEP 5: Notification Intelligence, Media Control & Vision settings
    val notificationAnalysisEnabled: Boolean = false,
    // Default: all apps OFF until user explicitly enables them
    val allowedNotificationApps: Set<String> = emptySet(),
    val mediaControlEnabled: Boolean = true,
    val visionAnalysisEnabled: Boolean = true,

    // STEP 6: Real-Time Intelligence & Local Memory settings
    val webAccessEnabled: Boolean = true,
    val newsSearchEnabled: Boolean = true,
    val weatherEnabled: Boolean = true,
    val researchEnabled: Boolean = true,
    val allowMemoryContext: Boolean = true,

    // STEP 7: General & Onboarding settings
    val personality: String = "Modern Companion (Default)",
    val onboardingCompleted: Boolean = false,

    // Providers section status
    val openRouterEnabled: Boolean = true,
    val geminiEnabled: Boolean = true,
    val customApiEnabled: Boolean = false,

    // Permissions section local toggle
    val microphonePermissionToggle: Boolean = false,
    val notificationPermissionToggle: Boolean = false,
    val cameraPermissionToggle: Boolean = false,

    // Memory & Privacy counters
    val storedMemoryCount: Int = 0,
    val lastClearedStatus: String = ""
)
