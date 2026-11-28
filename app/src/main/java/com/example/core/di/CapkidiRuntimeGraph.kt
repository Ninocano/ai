package com.example.core.di

import android.content.Context
import com.example.core.ai.ProviderType
import com.example.core.common.AndroidKeystoreSecretStore
import com.example.core.memory.ContextBuilder
import com.example.core.memory.ConversationSummarizer
import com.example.core.memory.MemoryEngine
import com.example.core.memory.MemoryExtractor
import com.example.core.memory.MemoryRetriever
import com.example.core.memory.MemorySearch
import com.example.core.notification.NotificationIntelligenceManager
import com.example.core.orchestrator.MasterOrchestrator
import com.example.core.realtime.AndroidNetworkConnectivityChecker
import com.example.core.realtime.ResearchEngine
import com.example.core.tools.PermissionManager
import com.example.core.tools.ToolExecutor
import com.example.core.tools.ToolRegistry
import com.example.core.vision.VisionController
import com.example.core.voice.VoiceController
import com.example.core.voice.VoiceModelRouter
import com.example.core.voice.VoiceRuntimeSettings
import com.example.data.local.CapkidiDatabase
import com.example.data.realtime.ConfigurableWebSearchProvider
import com.example.data.realtime.OpenMeteoWeatherProvider
import com.example.data.repository.AIRepository
import com.example.data.repository.DataStoreSettingsRepository
import com.example.data.security.SecureApiKeyStorage
import com.example.data.tools.AndroidMediaControllerHelper
import com.example.data.tools.DefaultToolRegistryFactory
import com.example.data.voice.AudioPlayer
import com.example.data.voice.AudioRecorder
import com.example.data.voice.CustomApiVoiceProvider
import com.example.data.voice.GeminiVoiceProvider
import com.example.data.voice.LockScreenVoiceHelper
import com.example.data.voice.OnDeviceWakeWordEngine
import com.example.data.voice.OpenRouterVoiceProvider
import com.example.domain.repository.SettingsRepository
import com.example.service.floating.CapkidiFloatingService
import com.example.service.floating.FloatingAssistantController
import com.example.service.notification.CapkidiNotificationListenerService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Application-scoped dependency container for CAPKIDI.
 *
 * Ensures that [VoiceController], [MasterOrchestrator], [FloatingAssistantController],
 * and [CapkidiFloatingService] remain alive and operational even when `MainActivity`
 * is minimized, closed, or in the background while the user is using other apps
 * (YouTube, Chrome, WhatsApp, Instagram, Home Screen).
 */
class CapkidiRuntimeGraph private constructor(
    context: Context
) {
    val appContext: Context = context.applicationContext
    val appScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val settingsRepository: SettingsRepository = DataStoreSettingsRepository(appContext)
    val secureSecretStore: AndroidKeystoreSecretStore = AndroidKeystoreSecretStore()
    val secureApiKeyStorage: SecureApiKeyStorage = SecureApiKeyStorage(appContext)
    val aiRepository: AIRepository = AIRepository(
        context = appContext,
        secureApiKeyStorage = secureApiKeyStorage
    )
    val permissionManager: PermissionManager = PermissionManager(appContext)

    // Local Room Database & Memory System (100% Local)
    val database: CapkidiDatabase = CapkidiDatabase.getInstance(appContext)
    val memoryEngine: MemoryEngine = MemoryEngine(memoryDao = database.memoryDao())
    val memorySearch: MemorySearch = MemorySearch(memoryEngine = memoryEngine)
    val memoryRetriever: MemoryRetriever = MemoryRetriever(memoryEngine = memoryEngine)
    val memoryExtractor: MemoryExtractor = MemoryExtractor(memoryEngine = memoryEngine)
    val conversationSummarizer: ConversationSummarizer = ConversationSummarizer(
        memoryEngine = memoryEngine,
        aiEngine = aiRepository.aiEngine
    )
    val contextBuilder: ContextBuilder = ContextBuilder(
        memoryEngine = memoryEngine,
        memoryRetriever = memoryRetriever,
        conversationSummarizer = conversationSummarizer
    )

    // Real-Time Intelligence
    val connectivityChecker: AndroidNetworkConnectivityChecker =
        AndroidNetworkConnectivityChecker(appContext)
    val webSearchProvider: ConfigurableWebSearchProvider = ConfigurableWebSearchProvider(
        networkChecker = connectivityChecker,
        secureApiKeyStorage = secureApiKeyStorage
    )
    val weatherProvider: OpenMeteoWeatherProvider = OpenMeteoWeatherProvider(
        networkChecker = connectivityChecker
    )
    val researchEngine: ResearchEngine = ResearchEngine(
        webSearchProvider = webSearchProvider,
        networkChecker = connectivityChecker,
        aiEngine = aiRepository.aiEngine
    )

    // Notification Intelligence & Vision Controller
    val notificationManager: NotificationIntelligenceManager = NotificationIntelligenceManager(
        aiEngine = aiRepository.aiEngine
    )
    val visionController: VisionController = VisionController(
        aiEngine = aiRepository.aiEngine,
        configSource = aiRepository,
        permissionChecker = permissionManager
    )

    // Android Tool System & MasterOrchestrator
    val toolRegistry: ToolRegistry = DefaultToolRegistryFactory.create(
        context = appContext,
        notificationManager = notificationManager,
        visionController = visionController,
        permissionChecker = permissionManager,
        webSearchProvider = webSearchProvider,
        weatherProvider = weatherProvider,
        researchEngine = researchEngine,
        memoryEngine = memoryEngine,
        memoryExtractor = memoryExtractor,
        memorySearch = memorySearch,
        memoryRetriever = memoryRetriever
    )
    val toolExecutor: ToolExecutor = ToolExecutor(
        toolRegistry = toolRegistry,
        permissionChecker = permissionManager
    )
    val masterOrchestrator: MasterOrchestrator = MasterOrchestrator(
        toolRegistry = toolRegistry,
        toolExecutor = toolExecutor,
        aiEngine = aiRepository.aiEngine,
        memoryRetriever = memoryRetriever,
        memoryExtractor = memoryExtractor,
        contextBuilder = contextBuilder,
        conversationSummarizer = conversationSummarizer
    )

    // Voice System (STT -> MasterOrchestrator -> AI/Tool -> TTS -> AudioPlayer)
    private val openRouterVoice = OpenRouterVoiceProvider()
    private val geminiVoice = GeminiVoiceProvider()
    private val customApiVoice = CustomApiVoiceProvider()

    val voiceModelRouter: VoiceModelRouter = VoiceModelRouter(
        configSource = aiRepository,
        sttProviders = mapOf(
            ProviderType.OPENROUTER to openRouterVoice,
            ProviderType.GEMINI to geminiVoice,
            ProviderType.CUSTOM_API to customApiVoice
        ),
        ttsProviders = mapOf(
            ProviderType.OPENROUTER to openRouterVoice,
            ProviderType.GEMINI to geminiVoice,
            ProviderType.CUSTOM_API to customApiVoice
        )
    )

    val wakeWordEngine: OnDeviceWakeWordEngine =
        OnDeviceWakeWordEngine(permissionManager = permissionManager)
    val audioRecorder: AudioRecorder =
        AudioRecorder(context = appContext, permissionManager = permissionManager)
    val audioPlayer: AudioPlayer = AudioPlayer(context = appContext)
    val lockScreenHelper: LockScreenVoiceHelper = LockScreenVoiceHelper(context = appContext)

    val voiceController: VoiceController = VoiceController(
        scope = appScope,
        wakeWordEngine = wakeWordEngine,
        voiceModelRouter = voiceModelRouter,
        masterOrchestrator = masterOrchestrator,
        audioRecorder = audioRecorder,
        audioPlayer = audioPlayer,
        lockScreenVoiceHelper = lockScreenHelper
    )

    val floatingAssistantController: FloatingAssistantController = FloatingAssistantController(
        appContext = appContext,
        settingsRepository = settingsRepository,
        appScope = appScope
    )

    init {
        CapkidiNotificationListenerService.intelligenceManager = notificationManager

        appScope.launch {
            memoryEngine.expireOldMemories()
        }

        // Keep Floating Orb state synchronized with VoiceController state even when MainActivity is closed
        appScope.launch {
            voiceController.voiceState.collect { vState ->
                val orbState = vState.toOrbState()
                CapkidiFloatingService.updateFloatingOrbState(orbState)
            }
        }

        // Keep all subsystems and VoiceController synchronized with DataStore settings
        appScope.launch {
            settingsRepository.settingsFlow.collectLatest { settings ->
                notificationManager.updatePrivacyConfiguration(
                    allowedKeys = settings.allowedNotificationApps,
                    analysisEnabled = settings.notificationAnalysisEnabled
                )
                AndroidMediaControllerHelper.mediaControlEnabled = settings.mediaControlEnabled
                visionController.setVisionAnalysisEnabled(
                    settings.visionAnalysisEnabled && !settings.disableCamera
                )
                memoryEngine.setMemoryEnabled(settings.memoryEnabled)
                memoryEngine.setAllowMemoryContext(settings.allowMemoryContext)
                webSearchProvider.webAccessEnabled = settings.webAccessEnabled
                webSearchProvider.newsSearchEnabled = settings.newsSearchEnabled
                weatherProvider.webAccessEnabled = settings.webAccessEnabled
                weatherProvider.weatherEnabled = settings.weatherEnabled
                researchEngine.webAccessEnabled = settings.webAccessEnabled
                researchEngine.researchEnabled = settings.researchEnabled
                masterOrchestrator.webAccessEnabled = settings.webAccessEnabled
                masterOrchestrator.newsSearchEnabled = settings.newsSearchEnabled
                masterOrchestrator.weatherEnabled = settings.weatherEnabled
                masterOrchestrator.researchEnabled = settings.researchEnabled

                val langCode =
                    if (settings.selectedLanguage.lowercase().contains("english")) "en" else "id"
                voiceController.applySettings(
                    VoiceRuntimeSettings(
                        wakeWordEnabled = settings.wakeWordEnabled,
                        wakePhrase = settings.wakePhrase,
                        languageCode = langCode,
                        voiceName = settings.selectedVoice,
                        speed = settings.voiceSpeed,
                        pitch = settings.voicePitch,
                        autoStopListening = settings.autoStopListening,
                        maxRecordingDurationSeconds = settings.maxRecordingDurationSeconds,
                        disableVoice = settings.disableVoice,
                        disableWakeWord = settings.disableWakeWord
                    )
                )
            }
        }
    }

    companion object {
        @Volatile
        private var INSTANCE: CapkidiRuntimeGraph? = null

        fun getInstance(context: Context): CapkidiRuntimeGraph {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: CapkidiRuntimeGraph(context.applicationContext).also {
                    INSTANCE = it
                }
            }
        }
    }
}
