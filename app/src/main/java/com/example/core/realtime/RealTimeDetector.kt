package com.example.core.realtime

/**
 * Determines whether a user question can be answered from `STATIC_KNOWLEDGE`
 * (e.g., "Siapa Albert Einstein?") or requires `REAL_TIME_INFORMATION`
 * (e.g., "Berita AI terbaru?", "Cuaca Jakarta sekarang?", "Harga Bitcoin sekarang?") (STEP 6).
 *
 * Combines temporal/domain signals with contextual intent analysis rather than relying
 * solely on single keywords.
 */
class RealTimeDetector {

    data class DetectionResult(
        val needType: InformationNeedType,
        val domain: RealTimeDomain? = null,
        val extractedSubject: String = "",
        val reason: String = ""
    )

    fun analyze(rawInput: String): DetectionResult {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) {
            return DetectionResult(InformationNeedType.STATIC_KNOWLEDGE, reason = "Empty input")
        }
        val lower = trimmed.lowercase()

        // 1. Check explicit static knowledge patterns first (historical biographies, math, definitions)
        // unless qualified by temporal words like "terbaru", "hari ini", "sekarang", "berita"
        val hasTemporalMarker = TEMPORAL_MARKERS.any { lower.contains(it) }
        val isStaticBiographyOrDefinition = (
            lower.startsWith("siapa albert einstein") ||
                lower.startsWith("siapa penemu ") ||
                lower.startsWith("apa itu ") ||
                lower.startsWith("jelaskan konsep ") ||
                lower.startsWith("jelaskan teori ") ||
                lower.startsWith("apa arti ")
            ) && !hasTemporalMarker &&
            !lower.contains("berita") &&
            !lower.contains("harga") &&
            !lower.contains("cuaca") &&
            !lower.contains("tren")

        if (isStaticBiographyOrDefinition) {
            return DetectionResult(
                needType = InformationNeedType.STATIC_KNOWLEDGE,
                reason = "Historical or conceptual static knowledge query"
            )
        }

        // 2. Weather detection ("Cuaca Jakarta sekarang?", "Cuaca hari ini", "Apakah hari ini hujan?")
        if (lower.contains("cuaca") ||
            lower.contains("weather") ||
            lower.contains("suhu udara") ||
            lower.contains("prakiraan hujan")
        ) {
            return DetectionResult(
                needType = InformationNeedType.REAL_TIME_INFORMATION,
                domain = RealTimeDomain.WEATHER,
                extractedSubject = extractWeatherLocation(trimmed),
                reason = "Weather condition requires real-time meteorological data"
            )
        }

        // 3. News detection ("Berita AI terbaru?", "Berita OpenAI hari ini", "Kabar ekonomi terbaru")
        if (lower.contains("berita") ||
            lower.contains("headline") ||
            lower.contains("kabar terbaru") ||
            lower.contains("news")
        ) {
            return DetectionResult(
                needType = InformationNeedType.REAL_TIME_INFORMATION,
                domain = RealTimeDomain.NEWS,
                extractedSubject = extractNewsTopic(trimmed),
                reason = "News query requires real-time news feed"
            )
        }

        // 4. Deep Research detection ("Riset tentang...", "Cari informasi tentang...", "Analisis mendalam tentang...")
        if (lower.startsWith("riset ") ||
            lower.startsWith("research ") ||
            lower.startsWith("cari informasi tentang ") ||
            lower.startsWith("cari info tentang ") ||
            lower.contains("riset tentang ") ||
            (lower.startsWith("cari ") && hasTemporalMarker)
        ) {
            return DetectionResult(
                needType = InformationNeedType.REAL_TIME_INFORMATION,
                domain = RealTimeDomain.RESEARCH,
                extractedSubject = extractResearchTopic(trimmed),
                reason = "Research query requires live web sources and AI synthesis"
            )
        }

        // 5. Market / Live Prices / Currency / Crypto ("Harga Bitcoin sekarang?", "Kurs dollar hari ini", "Saham BBCA")
        if (lower.contains("harga ") ||
            lower.contains("kurs ") ||
            lower.contains("bitcoin") ||
            lower.contains("btc") ||
            lower.contains("saham ") ||
            lower.contains("ihsg") ||
            lower.contains("market ") ||
            lower.contains("skor ")
        ) {
            return DetectionResult(
                needType = InformationNeedType.REAL_TIME_INFORMATION,
                domain = RealTimeDomain.MARKET_PRICE,
                extractedSubject = trimmed.trimEnd('?', '.', '!'),
                reason = "Market/price/live event query requires real-time data"
            )
        }

        // 6. General Web Search or temporal current events ("... terbaru", "... hari ini", "... sekarang", "cari di web ...")
        if (lower.startsWith("cari di web ") ||
            lower.startsWith("search web ") ||
            lower.startsWith("cari ") ||
            hasTemporalMarker
        ) {
            // Avoid classifying local device commands ("jam berapa sekarang", "alarm hari ini") as web search
            val isLocalDeviceAction = lower.contains("jam berapa") ||
                lower.contains("pukul berapa") ||
                lower.contains("tanggal berapa") ||
                lower.contains("alarm") ||
                lower.contains("timer") ||
                lower.contains("senter") ||
                lower.contains("whatsapp") ||
                lower.contains("notifikasi") ||
                lower.contains("volume") ||
                lower.contains("lagu apa")

            if (!isLocalDeviceAction) {
                return DetectionResult(
                    needType = InformationNeedType.REAL_TIME_INFORMATION,
                    domain = RealTimeDomain.GENERAL_WEB,
                    extractedSubject = extractWebQuery(trimmed),
                    reason = "Query contains real-time temporal context or explicit web search request"
                )
            }
        }

        return DetectionResult(
            needType = InformationNeedType.STATIC_KNOWLEDGE,
            reason = "Standard conversational or static knowledge query"
        )
    }

    fun extractWeatherLocation(rawInput: String): String {
        val cleaned = rawInput.trim().trimEnd('?', '.', '!')
        val lower = cleaned.lowercase()

        // If user says "Cuaca di kota gue sekarang gimana?" or "Cuaca sekarang?" -> location not explicitly named in prompt
        if (lower.contains("kota gue") ||
            lower.contains("kota gua") ||
            lower.contains("kota aku") ||
            lower.contains("kota saya") ||
            lower.contains("tempat gue") ||
            lower.contains("di sini")
        ) {
            return ""
        }

        val regex = Regex(
            "(?:cuaca|suhu|weather)\\s+(?:di\\s+|kota\\s+)?([A-Za-z ]{2,35})",
            RegexOption.IGNORE_CASE
        )
        val match = regex.find(cleaned) ?: return ""
        val candidate = match.groupValues[1]
            .replace(
                Regex("\\b(sekarang|hari ini|saat ini|gimana|bagaimana|terbaru|dong|ya)\\b", RegexOption.IGNORE_CASE),
                ""
            )
            .trim()

        if (candidate.lowercase() in setOf("sekarang", "hari ini", "gimana", "bagaimana", "apa")) {
            return ""
        }
        return candidate
    }

    fun extractNewsTopic(rawInput: String): String {
        return rawInput.trim().trimEnd('?', '.', '!')
            .replace(Regex("^(berita|kabar|headline|news)\\s+", RegexOption.IGNORE_CASE), "")
            .replace(Regex("\\b(terbaru|hari ini|sekarang|terkini|latest)\\b", RegexOption.IGNORE_CASE), "")
            .trim()
            .ifEmpty { "Teknologi & AI" }
    }

    fun extractResearchTopic(rawInput: String): String {
        return rawInput.trim().trimEnd('?', '.', '!')
            .replace(
                Regex("^(riset\\s+tentang|riset|research|cari\\s+informasi\\s+tentang|cari\\s+info\\s+tentang|cari)\\s+", RegexOption.IGNORE_CASE),
                ""
            )
            .trim()
            .ifEmpty { rawInput.trim() }
    }

    fun extractWebQuery(rawInput: String): String {
        return rawInput.trim().trimEnd('?', '.', '!')
            .replace(Regex("^(cari\\s+di\\s+web|search\\s+web|cari\\s+tentang|cari)\\s+", RegexOption.IGNORE_CASE), "")
            .trim()
            .ifEmpty { rawInput.trim() }
    }

    companion object {
        private val TEMPORAL_MARKERS = listOf(
            "sekarang",
            "hari ini",
            "terbaru",
            "terkini",
            "latest",
            "current",
            "live",
            "update",
            "tahun ini",
            "minggu ini",
            "bulan ini"
        )
    }
}
