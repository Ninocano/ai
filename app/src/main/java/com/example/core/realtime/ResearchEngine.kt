package com.example.core.realtime

import com.example.core.ai.AICategory
import com.example.core.ai.AIEngine
import com.example.core.ai.AIMessage
import com.example.core.ai.AIRequest
import com.example.core.ai.AIResult
import com.example.core.tools.ToolErrorType

/**
 * Multi-source Web Research & Synthesis Engine for CAPKIDI (STEPS 6 & 7).
 *
 * Flow:
 * User Question
 *   ↓
 * ResearchEngine
 *   ↓
 * WebSearchProvider (searchWeb / searchNews)
 *   ↓
 * Quality Filter (deduplicate URLs/titles, filter irrelevant results, sort by recency)
 *   ↓
 * Extract Information & Verified Source Citations
 *   ↓
 * AIEngine (`AICategory.RESEARCH` -> fallback `AICategory.SUMMARY`)
 *   ↓
 * Final ResearchReport with Sources
 */
class ResearchEngine(
    private val webSearchProvider: WebSearchProvider,
    private val networkChecker: NetworkConnectivityChecker,
    private val aiEngine: AIEngine? = null
) {
    @Volatile
    var researchEnabled: Boolean = true

    @Volatile
    var webAccessEnabled: Boolean = true

    suspend fun conductResearch(
        query: String,
        maxSources: Int = 5,
        preferNews: Boolean = false
    ): ResearchReport {
        val startMs = System.currentTimeMillis()
        val cleanQuery = query.trim()

        if (cleanQuery.isEmpty()) {
            return ResearchReport(
                success = false,
                query = query,
                summaryText = "Topik riset tidak boleh kosong.",
                errorType = ToolErrorType.INVALID_ARGUMENT,
                errorMessage = "Topik riset tidak boleh kosong."
            )
        }

        if (!webAccessEnabled || !researchEnabled) {
            val msg = "Fitur Web Access atau Research sedang dinonaktifkan di Settings."
            return ResearchReport(
                success = false,
                query = cleanQuery,
                summaryText = msg,
                errorType = ToolErrorType.SEARCH_FAILED,
                errorMessage = msg
            )
        }

        if (!networkChecker.isOnline()) {
            val msg = NetworkConnectivityChecker.OFFLINE_USER_MESSAGE
            return ResearchReport(
                success = false,
                query = cleanQuery,
                summaryText = msg,
                errorType = ToolErrorType.NETWORK_ERROR,
                errorMessage = msg
            )
        }

        val searchResponse = if (preferNews) {
            webSearchProvider.searchNews(
                query = cleanQuery,
                timeRange = "recent",
                maxResults = maxSources + 3
            )
        } else {
            webSearchProvider.searchWeb(
                query = cleanQuery,
                maxResults = maxSources + 3
            )
        }

        if (!searchResponse.success) {
            val elapsed = System.currentTimeMillis() - startMs
            val errType = searchResponse.errorType ?: ToolErrorType.RESEARCH_FAILED
            val errMsg = searchResponse.errorMessage
                ?: "Gagal mengumpulkan sumber web untuk topik '$cleanQuery'."
            return ResearchReport(
                success = false,
                query = cleanQuery,
                summaryText = errMsg,
                searchProvider = searchResponse.providerName,
                latencyMs = elapsed,
                errorType = errType,
                errorMessage = errMsg
            )
        }

        val filteredResults = filterAndDeduplicateResults(
            query = cleanQuery,
            rawResults = searchResponse.results,
            maxResults = maxSources
        )

        if (filteredResults.isEmpty()) {
            val elapsed = System.currentTimeMillis() - startMs
            val msg = "Tidak ditemukan sumber web yang relevan dan terverifikasi untuk '$cleanQuery'."
            return ResearchReport(
                success = false,
                query = cleanQuery,
                summaryText = msg,
                searchProvider = searchResponse.providerName,
                latencyMs = elapsed,
                errorType = ToolErrorType.NO_SEARCH_RESULTS,
                errorMessage = msg
            )
        }

        val verifiedCitations = filteredResults.mapNotNull { it.toCitation() }
        val synthesisOutcome = synthesizeFindings(cleanQuery, filteredResults)
        val totalLatency = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)

        return ResearchReport(
            success = true,
            query = cleanQuery,
            summaryText = synthesisOutcome.first,
            results = filteredResults,
            sources = verifiedCitations,
            searchProvider = searchResponse.providerName,
            aiProviderUsed = synthesisOutcome.second,
            aiModelUsed = synthesisOutcome.third,
            latencyMs = totalLatency
        )
    }

    /**
     * Enforces web result quality:
     * 1. Removes duplicate URLs and near-identical titles
     * 2. Filters out empty snippets or clearly irrelevant items
     * 3. Prioritizes recent items (`publishedEpochMs`) and keyword relevance
     */
    fun filterAndDeduplicateResults(
        query: String,
        rawResults: List<WebSearchResultItem>,
        maxResults: Int = 5
    ): List<WebSearchResultItem> {
        val seenUrls = mutableSetOf<String>()
        val seenTitles = mutableSetOf<String>()
        val queryTokens = query.lowercase()
            .split(Regex("[^a-z0-9]+"))
            .filter { it.length >= 2 }

        val unique = rawResults.filter { item ->
            val normalizedUrl = item.url.trim().lowercase().removeSuffix("/")
            val normalizedTitle = item.title.trim().lowercase()
            if (normalizedTitle.isEmpty() && item.snippet.isBlank()) {
                false
            } else {
                val isNewUrl = normalizedUrl.isEmpty() || seenUrls.add(normalizedUrl)
                val isNewTitle = seenTitles.add(normalizedTitle)
                isNewUrl && isNewTitle
            }
        }

        return unique
            .sortedWith(
                compareByDescending<WebSearchResultItem> { item ->
                    val haystack = "${item.title} ${item.snippet}".lowercase()
                    queryTokens.count { token -> haystack.contains(token) }
                }.thenByDescending { item ->
                    item.publishedEpochMs ?: 0L
                }
            )
            .take(maxResults)
    }

    private suspend fun synthesizeFindings(
        query: String,
        results: List<WebSearchResultItem>
    ): Triple<String, String?, String?> {
        val sourcesContext = results.mapIndexed { index, item ->
            val dateNote = item.publishedAt?.let { " ($it)" } ?: ""
            "[Sumber ${index + 1}] ${item.title}$dateNote — ${item.source}\nURL: ${item.url}\nRingkasan: ${item.snippet}"
        }.joinToString("\n\n")

        val engine = aiEngine
        if (engine != null) {
            val prompt = """
                Lakukan riset dan rangkum jawaban untuk pertanyaan berikut HANYA berdasarkan sumber-sumber web terverifikasi di bawah ini.
                Jangan menyatakan informasi sebagai fakta jika sumber tidak mendukungnya, dan jangan mengarang URL.
                
                Pertanyaan: $query
                
                Sumber Web:
                $sourcesContext
                
                Berikan rangkuman yang akurat, objektif, dan ringkas dalam Bahasa Indonesia.
            """.trimIndent()

            // 1. Try AICategory.RESEARCH first
            val researchRequest = AIRequest(
                category = AICategory.RESEARCH,
                messages = listOf(AIMessage(role = "user", content = prompt)),
                temperature = 0.2,
                maxTokens = 450
            )
            var aiResult = engine.execute(researchRequest)

            // 2. Fall back to AICategory.SUMMARY if RESEARCH slot is not configured
            if (aiResult is AIResult.Failure) {
                val summaryRequest = researchRequest.copy(category = AICategory.SUMMARY)
                aiResult = engine.execute(summaryRequest)
            }

            if (aiResult is AIResult.Success && aiResult.response.text.isNotBlank()) {
                val citationsFooter = formatCitationsFooter(results)
                return Triple(
                    "${aiResult.response.text.trim()}\n\n$citationsFooter".trim(),
                    aiResult.response.provider?.displayName,
                    aiResult.response.model
                )
            }
        }

        // Deterministic local synthesis from verified sources when AI provider key is not configured
        val topHighlights = results.take(3).joinToString("\n") { item ->
            val dateBadge = item.publishedAt?.takeIf { it.isNotBlank() }?.let { " [$it]" } ?: ""
            "• ${item.title}$dateBadge (${item.source}): ${item.snippet.ifBlank { "Lihat sumber terkait." }}"
        }
        val citationsFooter = formatCitationsFooter(results)
        val combined = "Hasil riset untuk '$query':\n$topHighlights\n\n$citationsFooter".trim()
        return Triple(combined, null, null)
    }

    private fun formatCitationsFooter(results: List<WebSearchResultItem>): String {
        val citations = results.mapNotNull { it.toCitation() }.take(4)
        if (citations.isEmpty()) return ""
        val lines = citations.joinToString("\n") { c ->
            val pub = c.publishedAt?.let { " ($it)" } ?: ""
            "- ${c.title}$pub: ${c.url}"
        }
        return "Sources:\n$lines"
    }
}
