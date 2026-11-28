package com.example.core.realtime

import com.example.core.tools.ToolErrorType

/**
 * Distinguishes whether a query can be answered from static model knowledge
 * vs requiring live real-time information from the web/APIs (STEP 6).
 */
enum class InformationNeedType {
    STATIC_KNOWLEDGE,
    REAL_TIME_INFORMATION
}

/**
 * Sub-domains of real-time queries.
 */
enum class RealTimeDomain {
    GENERAL_WEB,
    NEWS,
    WEATHER,
    MARKET_PRICE,
    CURRENT_EVENT,
    RESEARCH
}

/**
 * Verified source citation attached to web/news/research responses (STEP 6).
 *
 * Honesty Rule:
 * NEVER populate [url] with a fabricated URL. Only include citations whose [url]
 * came directly from the search/news provider.
 */
data class WebSourceCitation(
    val title: String,
    val url: String,
    val publishedAt: String? = null,
    val sourceName: String = ""
)

/**
 * Single search or news result returned by a [WebSearchProvider].
 */
data class WebSearchResultItem(
    val title: String,
    val url: String,
    val snippet: String,
    val source: String,
    val publishedAt: String? = null,
    val publishedEpochMs: Long? = null
) {
    fun toCitation(): WebSourceCitation? {
        val cleanUrl = url.trim()
        if (!cleanUrl.startsWith("http://") && !cleanUrl.startsWith("https://")) {
            return null
        }
        return WebSourceCitation(
            title = title.trim().ifBlank { source },
            url = cleanUrl,
            publishedAt = publishedAt?.takeIf { it.isNotBlank() },
            sourceName = source
        )
    }
}

/**
 * Unified response from [WebSearchProvider] for `WEB_SEARCH`, `NEWS_SEARCH`, or `REAL_TIME_QUERY`.
 */
data class WebSearchResponse(
    val success: Boolean,
    val query: String,
    val providerName: String,
    val results: List<WebSearchResultItem> = emptyList(),
    val citations: List<WebSourceCitation> = emptyList(),
    val latencyMs: Long = 0L,
    val errorType: ToolErrorType? = null,
    val errorMessage: String? = null
)

/**
 * Real-time weather report returned by [WeatherProvider] (`GET_WEATHER`).
 */
data class WeatherReport(
    val success: Boolean,
    val location: String,
    val temperatureCelsius: Double = 0.0,
    val condition: String = "",
    val humidityPercent: Int = 0,
    val windSpeedKmh: Double = 0.0,
    val forecastSummary: String? = null,
    val providerName: String = "Open-Meteo Real-Time API",
    val observedAt: String = "",
    val latencyMs: Long = 0L,
    val errorType: ToolErrorType? = null,
    val errorMessage: String? = null
)

/**
 * Complete multi-source research report returned by [ResearchEngine] (`RESEARCH`).
 */
data class ResearchReport(
    val success: Boolean,
    val query: String,
    val summaryText: String,
    val results: List<WebSearchResultItem> = emptyList(),
    val sources: List<WebSourceCitation> = emptyList(),
    val searchProvider: String = "",
    val aiProviderUsed: String? = null,
    val aiModelUsed: String? = null,
    val latencyMs: Long = 0L,
    val errorType: ToolErrorType? = null,
    val errorMessage: String? = null
)
