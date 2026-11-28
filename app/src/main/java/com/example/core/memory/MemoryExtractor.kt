package com.example.core.memory

/**
 * Extracts structured [MemoryItem]s from user input and assistant responses (STEP 6).
 *
 * Strict filtering rules:
 * - NEVER saves small talk ("halo", "makasih", "oke", "apa kabar")
 * - NEVER saves ordinary questions ("jam berapa?", "cuaca jakarta?", "siapa albert einstein?")
 * - NEVER saves temporary information ("pause musik", "nyalakan senter")
 * - NEVER saves passwords, API keys, authentication tokens, or sensitive credentials
 */
class MemoryExtractor(
    private val memoryEngine: MemoryEngine
) {
    data class ExtractedMemoryCandidate(
        val type: MemoryType,
        val key: String,
        val value: String,
        val importance: Int = 7,
        val expiresAt: Long? = null
    )

    /**
     * Evaluates a user statement or conversation turn and returns a candidate [ExtractedMemoryCandidate]
     * if important personal information is detected, or `null` if nothing should be stored.
     */
    fun extractCandidate(
        userInput: String,
        assistantResponse: String = ""
    ): ExtractedMemoryCandidate? {
        val trimmed = userInput.trim()
        if (trimmed.length < 4) return null

        // 1. Block sensitive credentials immediately
        if (MemoryEngine.containsSensitiveCredentials(trimmed)) {
            return null
        }

        val lower = trimmed.lowercase()
        val normalized = lower.trimEnd('.', '!', '?')

        // 2. Ignore questions unless explicitly prefixed with "simpan bahwa" / "ingat bahwa"
        val isExplicitSave = lower.startsWith("simpan bahwa ") ||
            lower.startsWith("ingat bahwa ") ||
            lower.startsWith("tolong ingat ") ||
            lower.startsWith("catat bahwa ") ||
            lower.startsWith("remember that ")

        if (!isExplicitSave && (trimmed.endsWith("?") || isQuestionOrSmallTalkOrCommand(normalized))) {
            return null
        }

        val statement = if (isExplicitSave) {
            trimmed.replace(
                Regex("^(simpan bahwa|ingat bahwa|tolong ingat|catat bahwa|remember that)\\s+", RegexOption.IGNORE_CASE),
                ""
            ).trim().trimEnd('.')
        } else {
            trimmed.trimEnd('.')
        }

        if (statement.isBlank() || MemoryEngine.containsSensitiveCredentials(statement)) {
            return null
        }

        val lowerStmt = statement.lowercase()

        // 3. Detect USER_FACT: Location ("Gue tinggal di Jakarta", "Aku domisili di Bandung")
        val locationMatch = Regex(
            "(?:gue|gua|aku|saya)\\s+(?:tinggal|berdomisili|domisili|asal)\\s+di\\s+([A-Za-z ]{2,30})",
            RegexOption.IGNORE_CASE
        ).find(statement)
        if (locationMatch != null) {
            val city = locationMatch.groupValues[1].trim().replaceFirstChar { it.uppercase() }
            return ExtractedMemoryCandidate(
                type = MemoryType.USER_FACT,
                key = "location",
                value = city,
                importance = 9
            )
        }

        // 4. Detect USER_FACT: Name / Nickname ("Nama panggilan gue adalah Dewa", "Panggil gue Dewa", "Nama gue Dewa")
        val nameMatch = Regex(
            "(?:nama\\s+panggilan\\s+(?:gue|gua|aku|saya|user)\\s+(?:adalah\\s+)?|panggil\\s+(?:gue|gua|aku|saya)\\s+|nama\\s+(?:gue|gua|aku|saya)\\s+(?:adalah\\s+)?)([A-Za-z0-9_ ]{2,25})",
            RegexOption.IGNORE_CASE
        ).find(statement)
        if (nameMatch != null) {
            val nickname = nameMatch.groupValues[1].trim()
            return ExtractedMemoryCandidate(
                type = MemoryType.USER_FACT,
                key = "user_nickname",
                value = "Nama panggilan user adalah $nickname",
                importance = 9
            )
        }

        // 5. Detect USER_PREFERENCE ("gue suka jawaban singkat", "user suka kopi", "lebih suka bahasa santai")
        if (lowerStmt.contains("suka ") ||
            lowerStmt.contains("prefer ") ||
            lowerStmt.contains("lebih senang ") ||
            lowerStmt.contains("jawaban singkat") ||
            lowerStmt.contains("jawaban detail")
        ) {
            val prefKey = when {
                lowerStmt.contains("jawaban") || lowerStmt.contains("bahasa") || lowerStmt.contains("gaya") ->
                    "response_style_preference"
                lowerStmt.contains("kopi") || lowerStmt.contains("teh") || lowerStmt.contains("makan") ->
                    "food_drink_preference"
                else ->
                    "preference_${lowerStmt.replace(Regex("[^a-z0-9]+"), "_").take(20)}"
            }
            val formattedValue = normalizeUserPronoun(statement)
            return ExtractedMemoryCandidate(
                type = MemoryType.USER_PREFERENCE,
                key = prefKey,
                value = formattedValue,
                importance = 8
            )
        }

        // 6. Detect IMPORTANT_CONTEXT ("sedang mengembangkan aplikasi Capkidi", "bekerja sebagai...")
        if (lowerStmt.contains("sedang mengembangkan") ||
            lowerStmt.contains("lagi bangun") ||
            lowerStmt.contains("lagi mengerjakan") ||
            lowerStmt.contains("proyek ") ||
            lowerStmt.contains("project ")
        ) {
            return ExtractedMemoryCandidate(
                type = MemoryType.IMPORTANT_CONTEXT,
                key = "active_project_context",
                value = normalizeUserPronoun(statement),
                importance = 8
            )
        }

        // 7. Detect TASK ("ingin membuat website", "mau bikin aplikasi", "harus menyelesaikan...")
        if (lowerStmt.contains("ingin membuat") ||
            lowerStmt.contains("mau membuat") ||
            lowerStmt.contains("mau bikin") ||
            lowerStmt.contains("rencana ")
        ) {
            val sevenDaysMs = 7L * 24L * 60L * 60L * 1000L
            return ExtractedMemoryCandidate(
                type = MemoryType.TASK,
                key = "task_${lowerStmt.replace(Regex("[^a-z0-9]+"), "_").take(20)}",
                value = normalizeUserPronoun(statement),
                importance = 7,
                expiresAt = System.currentTimeMillis() + sevenDaysMs
            )
        }

        // 8. If explicitly requested via "Simpan bahwa ...", store as USER_FACT or USER_PREFERENCE
        if (isExplicitSave) {
            val inferredType = if (lowerStmt.contains("suka") || lowerStmt.contains("prefer")) {
                MemoryType.USER_PREFERENCE
            } else {
                MemoryType.USER_FACT
            }
            return ExtractedMemoryCandidate(
                type = inferredType,
                key = "mem_${lowerStmt.replace(Regex("[^a-z0-9]+"), "_").take(22)}",
                value = normalizeUserPronoun(statement),
                importance = 7
            )
        }

        return null
    }

    /**
     * Automatically extracts and persists any important memory from a completed conversation turn
     * if Memory is enabled in [MemoryEngine].
     */
    suspend fun extractAndSaveIfImportant(
        userInput: String,
        assistantResponse: String = ""
    ): MemoryItem? {
        if (!memoryEngine.memoryEnabled.value) return null
        val candidate = extractCandidate(userInput, assistantResponse) ?: return null
        val outcome = memoryEngine.save(
            type = candidate.type,
            key = candidate.key,
            value = candidate.value,
            importance = candidate.importance,
            source = "memory_extractor",
            expiresAt = candidate.expiresAt
        )
        return outcome.item
    }

    private fun normalizeUserPronoun(raw: String): String {
        val replaced = raw.replace(
            Regex("^(gue|gua|aku|saya)\\b", RegexOption.IGNORE_CASE),
            "User"
        )
        return replaced.replaceFirstChar { it.uppercase() }
    }

    private fun isQuestionOrSmallTalkOrCommand(normalized: String): Boolean {
        val smallTalk = setOf(
            "halo", "hai", "hi", "hello", "pagi", "siang", "sore", "malam",
            "terima kasih", "makasih", "thanks", "oke", "ok", "siap", "mantap", "tes", "test"
        )
        if (normalized in smallTalk) return true

        val questionPrefixes = listOf(
            "apa ", "siapa ", "kapan ", "dimana ", "di mana ", "mengapa ", "kenapa ",
            "bagaimana ", "gimana ", "berapa ", "cuaca ", "berita ", "cari ", "riset ",
            "jam berapa", "nyalakan ", "matikan ", "pause", "play", "next", "volume ",
            "buka ", "ada whatsapp", "bacain"
        )
        return questionPrefixes.any { normalized.startsWith(it) }
    }
}
