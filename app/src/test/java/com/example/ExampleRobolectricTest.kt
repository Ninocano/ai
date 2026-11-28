package com.example

import com.example.core.ai.AICategory
import com.example.core.ai.AIEngine
import com.example.core.ai.AIEngineConfigSource
import com.example.core.ai.AIError
import com.example.core.ai.AIMessage
import com.example.core.ai.AIProvider
import com.example.core.ai.AIRequest
import com.example.core.ai.AIResponse
import com.example.core.ai.AIResult
import com.example.core.ai.AIStreamChunk
import com.example.core.ai.AuthType
import com.example.core.ai.CapabilityInspector
import com.example.core.ai.CategoryModelGroup
import com.example.core.ai.ModelCapability
import com.example.core.ai.ModelSlotConfig
import com.example.core.ai.ProviderConfig
import com.example.core.ai.ProviderType
import com.example.core.ai.SafeAILogger
import com.example.core.ai.SlotPriority
import com.example.core.orchestrator.DirectCommandRouter
import com.example.core.orchestrator.MasterOrchestrator
import com.example.core.tools.CapkidiPermission
import com.example.core.tools.CapkidiTool
import com.example.core.tools.PermissionChecker
import com.example.core.tools.ToolCall
import com.example.core.tools.ToolErrorType
import com.example.core.tools.ToolExecutor
import com.example.core.tools.ToolParameterSpec
import com.example.core.tools.ToolRegistry
import com.example.core.tools.ToolResult
import com.example.core.voice.STTProviderRequest
import com.example.core.voice.SafeVoiceLogger
import com.example.core.voice.SpeechSynthesisResult
import com.example.core.voice.SpeechToTextProvider
import com.example.core.voice.TTSProviderRequest
import com.example.core.voice.TextToSpeechProvider
import com.example.core.voice.TranscriptionResult
import com.example.core.voice.VoiceController
import com.example.core.voice.VoiceErrorType
import com.example.core.voice.VoiceModelRouter
import com.example.core.voice.VoiceRuntimeSettings
import com.example.core.voice.VoiceState
import com.example.core.voice.WakeWordEngine
import com.example.core.voice.WakeWordEvent
import com.example.core.voice.WakeWordLifecycleState
import com.example.data.security.SecureApiKeyStorage
import com.example.data.tools.CreateAlarmTool
import com.example.data.tools.GetTimeTool
import com.example.data.tools.ReadNotificationsFoundationTool
import com.example.data.voice.AudioRecorder
import com.example.data.voice.OnDeviceWakeWordEngine
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleRobolectricTest {

    @Test
    fun `SecureApiKeyStorage masks API key properly`() {
        val maskedOpenRouter = SecureApiKeyStorage.maskKey("sk-or-v1-998877665544332211secret")
        assertEquals("sk-or-**************", maskedOpenRouter)
        assertFalse(maskedOpenRouter.contains("998877665544332211"))

        val maskedGemini = SecureApiKeyStorage.maskKey("AIzaSyD1234567890abcdef")
        assertEquals("AIza**************", maskedGemini)
    }

    @Test
    fun `CapabilityInspector warns when text-only model is configured for Vision`() {
        val visionTextOnlySlot = ModelSlotConfig(
            category = AICategory.VISION,
            priority = SlotPriority.PRIMARY,
            provider = ProviderType.OPENROUTER,
            modelId = "deepseek/deepseek-r1",
            baseUrl = ProviderType.OPENROUTER.defaultBaseUrl,
            apiKeyRef = "slot_key_vision_primary",
            enabled = true,
            capabilities = setOf(ModelCapability.TEXT_INPUT, ModelCapability.TEXT_OUTPUT)
        )

        val warning = CapabilityInspector.getCapabilityWarning(visionTextOnlySlot)
        assertEquals("Model ini tidak terdeteksi mendukung image input.", warning)
    }

    @Test
    fun `AIEngine routes Primary OpenRouter request and logs safely without API key`() = runTest {
        SafeAILogger.clearLogs()
        val secretApiKey = "sk-or-v1-supersecretkeyvalue"

        val fakeOpenRouter = object : AIProvider {
            override val providerType: ProviderType = ProviderType.OPENROUTER

            override suspend fun execute(
                request: AIRequest,
                slotConfig: ModelSlotConfig,
                apiKey: String,
                authType: AuthType,
                timeoutMs: Long
            ): AIResult {
                if (apiKey != secretApiKey) {
                    val err = AIError.AuthenticationError("API key tidak valid.")
                    return AIResult.Failure(
                        err,
                        AIResponse(false, "", ProviderType.OPENROUTER, slotConfig.modelId, error = err)
                    )
                }
                return AIResult.Success(
                    AIResponse(
                        success = true,
                        text = "Hello! I am CAPKIDI, your personal AI assistant.",
                        provider = ProviderType.OPENROUTER,
                        model = slotConfig.modelId
                    )
                )
            }

            override fun stream(
                request: AIRequest,
                slotConfig: ModelSlotConfig,
                apiKey: String,
                authType: AuthType,
                timeoutMs: Long
            ): Flow<AIStreamChunk> = flow {}

            override suspend fun testConnection(
                baseUrl: String,
                apiKey: String,
                modelId: String,
                authType: AuthType,
                timeoutMs: Long
            ): AIResult = execute(
                AIRequest(AICategory.TEXT, listOf(AIMessage("user", "Ping"))),
                ModelSlotConfig(
                    AICategory.TEXT,
                    SlotPriority.PRIMARY,
                    ProviderType.OPENROUTER,
                    modelId,
                    baseUrl,
                    "ref",
                    true,
                    setOf(ModelCapability.TEXT_INPUT, ModelCapability.TEXT_OUTPUT)
                ),
                apiKey
            )
        }

        val configSource = object : AIEngineConfigSource {
            override suspend fun getCategoryGroup(category: AICategory): CategoryModelGroup {
                val caps = setOf(ModelCapability.TEXT_INPUT, ModelCapability.TEXT_OUTPUT)
                return CategoryModelGroup(
                    category = category,
                    primary = ModelSlotConfig(
                        category = category,
                        priority = SlotPriority.PRIMARY,
                        provider = ProviderType.OPENROUTER,
                        modelId = "openai/gpt-4o-mini",
                        baseUrl = ProviderType.OPENROUTER.defaultBaseUrl,
                        apiKeyRef = "ref_primary",
                        enabled = true,
                        capabilities = caps
                    ),
                    fallback = ModelSlotConfig(
                        category = category,
                        priority = SlotPriority.FALLBACK,
                        provider = ProviderType.OPENROUTER,
                        modelId = "google/gemini-2.0-flash-001",
                        baseUrl = ProviderType.OPENROUTER.defaultBaseUrl,
                        apiKeyRef = "ref_fallback",
                        enabled = true,
                        capabilities = caps
                    ),
                    backup = ModelSlotConfig(
                        category = category,
                        priority = SlotPriority.BACKUP,
                        provider = ProviderType.CUSTOM_API,
                        modelId = "gpt-4o-mini",
                        baseUrl = ProviderType.CUSTOM_API.defaultBaseUrl,
                        apiKeyRef = "ref_backup",
                        enabled = false,
                        capabilities = caps
                    )
                )
            }

            override suspend fun getProviderConfig(providerType: ProviderType): ProviderConfig {
                return ProviderConfig(providerType = providerType)
            }

            override fun resolveApiKey(
                slot: ModelSlotConfig,
                providerConfig: ProviderConfig
            ): String = secretApiKey
        }

        val engine = AIEngine(
            providers = mapOf(ProviderType.OPENROUTER to fakeOpenRouter),
            configSource = configSource
        )

        val result = engine.execute(
            AIRequest(
                category = AICategory.TEXT,
                messages = listOf(AIMessage("user", "Hello Capkidi"))
            )
        )

        assertTrue(result is AIResult.Success)
        assertEquals(ProviderType.OPENROUTER, result.response.provider)
        assertEquals("openai/gpt-4o-mini", result.response.model)
        assertEquals(SlotPriority.PRIMARY, result.response.usedSlot)
        assertEquals(1, result.response.attempts.size)

        val logs = SafeAILogger.recentLogs.value
        assertNotNull(logs.firstOrNull())
        logs.forEach { entry ->
            assertFalse(entry.toString().contains(secretApiKey))
        }
    }

    @Test
    fun `AIEngine automatically falls back from Primary to Fallback when Primary fails`() = runTest {
        val fakeOpenRouter = object : AIProvider {
            override val providerType: ProviderType = ProviderType.OPENROUTER

            override suspend fun execute(
                request: AIRequest,
                slotConfig: ModelSlotConfig,
                apiKey: String,
                authType: AuthType,
                timeoutMs: Long
            ): AIResult {
                if (slotConfig.priority == SlotPriority.PRIMARY) {
                    val err = AIError.AuthenticationError("API key tidak valid.")
                    return AIResult.Failure(
                        err,
                        AIResponse(false, "", ProviderType.OPENROUTER, slotConfig.modelId, error = err)
                    )
                }
                return AIResult.Success(
                    AIResponse(
                        success = true,
                        text = "Respons berhasil dari model Fallback!",
                        provider = ProviderType.OPENROUTER,
                        model = slotConfig.modelId
                    )
                )
            }

            override fun stream(
                request: AIRequest,
                slotConfig: ModelSlotConfig,
                apiKey: String,
                authType: AuthType,
                timeoutMs: Long
            ): Flow<AIStreamChunk> = flow {}

            override suspend fun testConnection(
                baseUrl: String,
                apiKey: String,
                modelId: String,
                authType: AuthType,
                timeoutMs: Long
            ): AIResult = AIResult.Failure(
                AIError.UnknownError(),
                AIResponse(false, "", ProviderType.OPENROUTER, modelId)
            )
        }

        val configSource = object : AIEngineConfigSource {
            override suspend fun getCategoryGroup(category: AICategory): CategoryModelGroup {
                val caps = setOf(ModelCapability.TEXT_INPUT, ModelCapability.TEXT_OUTPUT)
                return CategoryModelGroup(
                    category = category,
                    primary = ModelSlotConfig(
                        category = category,
                        priority = SlotPriority.PRIMARY,
                        provider = ProviderType.OPENROUTER,
                        modelId = "primary/failing-model",
                        baseUrl = ProviderType.OPENROUTER.defaultBaseUrl,
                        apiKeyRef = "ref_primary",
                        enabled = true,
                        capabilities = caps
                    ),
                    fallback = ModelSlotConfig(
                        category = category,
                        priority = SlotPriority.FALLBACK,
                        provider = ProviderType.OPENROUTER,
                        modelId = "fallback/working-model",
                        baseUrl = ProviderType.OPENROUTER.defaultBaseUrl,
                        apiKeyRef = "ref_fallback",
                        enabled = true,
                        capabilities = caps
                    ),
                    backup = ModelSlotConfig(
                        category = category,
                        priority = SlotPriority.BACKUP,
                        provider = ProviderType.CUSTOM_API,
                        modelId = "backup/model",
                        baseUrl = ProviderType.CUSTOM_API.defaultBaseUrl,
                        apiKeyRef = "ref_backup",
                        enabled = true,
                        capabilities = caps
                    )
                )
            }

            override suspend fun getProviderConfig(providerType: ProviderType): ProviderConfig {
                return ProviderConfig(providerType = providerType)
            }

            override fun resolveApiKey(
                slot: ModelSlotConfig,
                providerConfig: ProviderConfig
            ): String = "sk-or-v1-testkey"
        }

        val engine = AIEngine(
            providers = mapOf(ProviderType.OPENROUTER to fakeOpenRouter),
            configSource = configSource
        )

        val result = engine.execute(
            AIRequest(
                category = AICategory.TEXT,
                messages = listOf(AIMessage("user", "Hello Capkidi"))
            )
        )

        assertTrue(result is AIResult.Success)
        assertEquals("fallback/working-model", result.response.model)
        assertEquals(SlotPriority.FALLBACK, result.response.usedSlot)
        assertEquals("Respons berhasil dari model Fallback!", result.response.text)
        assertEquals(2, result.response.attempts.size)
        assertFalse(result.response.attempts[0].success)
        assertTrue(result.response.attempts[1].success)
    }

    @Test
    fun `STEP 3 Final Tests 1 to 7 route accurately through DirectCommandRouter and MasterOrchestrator`() = runTest {
        val router = DirectCommandRouter()

        // TEST 1: "Jam berapa sekarang?" -> GET_TIME
        val test1 = router.tryRouteDirectCommand("Jam berapa sekarang?")
        assertNotNull(test1)
        assertEquals("GET_TIME", test1?.toolCall?.toolName)

        // TEST 2: "Bangunin gua jam 6" -> CREATE_ALARM (hour=6, minute=0)
        val test2 = router.tryRouteDirectCommand("Bangunin gua jam 6")
        assertNotNull(test2)
        assertEquals("CREATE_ALARM", test2?.toolCall?.toolName)
        assertEquals(6, test2?.toolCall?.arguments?.get("hour"))
        assertEquals(0, test2?.toolCall?.arguments?.get("minute"))

        // TEST 3: "Timer 10 menit" -> CREATE_TIMER (duration=10, unit=minutes)
        val test3 = router.tryRouteDirectCommand("Timer 10 menit")
        assertNotNull(test3)
        assertEquals("CREATE_TIMER", test3?.toolCall?.toolName)
        assertEquals(10, test3?.toolCall?.arguments?.get("duration"))
        assertEquals("minutes", test3?.toolCall?.arguments?.get("unit"))

        // TEST 4: "Nyalakan senter" -> FLASHLIGHT_ON
        val test4 = router.tryRouteDirectCommand("Nyalakan senter")
        assertNotNull(test4)
        assertEquals("FLASHLIGHT_ON", test4?.toolCall?.toolName)

        // TEST 5: "Matikan senter" -> FLASHLIGHT_OFF
        val test5 = router.tryRouteDirectCommand("Matikan senter")
        assertNotNull(test5)
        assertEquals("FLASHLIGHT_OFF", test5?.toolCall?.toolName)

        // TEST 6: "Pause musik" -> MEDIA_PAUSE
        val test6 = router.tryRouteDirectCommand("Pause musik")
        assertNotNull(test6)
        assertEquals("MEDIA_PAUSE", test6?.toolCall?.toolName)

        // TEST 7: "Buka Chrome" -> OPEN_APP (appName="Chrome")
        val test7 = router.tryRouteDirectCommand("Buka Chrome")
        assertNotNull(test7)
        assertEquals("OPEN_APP", test7?.toolCall?.toolName)
        assertEquals("Chrome", test7?.toolCall?.arguments?.get("appName"))

        // Verify AM/PM and 24-hour normalization in CreateAlarmTool
        assertEquals(6, CreateAlarmTool.normalizeHour(6, "pagi"))
        assertEquals(18, CreateAlarmTool.normalizeHour(6, "sore"))
        assertEquals(0, CreateAlarmTool.normalizeHour(12, "am"))
    }

    @Test
    fun `STEP 3 MasterOrchestrator executes GET_TIME, blocks missing permission, and handles graceful failure`() = runTest {
        val fakeMediaPauseTool = object : CapkidiTool {
            override val name: String = "MEDIA_PAUSE"
            override val description: String = "Pause active media"
            override val parameters: List<ToolParameterSpec> = emptyList()
            override val requiredPermissions: Set<CapkidiPermission> = emptySet()

            override suspend fun execute(arguments: Map<String, Any?>): ToolResult {
                return ToolResult(
                    success = false,
                    toolName = name,
                    userMessage = "Tidak ada pemutar media yang sedang aktif untuk menjeda media (Pause).",
                    error = ToolErrorType.NOT_SUPPORTED
                )
            }
        }

        val fakeOpenAppTool = object : CapkidiTool {
            override val name: String = "OPEN_APP"
            override val description: String = "Open installed app"
            override val parameters: List<ToolParameterSpec> = emptyList()
            override val requiredPermissions: Set<CapkidiPermission> = emptySet()

            override suspend fun execute(arguments: Map<String, Any?>): ToolResult {
                val app = arguments["appName"]?.toString().orEmpty()
                return ToolResult(
                    success = false,
                    toolName = name,
                    userMessage = "Aplikasi '$app' tidak ditemukan atau belum terinstall di perangkat ini.",
                    error = ToolErrorType.NOT_FOUND
                )
            }
        }

        val fakeCameraProtectedTool = object : CapkidiTool {
            override val name: String = "LAUNCH_CAMERA"
            override val description: String = "Launch camera"
            override val parameters: List<ToolParameterSpec> = emptyList()
            override val requiredPermissions: Set<CapkidiPermission> = setOf(CapkidiPermission.CAMERA)

            override suspend fun execute(arguments: Map<String, Any?>): ToolResult {
                return ToolResult(true, name, userMessage = "Kamera dibuka.")
            }
        }

        val registry = ToolRegistry(
            listOf(
                GetTimeTool(),
                fakeMediaPauseTool,
                fakeOpenAppTool,
                fakeCameraProtectedTool,
                ReadNotificationsFoundationTool()
            )
        )

        val permissionChecker = object : PermissionChecker {
            override fun isGranted(permission: CapkidiPermission): Boolean {
                // Simulate CAMERA permission not granted
                return permission != CapkidiPermission.CAMERA &&
                    permission != CapkidiPermission.NOTIFICATION_LISTENER
            }
        }

        val executor = ToolExecutor(registry, permissionChecker)
        val orchestrator = MasterOrchestrator(registry, executor)

        // 1. Test GET_TIME execution
        val timeReport = orchestrator.processUserInput("Jam berapa sekarang?")
        assertEquals("GET_TIME", timeReport.toolCall?.toolName)
        assertTrue(timeReport.toolResult?.success == true)
        assertTrue(timeReport.finalResponse.contains("Sekarang pukul"))

        // 2. Test MEDIA_PAUSE graceful failure when no media is active (TEST 6)
        val pauseReport = orchestrator.processUserInput("Pause musik")
        assertEquals("MEDIA_PAUSE", pauseReport.toolCall?.toolName)
        assertFalse(pauseReport.toolResult?.success == true)
        assertEquals(ToolErrorType.NOT_SUPPORTED, pauseReport.toolResult?.error)
        assertTrue(pauseReport.finalResponse.startsWith("Maaf"))

        // 3. Test OPEN_APP graceful failure when Chrome is not found (TEST 7)
        val chromeReport = orchestrator.processUserInput("Buka Chrome")
        assertEquals("OPEN_APP", chromeReport.toolCall?.toolName)
        assertFalse(chromeReport.toolResult?.success == true)
        assertEquals(ToolErrorType.NOT_FOUND, chromeReport.toolResult?.error)

        // 4. Test PERMISSION_REQUIRED when CAMERA permission is missing
        val cameraReport = orchestrator.processUserInput("Buka kamera")
        assertEquals("LAUNCH_CAMERA", cameraReport.toolCall?.toolName)
        assertFalse(cameraReport.toolResult?.success == true)
        assertEquals(ToolErrorType.PERMISSION_REQUIRED, cameraReport.toolResult?.error)
        assertEquals("Capkidi membutuhkan izin kamera.", cameraReport.toolResult?.userMessage)

        // 5. Test unregistered / arbitrary tool is blocked with INVALID_TOOL
        val invalidToolResult = executor.execute(ToolCall("1", "EXECUTE_SHELL_COMMAND", emptyMap()))
        assertFalse(invalidToolResult.success)
        assertEquals(ToolErrorType.INVALID_TOOL, invalidToolResult.error)
    }

    @Test
    fun `STEP 4 VoiceModelRouter validates AUDIO_INPUT and AUDIO_OUTPUT and fails over from Primary to Fallback`() = runTest {
        SafeVoiceLogger.clearLogs()
        val secretKey = "sk-or-v1-voicesecret123"

        val fakeSttTtsProvider = object : SpeechToTextProvider, TextToSpeechProvider {
            override val providerType: ProviderType = ProviderType.OPENROUTER

            override suspend fun transcribe(request: STTProviderRequest): TranscriptionResult {
                return TranscriptionResult(
                    success = true,
                    text = request.audioPayload.simulatedPromptHint ?: "nyalakan senter",
                    language = request.language,
                    confidence = 0.98f,
                    durationMs = request.audioPayload.durationMs,
                    provider = ProviderType.OPENROUTER,
                    model = request.modelId
                )
            }

            override suspend fun synthesize(request: TTSProviderRequest): SpeechSynthesisResult {
                return SpeechSynthesisResult(
                    success = true,
                    text = request.text,
                    audioBytes = ByteArray(128) { 1 },
                    provider = ProviderType.OPENROUTER,
                    model = request.modelId
                )
            }
        }

        val configSource = object : AIEngineConfigSource {
            override suspend fun getCategoryGroup(category: AICategory): CategoryModelGroup {
                return when (category) {
                    AICategory.STT -> CategoryModelGroup(
                        category = AICategory.STT,
                        // Primary slot is a text-only model without AUDIO_INPUT -> must be rejected with STT_UNSUPPORTED
                        primary = ModelSlotConfig(
                            category = AICategory.STT,
                            priority = SlotPriority.PRIMARY,
                            provider = ProviderType.OPENROUTER,
                            modelId = "openai/gpt-4o-mini-text-only",
                            baseUrl = ProviderType.OPENROUTER.defaultBaseUrl,
                            apiKeyRef = "stt_primary",
                            enabled = true,
                            capabilities = setOf(ModelCapability.TEXT_INPUT, ModelCapability.TEXT_OUTPUT)
                        ),
                        // Fallback slot supports AUDIO_INPUT -> must succeed
                        fallback = ModelSlotConfig(
                            category = AICategory.STT,
                            priority = SlotPriority.FALLBACK,
                            provider = ProviderType.OPENROUTER,
                            modelId = "openai/whisper-large-v3",
                            baseUrl = ProviderType.OPENROUTER.defaultBaseUrl,
                            apiKeyRef = "stt_fallback",
                            enabled = true,
                            capabilities = setOf(ModelCapability.AUDIO_INPUT, ModelCapability.TEXT_OUTPUT)
                        ),
                        backup = ModelSlotConfig(
                            category = AICategory.STT,
                            priority = SlotPriority.BACKUP,
                            provider = ProviderType.CUSTOM_API,
                            modelId = "whisper-1",
                            baseUrl = ProviderType.CUSTOM_API.defaultBaseUrl,
                            apiKeyRef = "stt_backup",
                            enabled = false,
                            capabilities = setOf(ModelCapability.AUDIO_INPUT, ModelCapability.TEXT_OUTPUT)
                        )
                    )
                    else -> CategoryModelGroup(
                        category = AICategory.TTS,
                        // Primary slot is a text-only model without AUDIO_OUTPUT -> must be rejected with TTS_UNSUPPORTED
                        primary = ModelSlotConfig(
                            category = AICategory.TTS,
                            priority = SlotPriority.PRIMARY,
                            provider = ProviderType.OPENROUTER,
                            modelId = "meta-llama/llama-3-8b-text",
                            baseUrl = ProviderType.OPENROUTER.defaultBaseUrl,
                            apiKeyRef = "tts_primary",
                            enabled = true,
                            capabilities = setOf(ModelCapability.TEXT_INPUT, ModelCapability.TEXT_OUTPUT)
                        ),
                        // Fallback slot supports AUDIO_OUTPUT -> must succeed
                        fallback = ModelSlotConfig(
                            category = AICategory.TTS,
                            priority = SlotPriority.FALLBACK,
                            provider = ProviderType.OPENROUTER,
                            modelId = "elevenlabs/tts-turbo-v2.5",
                            baseUrl = ProviderType.OPENROUTER.defaultBaseUrl,
                            apiKeyRef = "tts_fallback",
                            enabled = true,
                            capabilities = setOf(ModelCapability.TEXT_INPUT, ModelCapability.AUDIO_OUTPUT)
                        ),
                        backup = ModelSlotConfig(
                            category = AICategory.TTS,
                            priority = SlotPriority.BACKUP,
                            provider = ProviderType.CUSTOM_API,
                            modelId = "tts-1",
                            baseUrl = ProviderType.CUSTOM_API.defaultBaseUrl,
                            apiKeyRef = "tts_backup",
                            enabled = false,
                            capabilities = setOf(ModelCapability.TEXT_INPUT, ModelCapability.AUDIO_OUTPUT)
                        )
                    )
                }
            }

            override suspend fun getProviderConfig(providerType: ProviderType): ProviderConfig {
                return ProviderConfig(providerType = providerType)
            }

            override fun resolveApiKey(slot: ModelSlotConfig, providerConfig: ProviderConfig): String {
                return secretKey
            }
        }

        val router = VoiceModelRouter(
            configSource = configSource,
            sttProviders = mapOf(ProviderType.OPENROUTER to fakeSttTtsProvider),
            ttsProviders = mapOf(ProviderType.OPENROUTER to fakeSttTtsProvider)
        )

        val audioPayload = AudioRecorder.buildSyntheticWavPayload(
            durationMs = 1_000L,
            simulatedPromptHint = "nyalakan senter"
        )

        // 1. Test STT failover from unsupported Primary to audio-capable Fallback
        val sttResult = router.routeSpeechToText(audioPayload = audioPayload, language = "id")
        assertTrue(sttResult.success)
        assertEquals("nyalakan senter", sttResult.text)
        assertEquals(SlotPriority.FALLBACK, sttResult.slotUsed)
        assertTrue(sttResult.fallbackUsed)
        assertEquals(2, sttResult.attempts.size)
        assertEquals(VoiceErrorType.STT_UNSUPPORTED, sttResult.attempts[0].errorType)
        assertEquals(
            "Model STT yang dipilih tidak mendukung audio input.",
            sttResult.attempts[0].errorMessage
        )

        // 2. Test TTS failover from unsupported Primary to audio-output Fallback
        val ttsResult = router.routeTextToSpeech(text = "Hello, saya Capkidi.")
        assertTrue(ttsResult.success)
        assertEquals(SlotPriority.FALLBACK, ttsResult.slotUsed)
        assertTrue(ttsResult.fallbackUsed)
        assertEquals(2, ttsResult.attempts.size)
        assertEquals(VoiceErrorType.TTS_UNSUPPORTED, ttsResult.attempts[0].errorType)
        assertEquals(
            "Model TTS yang dipilih tidak mendukung audio output.",
            ttsResult.attempts[0].errorMessage
        )

        // 3. Verify SafeVoiceLogger never logs API keys or raw audio
        val voiceLogs = SafeVoiceLogger.getRecentLogs()
        assertTrue(voiceLogs.isNotEmpty())
        voiceLogs.forEach { log ->
            assertFalse(log.toString().contains(secretKey))
        }
    }

    @Test
    fun `STEP 4 Wake Word Hey Cap and Full Pipeline executes Hey Cap nyalakan senter to FLASHLIGHT_ON and TTS`() = runTest {
        // 1. Verify wake word extraction for "Hey Cap, nyalakan senter"
        val extracted = OnDeviceWakeWordEngine.matchWakePhraseAndExtractCommand(
            utterance = "Hey Cap, nyalakan senter",
            wakePhrase = "Hey Cap"
        )
        assertEquals("nyalakan senter", extracted)

        // Verify non-wake phrase returns null
        val nonMatch = OnDeviceWakeWordEngine.matchWakePhraseAndExtractCommand(
            utterance = "Buka pengaturan sekarang",
            wakePhrase = "Hey Cap"
        )
        assertEquals(null, nonMatch)

        // 2. Setup fake FLASHLIGHT_ON tool and voice pipeline
        val fakeFlashlightOnTool = object : CapkidiTool {
            override val name: String = "FLASHLIGHT_ON"
            override val description: String = "Turn on flashlight"
            override val parameters: List<ToolParameterSpec> = emptyList()
            override val requiredPermissions: Set<CapkidiPermission> = emptySet()

            override suspend fun execute(arguments: Map<String, Any?>): ToolResult {
                return ToolResult(
                    success = true,
                    toolName = name,
                    userMessage = "Senter sudah dinyalakan."
                )
            }
        }

        val registry = ToolRegistry(listOf(fakeFlashlightOnTool, GetTimeTool()))
        val executor = ToolExecutor(
            toolRegistry = registry,
            permissionChecker = object : PermissionChecker {
                override fun isGranted(permission: CapkidiPermission): Boolean = true
            }
        )
        val orchestrator = MasterOrchestrator(registry, executor)

        val fakeVoiceProvider = object : SpeechToTextProvider, TextToSpeechProvider {
            override val providerType: ProviderType = ProviderType.OPENROUTER

            override suspend fun transcribe(request: STTProviderRequest): TranscriptionResult {
                return TranscriptionResult(
                    success = true,
                    text = request.audioPayload.simulatedPromptHint ?: "nyalakan senter",
                    language = request.language,
                    confidence = 0.99f,
                    durationMs = request.audioPayload.durationMs,
                    provider = ProviderType.OPENROUTER,
                    model = request.modelId
                )
            }

            override suspend fun synthesize(request: TTSProviderRequest): SpeechSynthesisResult {
                return SpeechSynthesisResult(
                    success = true,
                    text = request.text,
                    audioBytes = ByteArray(64) { 2 },
                    provider = ProviderType.OPENROUTER,
                    model = request.modelId
                )
            }
        }

        val configSource = object : AIEngineConfigSource {
            override suspend fun getCategoryGroup(category: AICategory): CategoryModelGroup {
                val isStt = category == AICategory.STT
                val caps = if (isStt) {
                    setOf(ModelCapability.AUDIO_INPUT, ModelCapability.TEXT_OUTPUT)
                } else {
                    setOf(ModelCapability.TEXT_INPUT, ModelCapability.AUDIO_OUTPUT)
                }
                val modelId = if (isStt) "openai/whisper-large-v3" else "elevenlabs/tts-turbo-v2.5"
                val slot = ModelSlotConfig(
                    category = category,
                    priority = SlotPriority.PRIMARY,
                    provider = ProviderType.OPENROUTER,
                    modelId = modelId,
                    baseUrl = ProviderType.OPENROUTER.defaultBaseUrl,
                    apiKeyRef = "ref",
                    enabled = true,
                    capabilities = caps
                )
                return CategoryModelGroup(category, slot, slot.copy(priority = SlotPriority.FALLBACK), slot.copy(priority = SlotPriority.BACKUP))
            }

            override suspend fun getProviderConfig(providerType: ProviderType): ProviderConfig =
                ProviderConfig(providerType = providerType)

            override fun resolveApiKey(slot: ModelSlotConfig, providerConfig: ProviderConfig): String =
                "sk-or-v1-test"
        }

        val fakeWakeWordEngine = object : WakeWordEngine {
            override val state: StateFlow<WakeWordLifecycleState> =
                MutableStateFlow(WakeWordLifecycleState.LISTENING_FOR_WAKE_WORD)
            override val events: SharedFlow<WakeWordEvent> = MutableSharedFlow()
            override val currentWakePhrase: StateFlow<String> = MutableStateFlow("Hey Cap")
            override fun start(): Result<Unit> = Result.success(Unit)
            override fun stop() {}
            override fun pause() {}
            override fun resume() {}
            override fun setWakePhrase(phrase: String) {}
            override suspend fun evaluateLocalUtterance(utterance: String): Boolean = true
        }

        val router = VoiceModelRouter(
            configSource = configSource,
            sttProviders = mapOf(ProviderType.OPENROUTER to fakeVoiceProvider),
            ttsProviders = mapOf(ProviderType.OPENROUTER to fakeVoiceProvider)
        )

        val controller = VoiceController(
            scope = backgroundScope,
            wakeWordEngine = fakeWakeWordEngine,
            voiceModelRouter = router,
            masterOrchestrator = orchestrator
        )

        // Execute full pipeline: "Hey Cap, nyalakan senter"
        val report = controller.processWakeWordUtterance("Hey Cap, nyalakan senter")

        assertTrue(report.wakeWordTriggered)
        assertEquals("Hey Cap", report.wakePhraseUsed)
        assertEquals("nyalakan senter", report.sttResult?.text)
        assertEquals("FLASHLIGHT_ON", report.orchestratorReport?.toolCall?.toolName)
        assertTrue(report.orchestratorReport?.toolResult?.success == true)
        assertTrue(report.responseText.contains("senter sudah dinyalakan", ignoreCase = true))
        assertTrue(report.ttsResult?.success == true)
        assertEquals(VoiceState.IDLE, controller.voiceState.value)

        // Test privacy toggle: Disable Voice blocks STT & TTS
        controller.applySettings(VoiceRuntimeSettings(disableVoice = true))
        val blockedStt = controller.stopListeningAndTranscribe()
        assertFalse(blockedStt.success)
        assertEquals(VoiceState.ERROR, controller.voiceState.value)

        // Test cancelOrInterrupt resets state back to IDLE
        controller.cancelOrInterrupt()
        assertEquals(VoiceState.IDLE, controller.voiceState.value)
    }

    @Test
    fun `STEP 5 Notification Intelligence enforces default OFF app filter, classifies priority, and answers natural queries`() = runTest {
        val manager = com.example.core.notification.NotificationIntelligenceManager()

        // 1. Verify classification rules: LOW (promo), NORMAL (chat), HIGH (important), URGENT (security/OTP)
        assertEquals(
            com.example.core.notification.NotificationClassification.LOW,
            com.example.core.notification.NotificationIntelligenceManager.classifyLocally(
                "Promo Flash Sale",
                "Diskon 50% dan cashback hari ini!"
            )
        )
        assertEquals(
            com.example.core.notification.NotificationClassification.NORMAL,
            com.example.core.notification.NotificationIntelligenceManager.classifyLocally(
                "Dimas",
                "Bro, nanti jam 7 jadi ketemu?"
            )
        )
        assertEquals(
            com.example.core.notification.NotificationClassification.HIGH,
            com.example.core.notification.NotificationIntelligenceManager.classifyLocally(
                "Lead Project",
                "Penting: deadline rapat dimajukan segera."
            )
        )
        assertEquals(
            com.example.core.notification.NotificationClassification.URGENT,
            com.example.core.notification.NotificationIntelligenceManager.classifyLocally(
                "Security Alert",
                "Kode OTP verification code Anda adalah 882910."
            )
        )

        // 2. Default: all apps are OFF -> WhatsApp notification must be ignored
        val rejectedWhenOff = manager.onNotificationPosted(
            id = "wa_1",
            packageName = "com.whatsapp",
            appName = "WhatsApp",
            title = "Dimas",
            content = "Bro, nanti jam 7 jadi ketemu?"
        )
        assertFalse(rejectedWhenOff)
        assertTrue(manager.notifications.value.isEmpty())

        // 3. Enable WhatsApp in Allowed Apps -> WhatsApp notification is accepted, Telegram still OFF
        manager.updatePrivacyConfiguration(
            allowedKeys = setOf("whatsapp"),
            analysisEnabled = false
        )
        val acceptedWhatsApp = manager.onNotificationPosted(
            id = "wa_1",
            packageName = "com.whatsapp",
            appName = "WhatsApp",
            title = "Dimas",
            content = "Bro, nanti jam 7 jadi ketemu?"
        )
        val rejectedTelegram = manager.onNotificationPosted(
            id = "tg_1",
            packageName = "org.telegram.messenger",
            appName = "Telegram",
            title = "Budi",
            content = "Halo dari Telegram"
        )
        assertTrue(acceptedWhatsApp)
        assertFalse(rejectedTelegram)
        assertEquals(1, manager.notifications.value.size)

        // 4. Test MasterOrchestrator with ReadNotificationsTool
        var notifPermissionGranted = false
        val permChecker = object : PermissionChecker {
            override fun isGranted(permission: CapkidiPermission): Boolean {
                return if (permission == CapkidiPermission.NOTIFICATION_LISTENER) {
                    notifPermissionGranted
                } else {
                    true
                }
            }
        }
        val readNotifTool = com.example.data.tools.ReadNotificationsTool(
            notificationManager = manager,
            permissionChecker = permChecker
        )
        val registry = ToolRegistry(listOf(readNotifTool))
        val executor = ToolExecutor(registry, permChecker)
        val orchestrator = MasterOrchestrator(registry, executor)

        // When NOTIFICATION_LISTENER is not granted -> NOTIFICATION_ACCESS_REQUIRED
        val deniedReport = orchestrator.processUserInput("Ada WhatsApp?")
        assertEquals("READ_NOTIFICATIONS", deniedReport.toolCall?.toolName)
        assertFalse(deniedReport.toolResult?.success == true)
        assertEquals(ToolErrorType.NOTIFICATION_ACCESS_REQUIRED, deniedReport.toolResult?.error)
        assertEquals(
            "Notification access diperlukan agar Capkidi dapat membaca notification.",
            deniedReport.finalResponse
        )

        // Grant NOTIFICATION_LISTENER and query "Ada WhatsApp?"
        notifPermissionGranted = true
        val waSummaryReport = orchestrator.processUserInput("Ada WhatsApp?")
        assertTrue(waSummaryReport.toolResult?.success == true)
        assertEquals("Ada satu pesan WhatsApp dari Dimas.", waSummaryReport.finalResponse)

        // Follow-up query: "Bacain"
        val readDetailReport = orchestrator.processUserInput("Bacain")
        assertTrue(readDetailReport.toolResult?.success == true)
        assertEquals(
            "Pesan WhatsApp dari Dimas: Bro, nanti jam 7 jadi ketemu?",
            readDetailReport.finalResponse
        )

        // Specific sender query: "Pesan Dimas tadi apa?"
        val senderReport = orchestrator.processUserInput("Pesan Dimas tadi apa?")
        assertTrue(senderReport.toolResult?.success == true)
        assertEquals(
            "Pesan WhatsApp dari Dimas: Bro, nanti jam 7 jadi ketemu?",
            senderReport.finalResponse
        )
    }

    @Test
    fun `STEP 5 DirectCommandRouter and VisionController enforce permission, capability check, and temp cleanup`() = runTest {
        val router = DirectCommandRouter()

        // 1. Test Step 5 DirectCommandRouter media & vision commands
        val volDecision = router.tryRouteDirectCommand("Volume jadi 50 persen")
        assertNotNull(volDecision)
        assertEquals("MEDIA_SET_VOLUME", volDecision?.toolCall?.toolName)
        assertEquals(50, volDecision?.toolCall?.arguments?.get("volumePercent"))

        val currentMediaDecision = router.tryRouteDirectCommand("Lagu apa yang lagi diputar?")
        assertNotNull(currentMediaDecision)
        assertEquals("GET_CURRENT_MEDIA", currentMediaDecision?.toolCall?.toolName)

        val visionDecision = router.tryRouteDirectCommand("Ini apa?")
        assertNotNull(visionDecision)
        assertEquals("ANALYZE_IMAGE", visionDecision?.toolCall?.toolName)

        // 2. Test VisionController permission, capability check, and temp data cleanup
        var cameraGranted = false
        var useVisionCapableModel = false

        val fakeVisionProvider = object : AIProvider {
            override val providerType: ProviderType = ProviderType.OPENROUTER

            override suspend fun execute(
                request: AIRequest,
                slotConfig: ModelSlotConfig,
                apiKey: String,
                authType: AuthType,
                timeoutMs: Long
            ): AIResult {
                return AIResult.Success(
                    AIResponse(
                        success = true,
                        text = "Ini adalah gambar dokumen Invoice #CK-2026-05 untuk Smart Desk Lamp Pro.",
                        provider = ProviderType.OPENROUTER,
                        model = slotConfig.modelId
                    )
                )
            }

            override fun stream(
                request: AIRequest,
                slotConfig: ModelSlotConfig,
                apiKey: String,
                authType: AuthType,
                timeoutMs: Long
            ): Flow<AIStreamChunk> = flow {}

            override suspend fun testConnection(
                baseUrl: String,
                apiKey: String,
                modelId: String,
                authType: AuthType,
                timeoutMs: Long
            ): AIResult = AIResult.Failure(
                AIError.UnknownError(),
                AIResponse(false, "", ProviderType.OPENROUTER, modelId)
            )
        }

        val configSource = object : AIEngineConfigSource {
            override suspend fun getCategoryGroup(category: AICategory): CategoryModelGroup {
                val modelId = if (useVisionCapableModel) {
                    "google/gemini-2.5-pro-vision"
                } else {
                    "deepseek/deepseek-r1"
                }
                val caps = if (useVisionCapableModel) {
                    setOf(
                        ModelCapability.TEXT_INPUT,
                        ModelCapability.IMAGE_INPUT,
                        ModelCapability.TEXT_OUTPUT
                    )
                } else {
                    setOf(ModelCapability.TEXT_INPUT, ModelCapability.TEXT_OUTPUT)
                }
                val primary = ModelSlotConfig(
                    category = AICategory.VISION,
                    priority = SlotPriority.PRIMARY,
                    provider = ProviderType.OPENROUTER,
                    modelId = modelId,
                    baseUrl = ProviderType.OPENROUTER.defaultBaseUrl,
                    apiKeyRef = "vision_primary",
                    enabled = true,
                    capabilities = caps
                )
                return CategoryModelGroup(
                    category = AICategory.VISION,
                    primary = primary,
                    fallback = primary.copy(priority = SlotPriority.FALLBACK, enabled = false),
                    backup = primary.copy(priority = SlotPriority.BACKUP, enabled = false)
                )
            }

            override suspend fun getProviderConfig(providerType: ProviderType): ProviderConfig =
                ProviderConfig(providerType = providerType)

            override fun resolveApiKey(slot: ModelSlotConfig, providerConfig: ProviderConfig): String =
                "sk-or-v1-visiontest"
        }

        val engine = AIEngine(
            providers = mapOf(ProviderType.OPENROUTER to fakeVisionProvider),
            configSource = configSource
        )
        val permChecker = object : PermissionChecker {
            override fun isGranted(permission: CapkidiPermission): Boolean {
                return if (permission == CapkidiPermission.CAMERA) cameraGranted else true
            }
        }
        val visionController = com.example.core.vision.VisionController(
            aiEngine = engine,
            configSource = configSource,
            permissionChecker = permChecker
        )

        // Denied when CAMERA permission is not granted
        val deniedOpen = visionController.openCamera()
        assertNotNull(deniedOpen)
        assertEquals(ToolErrorType.CAMERA_PERMISSION_REQUIRED, deniedOpen?.errorType)

        // Grant CAMERA permission and simulate pre-compressed draft
        cameraGranted = true
        assertEquals(null, visionController.openCamera())
        assertEquals(com.example.core.vision.VisionState.CAMERA_OPEN, visionController.state.value)

        // Inject a captured draft directly to test capability check and confirmAndAnalyze in JVM test
        val draftField = com.example.core.vision.VisionController::class.java.getDeclaredField("_currentDraft")
        draftField.isAccessible = true
        @Suppress("UNCHECKED_CAST")
        val draftFlow = draftField.get(visionController) as MutableStateFlow<com.example.core.vision.CapturedImageDraft?>
        val draft1 = com.example.core.vision.CapturedImageDraft(
            jpegBytes = ByteArray(256) { 0x42 },
            width = 800,
            height = 600,
            originalSizeBytes = 512,
            compressedSizeBytes = 256
        )
        draftFlow.value = draft1

        // When model does NOT support IMAGE_INPUT -> VISION_UNSUPPORTED and draft is wiped
        useVisionCapableModel = false
        val unsupportedReport = visionController.confirmAndAnalyze("Ini apa?")
        assertFalse(unsupportedReport.success)
        assertEquals(ToolErrorType.VISION_UNSUPPORTED, unsupportedReport.errorType)
        assertEquals("Model tidak mendukung analisis gambar.", unsupportedReport.errorMessage)
        assertTrue(draft1.isCleared)

        // When model supports IMAGE_INPUT -> succeeds through AICategory.VISION and wipes temporary bytes
        useVisionCapableModel = true
        val draft2 = com.example.core.vision.CapturedImageDraft(
            jpegBytes = ByteArray(256) { 0x42 },
            width = 800,
            height = 600,
            originalSizeBytes = 512,
            compressedSizeBytes = 256
        )
        draftFlow.value = draft2

        val successReport = visionController.confirmAndAnalyze("Ini apa?")
        assertTrue(successReport.success)
        assertEquals(ProviderType.OPENROUTER, successReport.provider)
        assertEquals("google/gemini-2.5-pro-vision", successReport.model)
        assertTrue(successReport.responseText.contains("Invoice #CK-2026-05"))
        assertTrue(draft2.isCleared)
        assertEquals(null, visionController.currentDraft.value)
    }

    @Test
    fun `STEP 6 Final Tests 1 to 7 verify Real-Time Intelligence, Local Memory, Consent OFF, and Offline handling`() = runTest {
        var isOnline = true
        val connectivityChecker = object : com.example.core.realtime.NetworkConnectivityChecker {
            override fun isOnline(): Boolean = isOnline
        }

        val fakeWebSearchProvider = object : com.example.core.realtime.WebSearchProvider {
            override val providerName: String = "VerifiedWebSearch"

            override suspend fun searchWeb(
                query: String,
                maxResults: Int,
                language: String
            ): com.example.core.realtime.WebSearchResponse {
                if (!connectivityChecker.isOnline()) {
                    return com.example.core.realtime.WebSearchResponse(
                        success = false,
                        query = query,
                        providerName = providerName,
                        errorType = ToolErrorType.NETWORK_ERROR,
                        errorMessage = com.example.core.realtime.NetworkConnectivityChecker.OFFLINE_USER_MESSAGE
                    )
                }
                val items = listOf(
                    com.example.core.realtime.WebSearchResultItem(
                        title = "Breakthrough Teknologi AI Generatif Terbaru 2026",
                        url = "https://example.org/ai-breakthrough-2026",
                        snippet = "Model AI multimodal terbaru menghadirkan penalaran cepat dan efisiensi tinggi pada perangkat mobile.",
                        source = "TechJournal",
                        publishedAt = "2026-11-27"
                    ),
                    com.example.core.realtime.WebSearchResultItem(
                        title = "Perkembangan Agentic AI di Android",
                        url = "https://example.org/agentic-ai-android",
                        snippet = "Integrasi tool calling lokal dan memori on-device semakin populer.",
                        source = "AndroidDevNews",
                        publishedAt = "2026-11-26"
                    )
                )
                return com.example.core.realtime.WebSearchResponse(
                    success = true,
                    query = query,
                    providerName = providerName,
                    results = items,
                    citations = items.mapNotNull { it.toCitation() }
                )
            }

            override suspend fun searchNews(
                query: String,
                timeRange: String,
                maxResults: Int,
                language: String
            ): com.example.core.realtime.WebSearchResponse {
                if (!connectivityChecker.isOnline()) {
                    return com.example.core.realtime.WebSearchResponse(
                        success = false,
                        query = query,
                        providerName = providerName,
                        errorType = ToolErrorType.NETWORK_ERROR,
                        errorMessage = com.example.core.realtime.NetworkConnectivityChecker.OFFLINE_USER_MESSAGE
                    )
                }
                val items = listOf(
                    com.example.core.realtime.WebSearchResultItem(
                        title = "Berita AI Terbaru: Standar Keamanan AI On-Device Diumumkan",
                        url = "https://example.org/news/ai-on-device-2026",
                        snippet = "Konsorsium industri merilis standar privasi dan keamanan baru untuk asisten AI personal di smartphone.",
                        source = "KompasTekno",
                        publishedAt = "2026-11-27T08:00:00Z"
                    )
                )
                return com.example.core.realtime.WebSearchResponse(
                    success = true,
                    query = query,
                    providerName = providerName,
                    results = items,
                    citations = items.mapNotNull { it.toCitation() }
                )
            }
        }

        val fakeWeatherProvider = object : com.example.core.realtime.WeatherProvider {
            override val providerName: String = "Open-Meteo Real-Time Weather"

            override suspend fun getCurrentWeather(
                location: String
            ): com.example.core.realtime.WeatherReport {
                if (!connectivityChecker.isOnline()) {
                    return com.example.core.realtime.WeatherReport(
                        success = false,
                        location = location,
                        providerName = providerName,
                        errorType = ToolErrorType.NETWORK_ERROR,
                        errorMessage = com.example.core.realtime.NetworkConnectivityChecker.OFFLINE_USER_MESSAGE
                    )
                }
                return com.example.core.realtime.WeatherReport(
                    success = true,
                    location = location,
                    temperatureCelsius = 30.5,
                    condition = "Cerah Berawan",
                    humidityPercent = 72,
                    windSpeedKmh = 14.2,
                    forecastSummary = "Prakiraan hari ini: Cerah Berawan",
                    providerName = providerName,
                    observedAt = "2026-11-27T15:00"
                )
            }
        }

        val inMemoryDao = com.example.data.local.InMemoryMemoryDao()
        val memoryEngine = com.example.core.memory.MemoryEngine(inMemoryDao)
        val memorySearch = com.example.core.memory.MemorySearch(memoryEngine)
        val memoryRetriever = com.example.core.memory.MemoryRetriever(memoryEngine)
        val memoryExtractor = com.example.core.memory.MemoryExtractor(memoryEngine)
        val conversationSummarizer = com.example.core.memory.ConversationSummarizer(memoryEngine, null)
        val contextBuilder = com.example.core.memory.ContextBuilder(
            memoryEngine = memoryEngine,
            memoryRetriever = memoryRetriever,
            conversationSummarizer = conversationSummarizer
        )
        val researchEngine = com.example.core.realtime.ResearchEngine(
            webSearchProvider = fakeWebSearchProvider,
            networkChecker = connectivityChecker,
            aiEngine = null
        )

        val tools = listOf(
            com.example.data.tools.WebSearchTool(fakeWebSearchProvider, researchEngine),
            com.example.data.tools.NewsSearchTool(fakeWebSearchProvider, researchEngine),
            com.example.data.tools.GetWeatherTool(fakeWeatherProvider, memoryRetriever),
            com.example.data.tools.ResearchTool(researchEngine),
            com.example.data.tools.RealTimeQueryTool(researchEngine),
            com.example.data.tools.MemorySaveTool(memoryEngine, memoryExtractor),
            com.example.data.tools.MemoryQueryTool(memorySearch),
            com.example.data.tools.MemoryUpdateTool(memoryEngine)
        )
        val registry = ToolRegistry(tools)
        val executor = ToolExecutor(
            toolRegistry = registry,
            permissionChecker = object : PermissionChecker {
                override fun isGranted(permission: CapkidiPermission): Boolean = true
            }
        )
        val orchestrator = MasterOrchestrator(
            toolRegistry = registry,
            toolExecutor = executor,
            aiEngine = null,
            memoryRetriever = memoryRetriever,
            memoryExtractor = memoryExtractor,
            contextBuilder = contextBuilder,
            conversationSummarizer = conversationSummarizer
        )

        // Verify Static Knowledge vs Real-Time Information detector
        val detector = com.example.core.realtime.RealTimeDetector()
        assertEquals(
            com.example.core.realtime.InformationNeedType.STATIC_KNOWLEDGE,
            detector.analyze("Siapa Albert Einstein?").needType
        )
        assertEquals(
            com.example.core.realtime.InformationNeedType.REAL_TIME_INFORMATION,
            detector.analyze("Berita AI terbaru?").needType
        )
        assertEquals(
            com.example.core.realtime.InformationNeedType.REAL_TIME_INFORMATION,
            detector.analyze("Cuaca Jakarta sekarang?").needType
        )

        // TEST 1: "Berita AI terbaru." -> NEWS_SEARCH -> current results, verified sources, summary
        val test1Report = orchestrator.processUserInput("Berita AI terbaru.")
        assertEquals("NEWS_SEARCH", test1Report.toolCall?.toolName)
        assertTrue(test1Report.toolResult?.success == true)
        assertTrue(test1Report.sources.isNotEmpty())
        assertEquals("https://example.org/news/ai-on-device-2026", test1Report.sources.first().url)
        assertTrue(test1Report.finalResponse.contains("Berita AI Terbaru"))

        // TEST 2: "Cuaca Jakarta sekarang?" -> GET_WEATHER -> real-time weather response
        val test2Report = orchestrator.processUserInput("Cuaca Jakarta sekarang?")
        assertEquals("GET_WEATHER", test2Report.toolCall?.toolName)
        assertTrue(test2Report.toolResult?.success == true)
        assertTrue(test2Report.finalResponse.contains("Jakarta"))
        assertTrue(test2Report.finalResponse.contains("Cerah Berawan"))

        // TEST 3: "Cari informasi tentang teknologi AI terbaru." -> RESEARCH -> WEB_SEARCH -> sources -> summary
        val test3Report = orchestrator.processUserInput("Cari informasi tentang teknologi AI terbaru.")
        assertEquals("RESEARCH", test3Report.toolCall?.toolName)
        assertTrue(test3Report.toolResult?.success == true)
        assertEquals(2, test3Report.sources.size)
        assertTrue(test3Report.finalResponse.contains("Sources:"))

        // TEST 4: "Simpan bahwa gue suka jawaban singkat." -> MEMORY_SAVE -> USER_PREFERENCE
        val test4Report = orchestrator.processUserInput("Simpan bahwa gue suka jawaban singkat.")
        assertEquals("MEMORY_SAVE", test4Report.toolCall?.toolName)
        assertTrue(test4Report.toolResult?.success == true)
        val savedPref = memoryEngine.retrieveByKey("response_style_preference")
        assertNotNull(savedPref)
        assertEquals(com.example.core.memory.MemoryType.USER_PREFERENCE, savedPref?.type)

        // TEST 5: "Apa yang lu ingat tentang gue?" -> MEMORY_QUERY -> relevant memories response
        val test5Report = orchestrator.processUserInput("Apa yang lu ingat tentang gue?")
        assertEquals("MEMORY_QUERY", test5Report.toolCall?.toolName)
        assertTrue(test5Report.toolResult?.success == true)
        assertTrue(test5Report.finalResponse.contains("jawaban singkat", ignoreCase = true))

        // Combined Real-Time + Memory Flow:
        // User: "Gue tinggal di Jakarta." -> saves location = Jakarta
        // User: "Cuaca sekarang gimana?" -> resolves Jakarta from MemoryRetriever -> GET_WEATHER(Jakarta)
        val factReport = orchestrator.processUserInput("Gue tinggal di Jakarta.")
        assertNotNull(factReport.extractedMemory)
        assertEquals("location", factReport.extractedMemory?.key)
        assertEquals("Jakarta", factReport.extractedMemory?.value)

        val weatherWithMemoryReport = orchestrator.processUserInput("Cuaca sekarang gimana?")
        assertEquals("GET_WEATHER", weatherWithMemoryReport.toolCall?.toolName)
        assertEquals("Jakarta", weatherWithMemoryReport.toolCall?.arguments?.get("location"))
        assertTrue(weatherWithMemoryReport.toolResult?.success == true)
        assertTrue(weatherWithMemoryReport.finalResponse.contains("Jakarta"))

        // Security check: Sensitive credentials must NEVER be saved in MemoryEngine
        val rejectedSecret = memoryEngine.save(
            type = com.example.core.memory.MemoryType.USER_FACT,
            key = "secret_api_key",
            value = "sk-or-v1-998877665544332211secret"
        )
        assertFalse(rejectedSecret.success)
        assertEquals(null, rejectedSecret.item)

        // TEST 6: Memory OFF -> "Simpan bahwa gue suka kopi." -> Memory not saved (MEMORY_DISABLED)
        memoryEngine.setMemoryEnabled(false)
        val test6Report = orchestrator.processUserInput("Simpan bahwa gue suka kopi.")
        assertEquals("MEMORY_SAVE", test6Report.toolCall?.toolName)
        assertFalse(test6Report.toolResult?.success == true)
        assertEquals(ToolErrorType.MEMORY_DISABLED, test6Report.toolResult?.error)

        // TEST 7: Internet OFF -> "Cuaca Jakarta sekarang?" -> Clear network error (NETWORK_ERROR)
        isOnline = false
        val test7Report = orchestrator.processUserInput("Cuaca Jakarta sekarang?")
        assertEquals("GET_WEATHER", test7Report.toolCall?.toolName)
        assertFalse(test7Report.toolResult?.success == true)
        assertEquals(ToolErrorType.NETWORK_ERROR, test7Report.toolResult?.error)
        assertTrue(
            test7Report.finalResponse.contains(
                "Capkidi membutuhkan koneksi internet untuk mendapatkan informasi terbaru."
            )
        )
    }

    @Test
    fun `Floating Assistant syncs OrbState, persists drag coordinates, and routes Pause musik through VoiceController`() = runTest {
        // 1. Verify CapkidiFloatingService coordinate & state updates (Tests 7, 8, 9, 10)
        com.example.service.floating.CapkidiFloatingService.updateCurrentCoordinates(890, 620)
        assertEquals(890, com.example.service.floating.CapkidiFloatingService.overlayState.value.xPx)
        assertEquals(620, com.example.service.floating.CapkidiFloatingService.overlayState.value.yPx)

        com.example.service.floating.CapkidiFloatingService.updateFloatingOrbState(
            com.example.core.model.OrbState.LISTENING
        )
        assertEquals(
            com.example.core.model.OrbState.LISTENING,
            com.example.service.floating.CapkidiFloatingService.floatingOrbState.value
        )

        // 2. Verify "Pause musik." voice command execution via VoiceController -> STT -> MasterOrchestrator -> MEDIA_PAUSE -> TTS
        val fakeMediaPauseTool = object : CapkidiTool {
            override val name: String = "MEDIA_PAUSE"
            override val description: String = "Pause active media"
            override val parameters: List<ToolParameterSpec> = emptyList()
            override val requiredPermissions: Set<CapkidiPermission> = emptySet()

            override suspend fun execute(arguments: Map<String, Any?>): ToolResult {
                return ToolResult(
                    success = true,
                    toolName = name,
                    userMessage = "Siap, musik sudah dijeda."
                )
            }
        }

        val registry = ToolRegistry(listOf(fakeMediaPauseTool))
        val executor = ToolExecutor(
            toolRegistry = registry,
            permissionChecker = object : PermissionChecker {
                override fun isGranted(permission: CapkidiPermission): Boolean = true
            }
        )
        val orchestrator = MasterOrchestrator(registry, executor)

        val fakeVoiceProvider = object : SpeechToTextProvider, TextToSpeechProvider {
            override val providerType: ProviderType = ProviderType.OPENROUTER

            override suspend fun transcribe(request: STTProviderRequest): TranscriptionResult {
                return TranscriptionResult(
                    success = true,
                    text = request.audioPayload.simulatedPromptHint ?: "Pause musik.",
                    language = request.language,
                    confidence = 0.99f,
                    durationMs = request.audioPayload.durationMs,
                    provider = ProviderType.OPENROUTER,
                    model = request.modelId
                )
            }

            override suspend fun synthesize(request: TTSProviderRequest): SpeechSynthesisResult {
                return SpeechSynthesisResult(
                    success = true,
                    text = request.text,
                    audioBytes = ByteArray(64) { 1 },
                    provider = ProviderType.OPENROUTER,
                    model = request.modelId
                )
            }
        }

        val configSource = object : AIEngineConfigSource {
            override suspend fun getCategoryGroup(category: AICategory): CategoryModelGroup {
                val isStt = category == AICategory.STT
                val caps = if (isStt) {
                    setOf(ModelCapability.AUDIO_INPUT, ModelCapability.TEXT_OUTPUT)
                } else {
                    setOf(ModelCapability.TEXT_INPUT, ModelCapability.AUDIO_OUTPUT)
                }
                val slot = ModelSlotConfig(
                    category = category,
                    priority = SlotPriority.PRIMARY,
                    provider = ProviderType.OPENROUTER,
                    modelId = if (isStt) "openai/whisper-large-v3" else "elevenlabs/tts-turbo-v2.5",
                    baseUrl = ProviderType.OPENROUTER.defaultBaseUrl,
                    apiKeyRef = "ref",
                    enabled = true,
                    capabilities = caps
                )
                return CategoryModelGroup(
                    category = category,
                    primary = slot,
                    fallback = slot.copy(priority = SlotPriority.FALLBACK),
                    backup = slot.copy(priority = SlotPriority.BACKUP)
                )
            }

            override suspend fun getProviderConfig(providerType: ProviderType): ProviderConfig =
                ProviderConfig(providerType = providerType)

            override fun resolveApiKey(slot: ModelSlotConfig, providerConfig: ProviderConfig): String =
                "sk-or-v1-test"
        }

        val fakeWakeWordEngine = object : WakeWordEngine {
            override val state: StateFlow<WakeWordLifecycleState> =
                MutableStateFlow(WakeWordLifecycleState.STOPPED)
            override val events: SharedFlow<WakeWordEvent> = MutableSharedFlow()
            override val currentWakePhrase: StateFlow<String> = MutableStateFlow("Hey Cap")
            override fun start(): Result<Unit> = Result.success(Unit)
            override fun stop() {}
            override fun pause() {}
            override fun resume() {}
            override fun setWakePhrase(phrase: String) {}
            override suspend fun evaluateLocalUtterance(utterance: String): Boolean = true
        }

        val router = VoiceModelRouter(
            configSource = configSource,
            sttProviders = mapOf(ProviderType.OPENROUTER to fakeVoiceProvider),
            ttsProviders = mapOf(ProviderType.OPENROUTER to fakeVoiceProvider)
        )

        val voiceController = VoiceController(
            scope = backgroundScope,
            wakeWordEngine = fakeWakeWordEngine,
            voiceModelRouter = router,
            masterOrchestrator = orchestrator
        )

        val audioPayload = AudioRecorder.buildSyntheticWavPayload(
            durationMs = 1_000L,
            simulatedPromptHint = "Pause musik."
        )
        val report = voiceController.executeFullVoicePipeline(audioPayload = audioPayload)

        assertEquals("Pause musik.", report.sttResult?.text)
        assertEquals("MEDIA_PAUSE", report.orchestratorReport?.toolCall?.toolName)
        assertTrue(report.orchestratorReport?.toolResult?.success == true)
        assertTrue(report.responseText.contains("Siap", ignoreCase = true))
        assertTrue(report.ttsResult?.success == true)
        assertEquals(VoiceState.IDLE, voiceController.voiceState.value)
    }
}



