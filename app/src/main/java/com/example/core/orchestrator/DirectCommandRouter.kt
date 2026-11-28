package com.example.core.orchestrator

import com.example.core.realtime.InformationNeedType
import com.example.core.realtime.RealTimeDetector
import com.example.core.realtime.RealTimeDomain
import com.example.core.tools.ToolCall
import java.util.UUID

/**
 * Fast, zero-token Direct Command & Intent Router for clear, unambiguous user commands (STEPS 3–7).
 *
 * Benefits:
 * - Instant response (< 2ms routing)
 * - Zero token / API cost for common daily commands
 * - Works offline for local device actions (alarm, timer, flashlight, media, open app, time, notifications, local memory)
 *
 * Returns `null` when the user prompt is complex or ambiguous so [MasterOrchestrator]
 * can route it through the AI Decision Model ([com.example.core.ai.AIEngine]).
 */
class DirectCommandRouter(
    private val realTimeDetector: RealTimeDetector = RealTimeDetector()
) {

    fun tryRouteDirectCommand(rawInput: String): IntentRoutingDecision? {
        val text = rawInput.trim()
        if (text.isEmpty()) return null
        val lower = text.lowercase()
        val normalized = lower.trimEnd('.', '?', '!')

        // 1. MEDIA TRANSPORT & VOLUME DIRECT COMMANDS
        if (normalized in EXACT_PAUSE_COMMANDS ||
            Regex("\\b(pause|jeda|hentikan|stop)\\s+(musik|lagu|media|audio)\\b").containsMatchIn(lower)
        ) {
            return directDecision(
                category = UserIntentCategory.MEDIA,
                toolName = "MEDIA_PAUSE"
            )
        }

        if (normalized in EXACT_PLAY_COMMANDS ||
            Regex("\\b(play|putar|lanjut|lanjutkan|resume)\\s+(musik|lagu|media|audio)\\b").containsMatchIn(lower)
        ) {
            return directDecision(
                category = UserIntentCategory.MEDIA,
                toolName = "MEDIA_PLAY"
            )
        }

        if (normalized in EXACT_NEXT_COMMANDS ||
            Regex("\\b(next|skip|lewat|lanjut)\\s+(lagu|musik|trek|track)\\b").containsMatchIn(lower) ||
            lower.contains("lagu berikutnya") ||
            lower.contains("musik berikutnya")
        ) {
            return directDecision(
                category = UserIntentCategory.MEDIA,
                toolName = "MEDIA_NEXT"
            )
        }

        if (normalized in EXACT_PREV_COMMANDS ||
            lower.contains("lagu sebelumnya") ||
            lower.contains("musik sebelumnya") ||
            Regex("\\b(prev|previous|ulang)\\s+(lagu|musik|trek|track)\\b").containsMatchIn(lower)
        ) {
            return directDecision(
                category = UserIntentCategory.MEDIA,
                toolName = "MEDIA_PREVIOUS"
            )
        }

        // STEP 5: MEDIA_SET_VOLUME ("Volume jadi 50 persen", "Set volume 70%", "Atur volume 30 persen")
        parseSetVolumeCommand(lower)?.let { percent ->
            return directDecision(
                category = UserIntentCategory.MEDIA,
                toolName = "MEDIA_SET_VOLUME",
                arguments = mapOf("volumePercent" to percent)
            )
        }

        if (lower.contains("volume naik") ||
            lower.contains("naikkan volume") ||
            lower.contains("keraskan volume") ||
            lower.contains("keraskan suara") ||
            lower.contains("kencengin suara") ||
            normalized == "volume up"
        ) {
            return directDecision(
                category = UserIntentCategory.MEDIA,
                toolName = "MEDIA_VOLUME_UP"
            )
        }

        if (lower.contains("volume turun") ||
            lower.contains("turunkan volume") ||
            lower.contains("kecilkan volume") ||
            lower.contains("kecilkan suara") ||
            lower.contains("kecilin suara") ||
            normalized == "volume down"
        ) {
            return directDecision(
                category = UserIntentCategory.MEDIA,
                toolName = "MEDIA_VOLUME_DOWN"
            )
        }

        if (lower.contains("lagu apa ini") ||
            lower.contains("lagu apa yang lagi diputar") ||
            lower.contains("lagu apa yang sedang diputar") ||
            lower.contains("musik apa yang sedang diputar") ||
            lower.contains("musik apa yang lagi diputar") ||
            lower.contains("info media") ||
            normalized == "current media"
        ) {
            return directDecision(
                category = UserIntentCategory.MEDIA,
                toolName = "GET_CURRENT_MEDIA"
            )
        }

        // 2. STEP 6: LOCAL MEMORY DIRECT COMMANDS (MEMORY_SAVE, MEMORY_QUERY, MEMORY_UPDATE)
        parseMemorySaveCommand(text, lower)?.let { saveArgs ->
            return directDecision(
                category = UserIntentCategory.MEMORY_SAVE,
                toolName = "MEMORY_SAVE",
                arguments = saveArgs
            )
        }

        parseMemoryUpdateCommand(text, lower)?.let { updateArgs ->
            return directDecision(
                category = UserIntentCategory.MEMORY_UPDATE,
                toolName = "MEMORY_UPDATE",
                arguments = updateArgs
            )
        }

        parseMemoryQueryCommand(text, lower, normalized)?.let { queryArgs ->
            return directDecision(
                category = UserIntentCategory.MEMORY_QUERY,
                toolName = "MEMORY_QUERY",
                arguments = queryArgs
            )
        }

        // 3. STEP 5: NOTIFICATION INTELLIGENCE DIRECT COMMANDS
        parseNotificationCommand(text, lower, normalized)?.let { notifArgs ->
            return directDecision(
                category = UserIntentCategory.NOTIFICATION,
                toolName = "READ_NOTIFICATIONS",
                arguments = notifArgs
            )
        }

        // 4. STEP 5: VISION DIRECT COMMANDS ("Ini apa?", "Lihat ini", "Baca dokumen ini", "Analisis gambar")
        parseVisionCommand(text, lower, normalized)?.let { visionArgs ->
            return directDecision(
                category = UserIntentCategory.VISION,
                toolName = "ANALYZE_IMAGE",
                arguments = visionArgs
            )
        }

        // 5. FLASHLIGHT DIRECT COMMANDS (TEST 4 & TEST 5)
        if (Regex("\\b(nyalakan|hidupkan|buka|turn on)\\s+(senter|flashlight|lampu senter|torch)\\b")
                .containsMatchIn(lower) ||
            normalized == "senter nyala" ||
            normalized == "flashlight on"
        ) {
            return directDecision(
                category = UserIntentCategory.ACTION,
                toolName = "FLASHLIGHT_ON"
            )
        }

        if (Regex("\\b(matikan|tutup|padamkan|turn off)\\s+(senter|flashlight|lampu senter|torch)\\b")
                .containsMatchIn(lower) ||
            normalized == "senter mati" ||
            normalized == "flashlight off"
        ) {
            return directDecision(
                category = UserIntentCategory.ACTION,
                toolName = "FLASHLIGHT_OFF"
            )
        }

        // 6. GET_TIME DIRECT COMMANDS (TEST 1: "Jam berapa sekarang?")
        if (lower.contains("jam berapa") ||
            lower.contains("pukul berapa") ||
            lower.contains("tanggal berapa") ||
            normalized == "what time is it" ||
            normalized == "cek waktu"
        ) {
            return directDecision(
                category = UserIntentCategory.ACTION,
                toolName = "GET_TIME"
            )
        }

        // 7. CREATE_ALARM DIRECT COMMANDS (TEST 2: "Bangunin gua jam 6", "Buat alarm jam 07:30 pagi")
        parseAlarmCommand(lower)?.let { alarmArgs ->
            return directDecision(
                category = UserIntentCategory.ACTION,
                toolName = "CREATE_ALARM",
                arguments = alarmArgs
            )
        }

        // 8. CREATE_TIMER DIRECT COMMANDS (TEST 3: "Timer 10 menit")
        parseTimerCommand(lower)?.let { timerArgs ->
            return directDecision(
                category = UserIntentCategory.ACTION,
                toolName = "CREATE_TIMER",
                arguments = timerArgs
            )
        }

        // 9. CREATE_REMINDER DIRECT COMMANDS
        parseReminderCommand(text, lower)?.let { reminderArgs ->
            return directDecision(
                category = UserIntentCategory.ACTION,
                toolName = "CREATE_REMINDER",
                arguments = reminderArgs
            )
        }

        // 10. LAUNCH_CAMERA DIRECT COMMANDS
        if (normalized == "buka kamera" ||
            normalized == "nyalakan kamera" ||
            normalized == "open camera" ||
            normalized == "launch camera"
        ) {
            return directDecision(
                category = UserIntentCategory.ACTION,
                toolName = "LAUNCH_CAMERA"
            )
        }

        // 11. OPEN_APP DIRECT COMMANDS (TEST 7: "Buka Chrome")
        parseOpenAppCommand(text)?.let { appName ->
            return directDecision(
                category = UserIntentCategory.ACTION,
                toolName = "OPEN_APP",
                arguments = mapOf("appName" to appName)
            )
        }

        // 12. STEP 6: REAL-TIME INTELLIGENCE DIRECT ROUTING (Weather, News, Research, Web Search, Market/Price)
        val rtDetection = realTimeDetector.analyze(text)
        if (rtDetection.needType == InformationNeedType.REAL_TIME_INFORMATION) {
            when (rtDetection.domain) {
                RealTimeDomain.WEATHER -> {
                    val location = rtDetection.extractedSubject
                    return directDecision(
                        category = UserIntentCategory.WEATHER,
                        toolName = "GET_WEATHER",
                        arguments = if (location.isNotEmpty()) mapOf("location" to location) else emptyMap(),
                        isRealTimeQuery = true
                    )
                }

                RealTimeDomain.NEWS -> {
                    val topic = rtDetection.extractedSubject
                    val timeRange = if (lower.contains("hari ini")) "today" else "recent"
                    return directDecision(
                        category = UserIntentCategory.NEWS,
                        toolName = "NEWS_SEARCH",
                        arguments = mapOf(
                            "query" to topic,
                            "timeRange" to timeRange,
                            "maxResults" to 5
                        ),
                        isRealTimeQuery = true
                    )
                }

                RealTimeDomain.RESEARCH -> {
                    val topic = rtDetection.extractedSubject
                    return directDecision(
                        category = UserIntentCategory.RESEARCH,
                        toolName = "RESEARCH",
                        arguments = mapOf("query" to topic),
                        isRealTimeQuery = true
                    )
                }

                RealTimeDomain.MARKET_PRICE,
                RealTimeDomain.CURRENT_EVENT -> {
                    return directDecision(
                        category = UserIntentCategory.SEARCH,
                        toolName = "REAL_TIME_QUERY",
                        arguments = mapOf(
                            "query" to rtDetection.extractedSubject.ifBlank { text },
                            "domain" to "market"
                        ),
                        isRealTimeQuery = true
                    )
                }

                RealTimeDomain.GENERAL_WEB -> {
                    return directDecision(
                        category = UserIntentCategory.SEARCH,
                        toolName = "WEB_SEARCH",
                        arguments = mapOf(
                            "query" to rtDetection.extractedSubject.ifBlank { text },
                            "maxResults" to 5,
                            "language" to "id"
                        ),
                        isRealTimeQuery = true
                    )
                }

                null -> Unit
            }
        }

        return null
    }

    /**
     * Infers the high-level [UserIntentCategory] when delegating to the AI Decision Model.
     */
    fun classifyHighLevelCategory(rawInput: String): UserIntentCategory {
        val lower = rawInput.trim().lowercase()
        return when {
            lower.startsWith("simpan bahwa") || lower.startsWith("ingat bahwa") ->
                UserIntentCategory.MEMORY_SAVE
            lower.contains("ingat") || lower.contains("memori") || lower.contains("remember") ->
                UserIntentCategory.MEMORY_QUERY
            lower.contains("notifikasi") || lower.contains("notif") || lower.contains("pesan") ||
                lower.contains("whatsapp") || lower.contains("telegram") || lower.contains("chat") ->
                UserIntentCategory.NOTIFICATION
            lower.contains("foto") || lower.contains("gambar") || lower.contains("lihat ini") ||
                lower.contains("ini apa") || lower.contains("dokumen ini") ->
                UserIntentCategory.VISION
            lower.contains("musik") || lower.contains("lagu") || lower.contains("volume") ->
                UserIntentCategory.MEDIA
            lower.contains("cuaca") || lower.contains("weather") ->
                UserIntentCategory.WEATHER
            lower.contains("berita") || lower.contains("headline") ->
                UserIntentCategory.NEWS
            lower.contains("riset") || lower.startsWith("cari informasi") ->
                UserIntentCategory.RESEARCH
            lower.contains("cari") || lower.contains("harga") ->
                UserIntentCategory.SEARCH
            lower.contains("alarm") || lower.contains("bangunin") || lower.contains("timer") ||
                lower.contains("senter") || lower.contains("buka ") ->
                UserIntentCategory.ACTION
            lower.endsWith("?") || lower.startsWith("apa ") || lower.startsWith("mengapa ") ||
                lower.startsWith("bagaimana ") || lower.startsWith("siapa ") ->
                UserIntentCategory.QUESTION
            else -> UserIntentCategory.CHAT
        }
    }

    private fun parseMemorySaveCommand(originalText: String, lower: String): Map<String, Any?>? {
        if (lower.startsWith("simpan bahwa ") ||
            lower.startsWith("ingat bahwa ") ||
            lower.startsWith("tolong ingat ") ||
            lower.startsWith("catat bahwa ") ||
            lower.startsWith("remember that ")
        ) {
            val content = originalText.replace(
                Regex("^(simpan bahwa|ingat bahwa|tolong ingat|catat bahwa|remember that)\\s+", RegexOption.IGNORE_CASE),
                ""
            ).trim().trimEnd('.')
            if (content.isNotEmpty()) {
                return mapOf("content" to content)
            }
        }
        return null
    }

    private fun parseMemoryUpdateCommand(originalText: String, lower: String): Map<String, Any?>? {
        if (lower.startsWith("update memory ") || lower.startsWith("ubah memory ")) {
            val rest = originalText.replace(
                Regex("^(update memory|ubah memory)\\s+", RegexOption.IGNORE_CASE),
                ""
            ).trim()
            val parts = rest.split("=", ":", limit = 2)
            if (parts.size == 2) {
                return mapOf(
                    "key" to parts[0].trim(),
                    "value" to parts[1].trim()
                )
            }
        }
        return null
    }

    private fun parseMemoryQueryCommand(
        originalText: String,
        lower: String,
        normalized: String
    ): Map<String, Any?>? {
        if (lower.contains("apa yang lu ingat tentang") ||
            lower.contains("apa yang kamu ingat tentang") ||
            lower.contains("apa yang elu ingat tentang") ||
            lower.contains("ingat apa tentang") ||
            lower.contains("apa saja yang lu ingat") ||
            normalized == "cek memory" ||
            normalized == "lihat memory" ||
            normalized == "what do you remember about me"
        ) {
            return mapOf("query" to originalText)
        }
        return null
    }

    private fun parseSetVolumeCommand(lower: String): Int? {
        if (!lower.contains("volume")) return null
        val match = Regex("volume\\s*(?:jadi|ke|set|atur)?\\s*(\\d{1,3})\\s*(?:%|persen)?").find(lower)
            ?: Regex("(?:set|atur|ubah)\\s+volume\\s*(?:jadi|ke)?\\s*(\\d{1,3})\\s*(?:%|persen)?").find(lower)
            ?: return null
        val value = match.groupValues[1].toIntOrNull() ?: return null
        return value.coerceIn(0, 100)
    }

    private fun parseNotificationCommand(
        originalText: String,
        lower: String,
        normalized: String
    ): Map<String, Any?>? {
        if (normalized == "bacain" ||
            normalized == "bacakan" ||
            normalized == "bacain dong" ||
            normalized == "bacain pesan tadi"
        ) {
            return mapOf("readDetail" to true)
        }

        val senderQueryMatch = Regex(
            "(?:pesan|chat|wa|whatsapp)\\s+(?:dari\\s+)?([a-zA-Z0-9_]{2,25})\\s+(?:tadi\\s+apa|apa|isinya\\s+apa)"
        ).find(lower)
            ?: Regex("(?:bacain|bacakan|baca)\\s+(?:pesan|chat|wa|whatsapp)\\s+(?:dari\\s+)?([a-zA-Z0-9_]{2,25})").find(lower)

        if (senderQueryMatch != null) {
            val rawSender = senderQueryMatch.groupValues[1]
            if (rawSender !in setOf("gue", "gua", "aku", "saya", "penting", "baru", "masuk")) {
                val formattedSender = rawSender.replaceFirstChar { it.uppercase() }
                return mapOf(
                    "sender" to formattedSender,
                    "readDetail" to true
                )
            }
        }

        val detectedApp = when {
            lower.contains("whatsapp") || Regex("\\bwa\\b").containsMatchIn(lower) -> "WhatsApp"
            lower.contains("telegram") -> "Telegram"
            lower.contains("instagram") || Regex("\\big\\b").containsMatchIn(lower) -> "Instagram"
            lower.contains("gmail") || lower.contains("email") -> "Gmail"
            lower.contains("discord") -> "Discord"
            lower.contains("messages") || lower.contains("sms") -> "Messages"
            else -> null
        }

        if (detectedApp != null) {
            val isNotificationIntent = lower.contains("ada ") ||
                lower.contains("bacain") ||
                lower.contains("bacakan") ||
                lower.contains("baca ") ||
                lower.contains("cek ") ||
                lower.contains("notif") ||
                lower.contains("pesan") ||
                lower.contains("chat") ||
                lower.contains("masuk")
            if (isNotificationIntent) {
                val wantsDetail = lower.contains("bacain") || lower.contains("bacakan")
                return mapOf(
                    "appName" to detectedApp,
                    "readDetail" to wantsDetail
                )
            }
        }

        if (lower.contains("siapa yang chat") ||
            lower.contains("ada yang chat") ||
            lower.contains("ada pesan penting") ||
            lower.contains("notif apa yang masuk") ||
            lower.contains("notifikasi apa yang masuk") ||
            lower.contains("ada notif") ||
            lower.contains("ada notifikasi") ||
            lower.contains("baca notifikasi") ||
            normalized == "cek notifikasi" ||
            normalized == "cek pesan"
        ) {
            val onlyImportant = lower.contains("penting") || lower.contains("urgent")
            val wantsDetail = lower.contains("bacain") || lower.contains("bacakan")
            return mapOf(
                "onlyImportant" to onlyImportant,
                "readDetail" to wantsDetail
            )
        }

        return null
    }

    private fun parseVisionCommand(
        originalText: String,
        lower: String,
        normalized: String
    ): Map<String, Any?>? {
        if (normalized == "ini apa" ||
            normalized == "apa ini" ||
            normalized == "lihat ini" ||
            normalized == "coba lihat ini" ||
            lower.contains("baca dokumen ini") ||
            lower.contains("bacain dokumen ini") ||
            lower.contains("analisis gambar") ||
            lower.contains("analyze image") ||
            lower.contains("jelaskan gambar ini") ||
            lower.contains("apa isi gambar ini")
        ) {
            return mapOf("prompt" to originalText)
        }
        return null
    }

    private fun parseAlarmCommand(lower: String): Map<String, Any?>? {
        val hasAlarmKeyword = lower.contains("bangunin") ||
            lower.contains("bangunkan") ||
            lower.contains("alarm")
        if (!hasAlarmKeyword) return null

        val timeRegex = Regex(
            "(?:jam|pukul|alarm)\\s*(\\d{1,2})(?:[:.](\\d{1,2}))?\\s*(pagi|siang|sore|malam|am|pm)?"
        )
        val match = timeRegex.find(lower) ?: return null
        val rawHour = match.groupValues[1].toIntOrNull() ?: return null
        val rawMinute = match.groupValues[2].takeIf { it.isNotEmpty() }?.toIntOrNull() ?: 0
        val rawPeriod = match.groupValues[3].takeIf { it.isNotEmpty() } ?: "pagi"

        return mapOf(
            "hour" to rawHour,
            "minute" to rawMinute,
            "period" to rawPeriod,
            "label" to "Alarm Capkidi"
        )
    }

    private fun parseTimerCommand(lower: String): Map<String, Any?>? {
        if (!lower.contains("timer") && !lower.contains("hitung mundur")) return null
        val timerRegex = Regex(
            "(?:timer|hitung mundur)\\s*(?:selama\\s*)?(\\d+)\\s*(detik|second|seconds|menit|minute|minutes|jam|hour|hours)?"
        )
        val match = timerRegex.find(lower) ?: return null
        val duration = match.groupValues[1].toIntOrNull() ?: return null
        val rawUnit = match.groupValues[2].ifBlank { "minutes" }
        val normalizedUnit = when {
            rawUnit.startsWith("det") || rawUnit.startsWith("sec") -> "seconds"
            rawUnit.startsWith("jam") || rawUnit.startsWith("hour") -> "hours"
            else -> "minutes"
        }
        return mapOf(
            "duration" to duration,
            "unit" to normalizedUnit,
            "label" to "Timer Capkidi"
        )
    }

    private fun parseReminderCommand(originalText: String, lower: String): Map<String, Any?>? {
        if (!lower.startsWith("ingetin") && !lower.startsWith("ingatkan") && !lower.startsWith("buat pengingat")) {
            return null
        }
        val minMatch = Regex("(\\d+)\\s*(?:menit|minute)").find(lower)
        val minutes = minMatch?.groupValues?.get(1)?.toIntOrNull() ?: 15
        val cleanedTitle = originalText
            .replace(Regex("^(ingetin|ingatkan|buat pengingat)(\\s+gua|\\s+aku|\\s+saya)?", RegexOption.IGNORE_CASE), "")
            .replace(Regex("\\d+\\s*(menit|minute)(\\s+lagi)?", RegexOption.IGNORE_CASE), "")
            .trim()
            .ifEmpty { "Pengingat Capkidi" }

        return mapOf(
            "title" to cleanedTitle,
            "minutesFromNow" to minutes
        )
    }

    private fun parseOpenAppCommand(originalText: String): String? {
        val trimmed = originalText.trim()
        val regex = Regex(
            "^(?:buka|jalankan|open|launch)\\s+(?:aplikasi\\s+|app\\s+)?([A-Za-z0-9._ -]{2,35})$",
            RegexOption.IGNORE_CASE
        )
        val match = regex.find(trimmed) ?: return null
        val target = match.groupValues[1].trim()
        val lowerTarget = target.lowercase()
        if (lowerTarget in setOf("senter", "kamera", "notifikasi", "flashlight", "camera")) {
            return null
        }
        return target
    }

    private fun directDecision(
        category: UserIntentCategory,
        toolName: String,
        arguments: Map<String, Any?> = emptyMap(),
        isRealTimeQuery: Boolean = false
    ): IntentRoutingDecision {
        return IntentRoutingDecision(
            intentCategory = category,
            isDirectCommand = true,
            toolCall = ToolCall(
                id = "direct_${UUID.randomUUID().toString().take(8)}",
                toolName = toolName,
                arguments = arguments
            ),
            routerSource = "DirectCommandRouter",
            isRealTimeQuery = isRealTimeQuery
        )
    }

    companion object {
        private val EXACT_PAUSE_COMMANDS = setOf(
            "pause",
            "pause musik",
            "stop musik",
            "jeda",
            "jeda musik",
            "jeda lagu"
        )
        private val EXACT_PLAY_COMMANDS = setOf(
            "lanjut",
            "play",
            "play musik",
            "putar musik",
            "lanjutkan musik"
        )
        private val EXACT_NEXT_COMMANDS = setOf(
            "next",
            "next lagu",
            "next musik",
            "skip",
            "skip lagu"
        )
        private val EXACT_PREV_COMMANDS = setOf(
            "previous",
            "prev",
            "prev lagu"
        )
    }
}
