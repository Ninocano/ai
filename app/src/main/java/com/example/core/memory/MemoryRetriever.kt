package com.example.core.memory

import kotlin.math.max

/**
 * Retrieves only the most relevant active memories for a given request (STEP 6).
 *
 * Ranking criteria:
 * - current query overlap
 * - task / context alignment
 * - importance (1..10)
 * - recency (`updatedAt`)
 *
 * Never dumps the entire memory database into an AI request.
 */
class MemoryRetriever(
    private val memoryEngine: MemoryEngine
) {
    suspend fun retrieveRelevantMemories(
        currentQuery: String,
        taskHint: String = "",
        maxItems: Int = 5
    ): List<MemoryItem> {
        if (!memoryEngine.allowMemoryContext.value) {
            return emptyList()
        }

        val now = System.currentTimeMillis()
        val allActive = memoryEngine.retrieveAllActive(now)
        if (allActive.isEmpty()) return emptyList()

        val combinedQuery = "$currentQuery $taskHint".trim().lowercase()
        val queryTokens = combinedQuery
            .split(Regex("[^a-z0-9]+"))
            .filter { it.length >= 3 }
            .toSet()

        val scored = allActive.map { item ->
            val text = "${item.key} ${item.value}".lowercase()
            val tokenOverlap = queryTokens.count { token -> text.contains(token) }

            // User preferences (e.g. "suka jawaban singkat") apply broadly to assistant responses
            val preferenceBonus = if (item.type == MemoryType.USER_PREFERENCE) 4 else 0

            // Location fact bonus when query mentions cuaca / kota / lokasi / di sini
            val isLocationQuery = combinedQuery.contains("cuaca") ||
                combinedQuery.contains("kota") ||
                combinedQuery.contains("lokasi") ||
                combinedQuery.contains("tinggal")
            val locationBonus = if (isLocationQuery && item.key.equals("location", ignoreCase = true)) {
                12
            } else {
                0
            }

            // Recency score (0..3 points based on age within last 7 days)
            val ageHours = max(0L, (now - item.updatedAt) / (1000L * 60L * 60L))
            val recencyBonus = when {
                ageHours <= 1L -> 3
                ageHours <= 24L -> 2
                ageHours <= 168L -> 1
                else -> 0
            }

            val totalScore = (tokenOverlap * 5) + item.importance + preferenceBonus + locationBonus + recencyBonus
            val isRelevant = tokenOverlap > 0 ||
                item.type == MemoryType.USER_PREFERENCE ||
                locationBonus > 0 ||
                item.importance >= 8

            Triple(item, totalScore, isRelevant)
        }

        return scored
            .filter { (_, _, isRelevant) -> isRelevant }
            .sortedByDescending { (_, score, _) -> score }
            .map { (item, _, _) -> item }
            .take(maxItems)
    }

    /**
     * Looks up the user's saved city/location from Local Memory (e.g. when user previously said
     * "Gue tinggal di Jakarta" and later asks "Cuaca sekarang gimana?" or "Cuaca di kota gue sekarang gimana?").
     */
    suspend fun findUserLocation(): String? {
        if (!memoryEngine.allowMemoryContext.value) return null
        val directLocation = memoryEngine.retrieveByKey("location")
            ?: memoryEngine.retrieveByKey("user_city")
            ?: memoryEngine.retrieveByKey("kota")
        if (directLocation != null && directLocation.value.isNotBlank()) {
            return extractCleanCityName(directLocation.value)
        }

        val allActive = memoryEngine.retrieveAllActive()
        val factWithCity = allActive.firstOrNull { item ->
            item.key.contains("location", ignoreCase = true) ||
                item.key.contains("kota", ignoreCase = true) ||
                item.value.contains("tinggal di ", ignoreCase = true)
        } ?: return null

        return extractCleanCityName(factWithCity.value)
    }

    private fun extractCleanCityName(rawValue: String): String {
        val match = Regex("tinggal\\s+di\\s+([A-Za-z ]{2,30})", RegexOption.IGNORE_CASE).find(rawValue)
        if (match != null) {
            return match.groupValues[1].trim()
        }
        return rawValue.trim()
    }
}
