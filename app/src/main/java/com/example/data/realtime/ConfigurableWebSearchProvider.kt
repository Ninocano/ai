package com.example.data.realtime

import com.example.core.realtime.NetworkConnectivityChecker
import com.example.core.realtime.WebSearchProvider
import com.example.core.realtime.WebSearchResponse
import com.example.core.realtime.WebSearchResultItem
import com.example.core.tools.ToolErrorType
import com.example.data.security.SecureApiKeyStorage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.StringReader
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Configurable multi-source [WebSearchProvider] for CAPKIDI (STEPS 6 & 7).
 *
 * Capabilities:
 * 1. Custom Search REST API (if user configures a custom search URL / key in [SecureApiKeyStorage]
 *    under alias [SEARCH_API_KEY_ALIAS] — never hardcoded).
 * 2. Real-Time News Search via Google News RSS feed (`https://news.google.com/rss/search`),
 *    extracting real article titles, publisher sources, real URLs, and `pubDate` timestamps
 *    sorted by newest first.
 * 3. General Web Search via Wikipedia OpenSearch / REST Summary API + Google News RSS
 *    so real-time queries work out-of-the-box without fabricated data or fake URLs.
 */
class ConfigurableWebSearchProvider(
    private val networkChecker: NetworkConnectivityChecker,
    private val secureApiKeyStorage: SecureApiKeyStorage? = null,
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()
) : WebSearchProvider {

    companion object {
        const val SEARCH_API_KEY_ALIAS = "provider_key_web_search"
        const val DEFAULT_GOOGLE_NEWS_RSS_URL = "https://news.google.com/rss/search"
        const val DEFAULT_WIKIPEDIA_API_URL = "https://id.wikipedia.org/w/api.php"
    }

    @Volatile
    var customSearchEndpointUrl: String = ""

    @Volatile
    var webAccessEnabled: Boolean = true

    @Volatile
    var newsSearchEnabled: Boolean = true

    override val providerName: String
        get() = if (customSearchEndpointUrl.isNotBlank()) {
            "Custom Search API"
        } else {
            "Capkidi Live Web & News Feed"
        }

    override suspend fun searchWeb(
        query: String,
        maxResults: Int,
        language: String
    ): WebSearchResponse = withContext(Dispatchers.IO) {
        val startMs = System.currentTimeMillis()
        val cleanQuery = query.trim()

        if (cleanQuery.isEmpty()) {
            return@withContext WebSearchResponse(
                success = false,
                query = query,
                providerName = providerName,
                errorType = ToolErrorType.INVALID_ARGUMENT,
                errorMessage = "Kata kunci pencarian web tidak boleh kosong."
            )
        }

        if (!webAccessEnabled) {
            return@withContext WebSearchResponse(
                success = false,
                query = cleanQuery,
                providerName = providerName,
                errorType = ToolErrorType.SEARCH_FAILED,
                errorMessage = "Fitur Web Access sedang dinonaktifkan di Settings."
            )
        }

        if (!networkChecker.isOnline()) {
            return@withContext WebSearchResponse(
                success = false,
                query = cleanQuery,
                providerName = providerName,
                errorType = ToolErrorType.NETWORK_ERROR,
                errorMessage = NetworkConnectivityChecker.OFFLINE_USER_MESSAGE
            )
        }

        return@withContext try {
            val combinedResults = mutableListOf<WebSearchResultItem>()

            // 1. If custom search endpoint is configured, query it first
            if (customSearchEndpointUrl.isNotBlank()) {
                val apiKey = secureApiKeyStorage?.getApiKey(SEARCH_API_KEY_ALIAS).orEmpty()
                combinedResults.addAll(
                    fetchFromCustomSearchEndpoint(
                        endpoint = customSearchEndpointUrl,
                        query = cleanQuery,
                        apiKey = apiKey,
                        maxResults = maxResults
                    )
                )
            }

            // 2. Query live news feed & encyclopedia search for verified real URLs
            if (combinedResults.size < maxResults) {
                combinedResults.addAll(
                    fetchGoogleNewsRss(
                        query = cleanQuery,
                        language = language,
                        maxResults = maxResults
                    )
                )
            }

            if (combinedResults.size < maxResults) {
                combinedResults.addAll(
                    fetchWikipediaSearch(
                        query = cleanQuery,
                        language = language,
                        maxResults = (maxResults - combinedResults.size).coerceAtLeast(2)
                    )
                )
            }

            val deduplicated = combinedResults
                .distinctBy { it.url.trim().lowercase() }
                .take(maxResults.coerceIn(1, 10))

            val elapsed = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)

            if (deduplicated.isEmpty()) {
                WebSearchResponse(
                    success = false,
                    query = cleanQuery,
                    providerName = providerName,
                    latencyMs = elapsed,
                    errorType = ToolErrorType.NO_SEARCH_RESULTS,
                    errorMessage = "Tidak ditemukan hasil pencarian web untuk '$cleanQuery'."
                )
            } else {
                WebSearchResponse(
                    success = true,
                    query = cleanQuery,
                    providerName = providerName,
                    results = deduplicated,
                    citations = deduplicated.mapNotNull { it.toCitation() },
                    latencyMs = elapsed
                )
            }
        } catch (e: Exception) {
            val elapsed = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
            WebSearchResponse(
                success = false,
                query = cleanQuery,
                providerName = providerName,
                latencyMs = elapsed,
                errorType = ToolErrorType.SEARCH_FAILED,
                errorMessage = "Gagal melakukan pencarian web: ${e.message ?: "kesalahan jaringan"}"
            )
        }
    }

    override suspend fun searchNews(
        query: String,
        timeRange: String,
        maxResults: Int,
        language: String
    ): WebSearchResponse = withContext(Dispatchers.IO) {
        val startMs = System.currentTimeMillis()
        val cleanQuery = query.trim()

        if (cleanQuery.isEmpty()) {
            return@withContext WebSearchResponse(
                success = false,
                query = query,
                providerName = providerName,
                errorType = ToolErrorType.INVALID_ARGUMENT,
                errorMessage = "Topik berita tidak boleh kosong."
            )
        }

        if (!webAccessEnabled || !newsSearchEnabled) {
            return@withContext WebSearchResponse(
                success = false,
                query = cleanQuery,
                providerName = providerName,
                errorType = ToolErrorType.SEARCH_FAILED,
                errorMessage = "Fitur News Search atau Web Access sedang dinonaktifkan di Settings."
            )
        }

        if (!networkChecker.isOnline()) {
            return@withContext WebSearchResponse(
                success = false,
                query = cleanQuery,
                providerName = providerName,
                errorType = ToolErrorType.NETWORK_ERROR,
                errorMessage = NetworkConnectivityChecker.OFFLINE_USER_MESSAGE
            )
        }

        return@withContext try {
            val timeHint = when (timeRange.lowercase()) {
                "today", "hari ini", "1d" -> " when:1d"
                "week", "minggu ini", "7d" -> " when:7d"
                else -> " when:3d"
            }
            val effectiveQuery = "$cleanQuery$timeHint"
            var articles = fetchGoogleNewsRss(
                query = effectiveQuery,
                language = language,
                maxResults = maxResults + 3
            )
            if (articles.isEmpty()) {
                articles = fetchGoogleNewsRss(
                    query = cleanQuery,
                    language = language,
                    maxResults = maxResults + 3
                )
            }

            // Sort newest first so user gets latest news
            val sortedNewest = articles
                .distinctBy { it.url.trim().lowercase() }
                .sortedByDescending { it.publishedEpochMs ?: 0L }
                .take(maxResults.coerceIn(1, 10))

            val elapsed = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)

            if (sortedNewest.isEmpty()) {
                WebSearchResponse(
                    success = false,
                    query = cleanQuery,
                    providerName = "Google News Live RSS",
                    latencyMs = elapsed,
                    errorType = ToolErrorType.NO_SEARCH_RESULTS,
                    errorMessage = "Tidak ditemukan berita terbaru untuk '$cleanQuery'."
                )
            } else {
                WebSearchResponse(
                    success = true,
                    query = cleanQuery,
                    providerName = "Google News Live RSS",
                    results = sortedNewest,
                    citations = sortedNewest.mapNotNull { it.toCitation() },
                    latencyMs = elapsed
                )
            }
        } catch (e: Exception) {
            val elapsed = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
            WebSearchResponse(
                success = false,
                query = cleanQuery,
                providerName = "Google News Live RSS",
                latencyMs = elapsed,
                errorType = ToolErrorType.SEARCH_FAILED,
                errorMessage = "Gagal mengambil berita terbaru: ${e.message ?: "kesalahan jaringan"}"
            )
        }
    }

    private fun fetchGoogleNewsRss(
        query: String,
        language: String,
        maxResults: Int
    ): List<WebSearchResultItem> {
        val isId = language.lowercase().startsWith("id")
        val hl = if (isId) "id" else "en-US"
        val gl = if (isId) "ID" else "US"
        val ceid = if (isId) "ID:id" else "US:en"

        val url = DEFAULT_GOOGLE_NEWS_RSS_URL.toHttpUrlOrNull()
            ?.newBuilder()
            ?.addQueryParameter("q", query)
            ?.addQueryParameter("hl", hl)
            ?.addQueryParameter("gl", gl)
            ?.addQueryParameter("ceid", ceid)
            ?.build()
            ?: return emptyList()

        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "CapkidiAndroidAssistant/1.0")
            .get()
            .build()

        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return emptyList()
            val xmlBody = response.body?.string().orEmpty()
            if (xmlBody.isBlank()) return emptyList()
            return parseRssItems(xmlBody, maxResults)
        }
    }

    internal fun parseRssItems(xmlContent: String, maxResults: Int): List<WebSearchResultItem> {
        val results = mutableListOf<WebSearchResultItem>()
        return try {
            val factory = XmlPullParserFactory.newInstance()
            factory.isNamespaceAware = false
            val parser = factory.newPullParser()
            parser.setInput(StringReader(xmlContent))

            var insideItem = false
            var title = ""
            var link = ""
            var pubDate = ""
            var source = "News"
            var description = ""

            var eventType = parser.eventType
            while (eventType != XmlPullParser.END_DOCUMENT && results.size < maxResults) {
                when (eventType) {
                    XmlPullParser.START_TAG -> {
                        val tag = parser.name.lowercase()
                        if (tag == "item") {
                            insideItem = true
                            title = ""
                            link = ""
                            pubDate = ""
                            source = "Google News"
                            description = ""
                        } else if (insideItem) {
                            when (tag) {
                                "title" -> title = parser.nextText().trim()
                                "link" -> link = parser.nextText().trim()
                                "pubdate" -> pubDate = parser.nextText().trim()
                                "source" -> source = parser.nextText().trim().ifBlank { "Google News" }
                                "description" -> description = stripHtmlTags(parser.nextText())
                            }
                        }
                    }

                    XmlPullParser.END_TAG -> {
                        if (parser.name.equals("item", ignoreCase = true) && insideItem) {
                            insideItem = false
                            if (title.isNotBlank() && link.startsWith("http")) {
                                val cleanSnippet = description.ifBlank { title }
                                results.add(
                                    WebSearchResultItem(
                                        title = title,
                                        url = link,
                                        snippet = cleanSnippet,
                                        source = source,
                                        publishedAt = pubDate.takeIf { it.isNotBlank() },
                                        publishedEpochMs = parseRfc822Date(pubDate)
                                    )
                                )
                            }
                        }
                    }
                }
                eventType = parser.next()
            }
            results
        } catch (_: Exception) {
            results
        }
    }

    private fun fetchWikipediaSearch(
        query: String,
        language: String,
        maxResults: Int
    ): List<WebSearchResultItem> {
        val baseUrl = if (language.lowercase().startsWith("en")) {
            "https://en.wikipedia.org/w/api.php"
        } else {
            DEFAULT_WIKIPEDIA_API_URL
        }
        val url = baseUrl.toHttpUrlOrNull()
            ?.newBuilder()
            ?.addQueryParameter("action", "query")
            ?.addQueryParameter("list", "search")
            ?.addQueryParameter("srsearch", query)
            ?.addQueryParameter("srlimit", maxResults.toString())
            ?.addQueryParameter("format", "json")
            ?.build()
            ?: return emptyList()

        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "CapkidiAndroidAssistant/1.0")
            .get()
            .build()

        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return emptyList()
            val body = response.body?.string().orEmpty()
            if (body.isBlank()) return emptyList()

            val root = JSONObject(body)
            val searchArr = root.optJSONObject("query")?.optJSONArray("search") ?: return emptyList()
            val items = mutableListOf<WebSearchResultItem>()
            val wikiHost = if (language.lowercase().startsWith("en")) "https://en.wikipedia.org/wiki/" else "https://id.wikipedia.org/wiki/"

            for (i in 0 until searchArr.length()) {
                val obj = searchArr.optJSONObject(i) ?: continue
                val title = obj.optString("title").trim()
                val snippet = stripHtmlTags(obj.optString("snippet"))
                val timestamp = obj.optString("timestamp")
                if (title.isNotEmpty()) {
                    val articleUrl = wikiHost + title.replace(" ", "_")
                    items.add(
                        WebSearchResultItem(
                            title = title,
                            url = articleUrl,
                            snippet = snippet.ifBlank { title },
                            source = "Wikipedia",
                            publishedAt = timestamp.takeIf { it.isNotBlank() }
                        )
                    )
                }
            }
            return items
        }
    }

    private fun fetchFromCustomSearchEndpoint(
        endpoint: String,
        query: String,
        apiKey: String,
        maxResults: Int
    ): List<WebSearchResultItem> {
        val url = endpoint.toHttpUrlOrNull()
            ?.newBuilder()
            ?.addQueryParameter("q", query)
            ?.addQueryParameter("limit", maxResults.toString())
            ?.build()
            ?: return emptyList()

        val reqBuilder = Request.Builder()
            .url(url)
            .header("User-Agent", "CapkidiAndroidAssistant/1.0")
            .get()
        if (apiKey.isNotBlank()) {
            reqBuilder.header("Authorization", "Bearer $apiKey")
        }

        httpClient.newCall(reqBuilder.build()).execute().use { response ->
            if (!response.isSuccessful) return emptyList()
            val raw = response.body?.string().orEmpty()
            if (raw.isBlank()) return emptyList()
            val root = JSONObject(raw)
            val arr = root.optJSONArray("results") ?: root.optJSONArray("items") ?: return emptyList()
            val list = mutableListOf<WebSearchResultItem>()
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                val title = item.optString("title").trim()
                val link = item.optString("url", item.optString("link")).trim()
                val snippet = item.optString("snippet", item.optString("description")).trim()
                val source = item.optString("source", "Custom Search").trim()
                val pub = item.optString("publishedAt", "").takeIf { it.isNotBlank() }
                if (title.isNotEmpty() && link.startsWith("http")) {
                    list.add(
                        WebSearchResultItem(
                            title = title,
                            url = link,
                            snippet = snippet,
                            source = source,
                            publishedAt = pub
                        )
                    )
                }
            }
            return list
        }
    }

    private fun stripHtmlTags(raw: String): String {
        return raw
            .replace(Regex("<[^>]*>"), " ")
            .replace("&quot;", "\"")
            .replace("&amp;", "&")
            .replace("&#39;", "'")
            .replace("&nbsp;", " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun parseRfc822Date(rawDate: String): Long? {
        if (rawDate.isBlank()) return null
        return try {
            val fmt = SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss zzz", Locale.US)
            fmt.parse(rawDate)?.time
        } catch (_: Exception) {
            null
        }
    }
}
