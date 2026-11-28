package com.example.core.realtime

/**
 * Provider abstraction for Web Search and News Search (STEP 6).
 *
 * Allows swapping search backends (Custom Search REST API, Google News RSS, DuckDuckGo/Wikipedia,
 * or OpenAI/OpenRouter compatible search endpoints) without locking the architecture to one API.
 */
interface WebSearchProvider {
    val providerName: String

    suspend fun searchWeb(
        query: String,
        maxResults: Int = 5,
        language: String = "id"
    ): WebSearchResponse

    suspend fun searchNews(
        query: String,
        timeRange: String = "recent",
        maxResults: Int = 5,
        language: String = "id"
    ): WebSearchResponse
}

/**
 * Provider abstraction for Real-Time Weather (`GET_WEATHER`) (STEP 6).
 */
interface WeatherProvider {
    val providerName: String

    suspend fun getCurrentWeather(location: String): WeatherReport
}
