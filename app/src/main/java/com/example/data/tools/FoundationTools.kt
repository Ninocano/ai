package com.example.data.tools

import android.content.Context
import com.example.core.memory.MemoryEngine
import com.example.core.memory.MemoryExtractor
import com.example.core.memory.MemoryRetriever
import com.example.core.memory.MemorySearch
import com.example.core.notification.NotificationIntelligenceManager
import com.example.core.realtime.ResearchEngine
import com.example.core.realtime.WeatherProvider
import com.example.core.realtime.WebSearchProvider
import com.example.core.tools.CapkidiPermission
import com.example.core.tools.CapkidiTool
import com.example.core.tools.PermissionChecker
import com.example.core.tools.ToolErrorType
import com.example.core.tools.ToolParameterSpec
import com.example.core.tools.ToolRegistry
import com.example.core.tools.ToolResult
import com.example.core.vision.VisionController

/**
 * Base class for fallback foundation tools when a subsystem is not injected in isolated unit tests.
 */
abstract class BaseFoundationTool(
    override val name: String,
    override val description: String,
    override val parameters: List<ToolParameterSpec> = emptyList(),
    override val requiredPermissions: Set<CapkidiPermission> = emptySet()
) : CapkidiTool {

    override val isFoundationOnly: Boolean = true

    override suspend fun execute(arguments: Map<String, Any?>): ToolResult {
        return ToolResult(
            success = false,
            toolName = name,
            data = mapOf("status" to "FOUNDATION_ONLY"),
            userMessage = "Tool belum tersedia.",
            error = ToolErrorType.NOT_SUPPORTED
        )
    }
}

class ReadNotificationsFoundationTool : BaseFoundationTool(
    name = "READ_NOTIFICATIONS",
    description = "Membaca daftar notifikasi aktif.",
    requiredPermissions = setOf(CapkidiPermission.NOTIFICATION_LISTENER)
)

class WebSearchFoundationTool : BaseFoundationTool(
    name = "WEB_SEARCH",
    description = "Melakukan pencarian informasi di web.",
    parameters = listOf(
        ToolParameterSpec("query", "string", required = true, description = "Kata kunci pencarian")
    )
)

class GetWeatherFoundationTool : BaseFoundationTool(
    name = "GET_WEATHER",
    description = "Mengambil informasi cuaca terkini.",
    parameters = listOf(
        ToolParameterSpec("location", "string", required = false, description = "Nama kota atau lokasi")
    )
)

class AnalyzeImageFoundationTool : BaseFoundationTool(
    name = "ANALYZE_IMAGE",
    description = "Menganalisis gambar dari kamera atau layar.",
    parameters = listOf(
        ToolParameterSpec("prompt", "string", required = false, description = "Pertanyaan tentang gambar")
    ),
    requiredPermissions = setOf(CapkidiPermission.CAMERA)
)

/**
 * Factory that builds the complete CAPKIDI [ToolRegistry] containing all 26 registered tools
 * across Steps 3, 5, 6, and 7.
 */
object DefaultToolRegistryFactory {

    fun create(
        context: Context,
        notificationManager: NotificationIntelligenceManager? = null,
        visionController: VisionController? = null,
        permissionChecker: PermissionChecker? = null,
        webSearchProvider: WebSearchProvider? = null,
        weatherProvider: WeatherProvider? = null,
        researchEngine: ResearchEngine? = null,
        memoryEngine: MemoryEngine? = null,
        memoryExtractor: MemoryExtractor? = null,
        memorySearch: MemorySearch? = null,
        memoryRetriever: MemoryRetriever? = null
    ): ToolRegistry {
        val appContext = context.applicationContext

        val readNotificationsTool: CapkidiTool = if (notificationManager != null) {
            ReadNotificationsTool(
                notificationManager = notificationManager,
                permissionChecker = permissionChecker
            )
        } else {
            ReadNotificationsFoundationTool()
        }

        val analyzeImageTool: CapkidiTool = if (visionController != null) {
            AnalyzeImageTool(
                visionController = visionController,
                permissionChecker = permissionChecker
            )
        } else {
            AnalyzeImageFoundationTool()
        }

        val webSearchTool: CapkidiTool = if (webSearchProvider != null) {
            WebSearchTool(
                webSearchProvider = webSearchProvider,
                researchEngine = researchEngine
            )
        } else {
            WebSearchFoundationTool()
        }

        val getWeatherTool: CapkidiTool = if (weatherProvider != null) {
            GetWeatherTool(
                weatherProvider = weatherProvider,
                memoryRetriever = memoryRetriever
            )
        } else {
            GetWeatherFoundationTool()
        }

        val tools = mutableListOf<CapkidiTool>(
            // Active Android & Media Tools (Steps 3 & 5)
            CreateAlarmTool(appContext),
            CreateTimerTool(appContext),
            CreateReminderTool(appContext),
            OpenAppTool(appContext),
            LaunchCameraTool(appContext),
            FlashlightOnTool(appContext),
            FlashlightOffTool(appContext),
            GetTimeTool(),
            GetCurrentMediaTool(appContext),
            MediaPlayTool(appContext),
            MediaPauseTool(appContext),
            MediaNextTool(appContext),
            MediaPreviousTool(appContext),
            MediaVolumeUpTool(appContext),
            MediaVolumeDownTool(appContext),
            MediaSetVolumeTool(appContext),
            readNotificationsTool,
            analyzeImageTool,
            webSearchTool,
            getWeatherTool
        )

        // Step 6 Real-Time News, Research & Live Query Tools
        if (webSearchProvider != null) {
            tools.add(
                NewsSearchTool(
                    webSearchProvider = webSearchProvider,
                    researchEngine = researchEngine
                )
            )
        }
        if (researchEngine != null) {
            tools.add(ResearchTool(researchEngine = researchEngine))
            tools.add(RealTimeQueryTool(researchEngine = researchEngine))
        }

        // Step 6 Local Memory Tools
        if (memoryEngine != null && memoryExtractor != null) {
            tools.add(
                MemorySaveTool(
                    memoryEngine = memoryEngine,
                    memoryExtractor = memoryExtractor
                )
            )
            tools.add(MemoryUpdateTool(memoryEngine = memoryEngine))
        }
        if (memorySearch != null) {
            tools.add(MemoryQueryTool(memorySearch = memorySearch))
        }

        return ToolRegistry(initialTools = tools)
    }
}
