package com.example.core.memory

import com.example.core.tools.ToolErrorType

/**
 * Searches on-device [MemoryEngine] for user facts, preferences, tasks, and context (STEP 6).
 *
 * Never exposes API keys or credentials.
 */
class MemorySearch(
    private val memoryEngine: MemoryEngine
) {
    suspend fun search(
        query: String = "",
        filterType: MemoryType? = null,
        maxResults: Int = 10
    ): MemoryOperationOutcome {
        val activeItems = memoryEngine.retrieveAllActive()
            .filter { filterType == null || it.type == filterType }

        if (activeItems.isEmpty()) {
            return MemoryOperationOutcome(
                success = false,
                items = emptyList(),
                userMessage = "Belum ada informasi yang tersimpan di Memory lokal Capkidi.",
                errorType = ToolErrorType.MEMORY_NOT_FOUND
            )
        }

        val cleanQuery = query.trim().lowercase()
        val isGeneralRecallQuery = cleanQuery.isEmpty() ||
            cleanQuery.contains("ingat apa") ||
            cleanQuery.contains("apa yang lu ingat") ||
            cleanQuery.contains("apa yang kamu ingat") ||
            cleanQuery.contains("tentang gue") ||
            cleanQuery.contains("tentang gua") ||
            cleanQuery.contains("tentang saya") ||
            cleanQuery.contains("tentang aku") ||
            cleanQuery == "semua" ||
            cleanQuery == "all"

        val matched = if (isGeneralRecallQuery) {
            activeItems.sortedWith(
                compareByDescending<MemoryItem> { it.importance }.thenByDescending { it.updatedAt }
            ).take(maxResults)
        } else {
            val tokens = cleanQuery
                .split(Regex("[^a-z0-9]+"))
                .filter { it.length >= 2 && it !in STOP_WORDS }

            activeItems
                .map { item ->
                    val haystack = "${item.key} ${item.value} ${item.type.displayName}".lowercase()
                    val directMatch = haystack.contains(cleanQuery)
                    val tokenHits = tokens.count { token -> haystack.contains(token) }
                    val score = (if (directMatch) 10 else 0) + (tokenHits * 3) + item.importance
                    item to score
                }
                .filter { (_, score) -> score > activeItems.first().importance || tokens.isEmpty() }
                .sortedByDescending { (_, score) -> score }
                .map { (item, _) -> item }
                .ifEmpty {
                    // If user asked a specific memory question and tokens didn't hit, check substring
                    activeItems.filter {
                        it.key.lowercase().contains(cleanQuery) ||
                            it.value.lowercase().contains(cleanQuery)
                    }
                }
                .take(maxResults)
        }

        if (matched.isEmpty()) {
            return MemoryOperationOutcome(
                success = false,
                items = emptyList(),
                userMessage = "Belum ada memory yang cocok dengan pencarian '$query'.",
                errorType = ToolErrorType.MEMORY_NOT_FOUND
            )
        }

        val bulletSummary = matched.joinToString("; ") { item ->
            "${item.value} (${item.type.displayName})"
        }
        return MemoryOperationOutcome(
            success = true,
            item = matched.first(),
            items = matched,
            userMessage = "Beberapa hal yang gue ingat tentang lu: $bulletSummary."
        )
    }

    companion object {
        private val STOP_WORDS = setOf(
            "apa", "yang", "lu", "kamu", "ingat", "tentang", "gue", "gua", "aku", "saya",
            "di", "ke", "dari", "dan", "atau", "apakah", "ada", "memory", "memori"
        )
    }
}
