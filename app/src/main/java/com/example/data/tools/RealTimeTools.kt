package com.example.data.tools

import com.example.core.memory.MemoryRetriever
import com.example.core.realtime.ResearchEngine
import com.example.core.realtime.WeatherProvider
import com.example.core.realtime.WebSearchProvider
import com.example.core.tools.CapkidiPermission
import com.example.core.tools.CapkidiTool
import com.example.core.tools.ToolErrorType
import com.example.core.tools.ToolParameterSpec
import com.example.core.tools.ToolResult

/**
 * Active Step 6 `WEB_SEARCH` tool.
 * Parameters: `query`, `maxResults`, `language`.
 */
class WebSearchTool(
    private val webSearchProvider: WebSearchProvider,
    private val researchEngine: ResearchEngine? = null
) : CapkidiTool {
    override val name: String = "WEB_SEARCH"
    override val description: String =
        "Melakukan pencarian web real-time untuk mendapatkan informasi terkini beserta sumber kutipan (sources)."
    override val requiredPermissions: Set<CapkidiPermission> = emptySet()
    override val parameters: List<ToolParameterSpec> = listOf(
        ToolParameterSpec("query", "string", required = true, description = "Kata kunci pencarian web"),
        ToolParameterSpec("maxResults", "integer", required = false, description = "Jumlah hasil maksimum (1-10)"),
        ToolParameterSpec("language", "string", required = false, description = "Kode bahasa (id / en)")
    )

    override fun validateArguments(arguments: Map<String, Any?>): String? {
        val q = arguments["query"]?.toString()?.trim().orEmpty()
        if (q.isEmpty()) return "Parameter 'query' wajib diisi untuk pencarian web."
        return null
    }

    override suspend fun execute(arguments: Map<String, Any?>): ToolResult {
        val query = arguments["query"]?.toString()?.trim().orEmpty()
        val maxResults = (arguments["maxResults"] as? Number)?.toInt()
            ?: arguments["maxResults"]?.toString()?.toIntOrNull()
            ?: 5
        val language = arguments["language"]?.toString()?.trim()?.ifEmpty { "id" } ?: "id"

        val response = webSearchProvider.searchWeb(
            query = query,
            maxResults = maxResults.coerceIn(1, 10),
            language = language
        )

        if (!response.success) {
            return ToolResult(
                success = false,
                toolName = name,
                data = mapOf("query" to query, "provider" to response.providerName),
                userMessage = response.errorMessage ?: "Pencarian web gagal.",
                error = response.errorType ?: ToolErrorType.SEARCH_FAILED
            )
        }

        val cleanedResults = researchEngine?.filterAndDeduplicateResults(
            query = query,
            rawResults = response.results,
            maxResults = maxResults
        ) ?: response.results

        val citations = cleanedResults.mapNotNull { it.toCitation() }
        val summaryBullets = cleanedResults.take(3).joinToString("\n") { item ->
            val pub = item.publishedAt?.let { " [$it]" } ?: ""
            "• ${item.title}$pub (${item.source}): ${item.snippet}"
        }
        val sourcesText = if (citations.isNotEmpty()) {
            "\n\nSources:\n" + citations.take(3).joinToString("\n") { "- ${it.title}: ${it.url}" }
        } else {
            ""
        }

        return ToolResult(
            success = true,
            toolName = name,
            data = mapOf(
                "query" to query,
                "provider" to response.providerName,
                "resultCount" to cleanedResults.size,
                "sources" to citations.map { mapOf("title" to it.title, "url" to it.url, "publishedAt" to (it.publishedAt ?: "")) },
                "latencyMs" to response.latencyMs
            ),
            userMessage = "Hasil pencarian web untuk '$query':\n$summaryBullets$sourcesText"
        )
    }
}

/**
 * Active Step 6 `NEWS_SEARCH` tool.
 * Parameters: `query`, `timeRange`, `maxResults`.
 * Prioritizes newest articles first.
 */
class NewsSearchTool(
    private val webSearchProvider: WebSearchProvider,
    private val researchEngine: ResearchEngine? = null
) : CapkidiTool {
    override val name: String = "NEWS_SEARCH"
    override val description: String =
        "Mencari berita terbaru secara real-time berdasarkan topik dan rentang waktu dengan prioritas berita paling baru."
    override val requiredPermissions: Set<CapkidiPermission> = emptySet()
    override val parameters: List<ToolParameterSpec> = listOf(
        ToolParameterSpec("query", "string", required = true, description = "Topik berita (contoh: AI, OpenAI, Ekonomi)"),
        ToolParameterSpec("timeRange", "string", required = false, description = "Rentang waktu (today, recent, week)"),
        ToolParameterSpec("maxResults", "integer", required = false, description = "Jumlah berita maksimum (1-10)")
    )

    override fun validateArguments(arguments: Map<String, Any?>): String? {
        val q = arguments["query"]?.toString()?.trim().orEmpty()
        if (q.isEmpty()) return "Parameter 'query' wajib diisi untuk pencarian berita."
        return null
    }

    override suspend fun execute(arguments: Map<String, Any?>): ToolResult {
        val query = arguments["query"]?.toString()?.trim().orEmpty()
        val timeRange = arguments["timeRange"]?.toString()?.trim()?.ifEmpty { "recent" } ?: "recent"
        val maxResults = (arguments["maxResults"] as? Number)?.toInt()
            ?: arguments["maxResults"]?.toString()?.toIntOrNull()
            ?: 5

        val response = webSearchProvider.searchNews(
            query = query,
            timeRange = timeRange,
            maxResults = maxResults.coerceIn(1, 10)
        )

        if (!response.success) {
            return ToolResult(
                success = false,
                toolName = name,
                data = mapOf("query" to query, "provider" to response.providerName),
                userMessage = response.errorMessage ?: "Gagal mengambil berita terbaru.",
                error = response.errorType ?: ToolErrorType.SEARCH_FAILED
            )
        }

        val deduplicated = researchEngine?.filterAndDeduplicateResults(
            query = query,
            rawResults = response.results,
            maxResults = maxResults
        ) ?: response.results

        val citations = deduplicated.mapNotNull { it.toCitation() }
        val headlines = deduplicated.take(3).joinToString("\n") { item ->
            val dateBadge = item.publishedAt?.let { " ($it)" } ?: ""
            "• ${item.title}$dateBadge — ${item.source}"
        }
        val sourcesBlock = if (citations.isNotEmpty()) {
            "\n\nSources:\n" + citations.take(3).joinToString("\n") { c ->
                val pub = c.publishedAt?.let { " ($it)" } ?: ""
                "- ${c.title}$pub: ${c.url}"
            }
        } else {
            ""
        }

        return ToolResult(
            success = true,
            toolName = name,
            data = mapOf(
                "query" to query,
                "timeRange" to timeRange,
                "provider" to response.providerName,
                "resultCount" to deduplicated.size,
                "sources" to citations.map { mapOf("title" to it.title, "url" to it.url, "publishedAt" to (it.publishedAt ?: "")) },
                "latencyMs" to response.latencyMs
            ),
            userMessage = "Berita terbaru tentang '$query':\n$headlines$sourcesBlock"
        )
    }
}

/**
 * Active Step 6 `GET_WEATHER` tool.
 * Parameter: `location`.
 *
 * Combines Real-Time Weather API + Local Memory (`MemoryRetriever.findUserLocation()`):
 * - If user says "Cuaca Jakarta sekarang?" -> uses "Jakarta".
 * - If user says "Cuaca sekarang?" or "Cuaca di kota gue sekarang gimana?" and location argument is blank ->
 *   looks up user's saved location from Local Memory (e.g. when user previously said "Gue tinggal di Jakarta").
 * - If still unknown -> returns `ToolErrorType.LOCATION_UNAVAILABLE` asking user for their city.
 * - Never fabricates weather data.
 */
class GetWeatherTool(
    private val weatherProvider: WeatherProvider,
    private val memoryRetriever: MemoryRetriever? = null
) : CapkidiTool {
    override val name: String = "GET_WEATHER"
    override val description: String =
        "Mengambil informasi cuaca real-time (suhu, kondisi, kelembapan, angin, prakiraan) untuk kota tertentu."
    override val requiredPermissions: Set<CapkidiPermission> = emptySet()
    override val parameters: List<ToolParameterSpec> = listOf(
        ToolParameterSpec("location", "string", required = false, description = "Nama kota atau lokasi (contoh: Jakarta, Bandung)")
    )

    override suspend fun execute(arguments: Map<String, Any?>): ToolResult {
        val rawLocation = arguments["location"]?.toString()?.trim().orEmpty()
        val effectiveLocation = if (
            rawLocation.isEmpty() ||
            rawLocation.equals("Lokasi Saat Ini", ignoreCase = true) ||
            rawLocation.contains("kota gue", ignoreCase = true) ||
            rawLocation.contains("kota gua", ignoreCase = true) ||
            rawLocation.contains("kota saya", ignoreCase = true)
        ) {
            memoryRetriever?.findUserLocation().orEmpty()
        } else {
            rawLocation
        }

        if (effectiveLocation.isBlank()) {
            return ToolResult(
                success = false,
                toolName = name,
                userMessage = "Lokasi belum diketahui. Sebutkan nama kota (contoh: 'Cuaca Jakarta sekarang?') atau beri tahu kota tempat tinggalmu.",
                error = ToolErrorType.LOCATION_UNAVAILABLE
            )
        }

        val report = weatherProvider.getCurrentWeather(effectiveLocation)
        return if (report.success) {
            val forecastPart = report.forecastSummary?.let { " $it." } ?: ""
            ToolResult(
                success = true,
                toolName = name,
                data = mapOf(
                    "location" to report.location,
                    "temperatureCelsius" to report.temperatureCelsius,
                    "condition" to report.condition,
                    "humidityPercent" to report.humidityPercent,
                    "windSpeedKmh" to report.windSpeedKmh,
                    "forecast" to (report.forecastSummary ?: ""),
                    "provider" to report.providerName,
                    "observedAt" to report.observedAt,
                    "latencyMs" to report.latencyMs
                ),
                userMessage = "Cuaca di ${report.location} saat ini: ${report.condition}, suhu ${report.temperatureCelsius}°C, kelembapan ${report.humidityPercent}%, kecepatan angin ${report.windSpeedKmh} km/jam.$forecastPart"
            )
        } else {
            ToolResult(
                success = false,
                toolName = name,
                data = mapOf("location" to effectiveLocation, "provider" to report.providerName),
                userMessage = report.errorMessage ?: "Gagal mengambil data cuaca untuk $effectiveLocation.",
                error = report.errorType ?: ToolErrorType.WEATHER_FAILED
            )
        }
    }
}

/**
 * Active Step 6 `RESEARCH` tool backed by [ResearchEngine].
 */
class ResearchTool(
    private val researchEngine: ResearchEngine
) : CapkidiTool {
    override val name: String = "RESEARCH"
    override val description: String =
        "Melakukan riset web multi-sumber, mengekstrak informasi relevan, merangkum dengan AI (RESEARCH/SUMMARY), dan menyertakan daftar Sources."
    override val requiredPermissions: Set<CapkidiPermission> = emptySet()
    override val parameters: List<ToolParameterSpec> = listOf(
        ToolParameterSpec("query", "string", required = true, description = "Pertanyaan atau topik riset")
    )

    override fun validateArguments(arguments: Map<String, Any?>): String? {
        val q = arguments["query"]?.toString()?.trim().orEmpty()
        if (q.isEmpty()) return "Parameter 'query' wajib diisi untuk riset."
        return null
    }

    override suspend fun execute(arguments: Map<String, Any?>): ToolResult {
        val query = arguments["query"]?.toString()?.trim().orEmpty()
        val report = researchEngine.conductResearch(query = query)

        return if (report.success) {
            ToolResult(
                success = true,
                toolName = name,
                data = mapOf(
                    "query" to report.query,
                    "provider" to report.searchProvider,
                    "aiProvider" to (report.aiProviderUsed ?: "Local Synthesis"),
                    "aiModel" to (report.aiModelUsed ?: "-"),
                    "sourceCount" to report.sources.size,
                    "sources" to report.sources.map {
                        mapOf("title" to it.title, "url" to it.url, "publishedAt" to (it.publishedAt ?: ""))
                    },
                    "latencyMs" to report.latencyMs
                ),
                userMessage = report.summaryText
            )
        } else {
            ToolResult(
                success = false,
                toolName = name,
                data = mapOf("query" to query, "provider" to report.searchProvider),
                userMessage = report.errorMessage ?: "Gagal menjalankan riset.",
                error = report.errorType ?: ToolErrorType.RESEARCH_FAILED
            )
        }
    }
}

/**
 * Active Step 6 `REAL_TIME_QUERY` tool for market data, live prices, and current events.
 */
class RealTimeQueryTool(
    private val researchEngine: ResearchEngine
) : CapkidiTool {
    override val name: String = "REAL_TIME_QUERY"
    override val description: String =
        "Menangani pertanyaan informasi live/terkini seperti harga pasar, kripto, kurs, atau kejadian hari ini."
    override val requiredPermissions: Set<CapkidiPermission> = emptySet()
    override val parameters: List<ToolParameterSpec> = listOf(
        ToolParameterSpec("query", "string", required = true, description = "Pertanyaan data real-time"),
        ToolParameterSpec("domain", "string", required = false, description = "Domain (market, price, current_events)")
    )

    override suspend fun execute(arguments: Map<String, Any?>): ToolResult {
        val query = arguments["query"]?.toString()?.trim().orEmpty()
        if (query.isEmpty()) {
            return ToolResult(
                success = false,
                toolName = name,
                userMessage = "Parameter 'query' tidak boleh kosong.",
                error = ToolErrorType.INVALID_ARGUMENT
            )
        }
        val report = researchEngine.conductResearch(
            query = query,
            maxSources = 4,
            preferNews = true
        )
        return if (report.success) {
            ToolResult(
                success = true,
                toolName = name,
                data = mapOf(
                    "query" to query,
                    "provider" to report.searchProvider,
                    "sources" to report.sources.map {
                        mapOf("title" to it.title, "url" to it.url, "publishedAt" to (it.publishedAt ?: ""))
                    },
                    "latencyMs" to report.latencyMs
                ),
                userMessage = report.summaryText
            )
        } else {
            ToolResult(
                success = false,
                toolName = name,
                userMessage = report.errorMessage ?: "Data real-time tidak dapat diambil saat ini.",
                error = report.errorType ?: ToolErrorType.SEARCH_FAILED
            )
        }
    }
}
