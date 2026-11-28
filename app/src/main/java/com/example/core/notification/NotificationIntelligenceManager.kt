package com.example.core.notification

import com.example.core.ai.AICategory
import com.example.core.ai.AIEngine
import com.example.core.ai.AIMessage
import com.example.core.ai.AIRequest
import com.example.core.ai.AIResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Ephemeral in-memory notification store & analyzer for CAPKIDI (STEP 5).
 *
 * Enforces strict privacy & security rules:
 * 1. Read-only: NEVER replies to or sends messages.
 * 2. Default App Selection: All apps are OFF by default (`allowedAppKeys` starts empty).
 *    If an app is OFF, notifications from that app are ignored and never stored or analyzed.
 * 3. Bounded Ephemeral Storage: Stores at most [MAX_EPHEMERAL_ITEMS] recent items in memory
 *    with a TTL of [TTL_MS] (never saved permanently to disk or long-term Memory).
 * 4. Zero Notification Content Logging: Never logs `title` or `content` to Logcat.
 * 5. AI Gate (`notificationAnalysisEnabled`): Never sends all notifications automatically to AI.
 *    Uses fast local classification first; only invokes [AIEngine] (`AICategory.NOTIFICATION`)
 *    on relevant notifications when `notificationAnalysisEnabled` is ON and user queries require
 *    AI summarization.
 */
class NotificationIntelligenceManager(
    private val aiEngine: AIEngine? = null
) {
    companion object {
        private const val MAX_EPHEMERAL_ITEMS = 30
        private const val TTL_MS = 6 * 60 * 60 * 1000L // 6 hours ephemeral retention

        /**
         * Classifies a notification locally into `LOW`, `NORMAL`, `HIGH`, or `URGENT`
         * without assuming every notification is urgent.
         */
        fun classifyLocally(
            title: String,
            content: String,
            category: String = ""
        ): NotificationClassification {
            val combined = "$title $content $category".lowercase()

            // 1. URGENT: Security alerts, OTP codes, unauthorized login, emergency
            val urgentKeywords = listOf(
                "security alert",
                "peringatan keamanan",
                "kode otp",
                "verification code",
                "login baru",
                "percobaan masuk",
                "darurat",
                "emergency",
                "suspicious",
                "mencurigakan"
            )
            if (urgentKeywords.any { combined.contains(it) }) {
                return NotificationClassification.URGENT
            }

            // 2. LOW: Promo, discount, marketing, ads, newsletter
            val promoKeywords = listOf(
                "promo",
                "diskon",
                "cashback",
                "voucher",
                "flash sale",
                "gratis ongkir",
                "penawaran spesial",
                "unsubscribe",
                "iklan"
            )
            if (promoKeywords.any { combined.contains(it) } || category.lowercase() == "promo") {
                return NotificationClassification.LOW
            }

            // 3. HIGH: Important work/personal keywords
            val highKeywords = listOf(
                "penting",
                "urgent",
                "segera",
                "deadline",
                "rapat",
                "meeting",
                "tolong telepon",
                "call me",
                "asap"
            )
            if (highKeywords.any { combined.contains(it) }) {
                return NotificationClassification.HIGH
            }

            // 4. Default regular chat / notification -> NORMAL
            return NotificationClassification.NORMAL
        }
    }

    private val _notifications = MutableStateFlow<List<NotificationItem>>(emptyList())
    val notifications: StateFlow<List<NotificationItem>> = _notifications.asStateFlow()

    private val _allowedAppKeys = MutableStateFlow<Set<String>>(emptySet())
    val allowedAppKeys: StateFlow<Set<String>> = _allowedAppKeys.asStateFlow()

    private val _notificationAnalysisEnabled = MutableStateFlow(false)
    val notificationAnalysisEnabled: StateFlow<Boolean> = _notificationAnalysisEnabled.asStateFlow()

    private val _lastQueriedNotification = MutableStateFlow<NotificationItem?>(null)
    val lastQueriedNotification: StateFlow<NotificationItem?> = _lastQueriedNotification.asStateFlow()

    fun updatePrivacyConfiguration(
        allowedKeys: Set<String>,
        analysisEnabled: Boolean
    ) {
        _allowedAppKeys.value = allowedKeys.map { it.lowercase() }.toSet()
        _notificationAnalysisEnabled.value = analysisEnabled
        // Immediately purge any in-memory notifications from apps that were turned OFF
        pruneDisallowedAndExpired()
    }

    /**
     * Checks if a notification from [packageName] or [appName] is permitted by the user's
     * Allowed Apps selection in Settings.
     *
     * Default: All apps are OFF until user selects them.
     */
    fun isAppAllowed(packageName: String, appName: String = ""): Boolean {
        val allowed = _allowedAppKeys.value
        if (allowed.isEmpty()) return false

        val matchedSupported = SupportedNotificationApp.fromPackageOrName(packageName)
            ?: SupportedNotificationApp.fromPackageOrName(appName)

        if (matchedSupported != null) {
            return matchedSupported.appKey in allowed
        }

        val lowerPkg = packageName.lowercase()
        val lowerName = appName.lowercase()
        return allowed.any { key ->
            lowerPkg.contains(key) || (lowerName.isNotEmpty() && lowerName.contains(key))
        }
    }

    /**
     * Ingests a notification from `CapkidiNotificationListenerService` (or test harness).
     * Returns `true` if accepted and stored in ephemeral memory, or `false` if filtered out
     * because the app is OFF or content is blank.
     */
    fun onNotificationPosted(
        id: String,
        packageName: String,
        appName: String,
        title: String,
        content: String,
        timestamp: Long = System.currentTimeMillis(),
        category: String = "message",
        conversationId: String? = null
    ): Boolean {
        if (title.isBlank() && content.isBlank()) return false
        if (!isAppAllowed(packageName, appName)) {
            return false
        }

        pruneDisallowedAndExpired()

        val classification = classifyLocally(
            title = title.trim(),
            content = content.trim(),
            category = category
        )

        val item = NotificationItem(
            id = id,
            packageName = packageName,
            appName = appName,
            title = title.trim(),
            content = content.trim(),
            timestamp = timestamp,
            priority = classification,
            category = category,
            isRead = false,
            conversationId = conversationId
        )

        val current = _notifications.value.filterNot { it.id == id }
        val updated = (listOf(item) + current).take(MAX_EPHEMERAL_ITEMS)
        _notifications.value = updated
        return true
    }

    fun onNotificationRemoved(id: String) {
        _notifications.value = _notifications.value.filterNot { it.id == id }
    }

    fun clearAllEphemeralNotifications() {
        _notifications.value = emptyList()
        _lastQueriedNotification.value = null
    }

    /**
     * Queries notifications based on natural language filters:
     * - [appFilter]: e.g. "WhatsApp", "Telegram", "Gmail"
     * - [senderFilter]: e.g. "Dimas"
     * - [onlyImportant]: e.g. true when user asks "Ada pesan penting?"
     * - [readDetail]: e.g. true when user says "Bacain" or "Bacain WhatsApp gue" or "Pesan Dimas tadi apa?"
     */
    suspend fun queryNotifications(
        appFilter: String? = null,
        senderFilter: String? = null,
        onlyImportant: Boolean = false,
        readDetail: Boolean = false
    ): NotificationQueryOutcome {
        pruneDisallowedAndExpired()
        val allItems = _notifications.value

        if (!appFilter.isNullOrBlank()) {
            val supportedApp = SupportedNotificationApp.fromPackageOrName(appFilter)
            val appDisplay = supportedApp?.displayName ?: appFilter
            val isAllowed = if (supportedApp != null) {
                supportedApp.appKey in _allowedAppKeys.value
            } else {
                isAppAllowed(appFilter, appFilter)
            }
            if (!isAllowed) {
                return NotificationQueryOutcome(
                    found = false,
                    matchedItems = emptyList(),
                    userMessage = "Analisis notifikasi untuk $appDisplay masih OFF di Settings -> Notification Access. Aktifkan aplikasi $appDisplay terlebih dahulu."
                )
            }
        }

        // If user says "Bacain" without specifying app/sender, use the most recently queried or latest notification
        if (readDetail && appFilter.isNullOrBlank() && senderFilter.isNullOrBlank()) {
            val target = _lastQueriedNotification.value ?: allItems.firstOrNull()
            if (target != null) {
                markAsRead(target.id)
                _lastQueriedNotification.value = target
                val detailMessage = formatDetailedReading(target)
                return NotificationQueryOutcome(
                    found = true,
                    matchedItems = listOf(target),
                    userMessage = detailMessage
                )
            }
        }

        var filtered = allItems
        if (!appFilter.isNullOrBlank()) {
            val cleanApp = appFilter.trim().lowercase()
            val supported = SupportedNotificationApp.fromPackageOrName(cleanApp)
            filtered = filtered.filter { item ->
                item.appName.lowercase().contains(cleanApp) ||
                    item.packageName.lowercase().contains(cleanApp) ||
                    (supported != null && item.packageName in supported.packageNames)
            }
        }

        if (!senderFilter.isNullOrBlank()) {
            val cleanSender = senderFilter.trim().lowercase()
            filtered = filtered.filter { item ->
                item.title.lowercase().contains(cleanSender) ||
                    item.content.lowercase().contains(cleanSender)
            }
        }

        if (onlyImportant) {
            filtered = filtered.filter { item ->
                item.priority == NotificationClassification.HIGH ||
                    item.priority == NotificationClassification.URGENT
            }
        }

        if (filtered.isEmpty()) {
            val targetDesc = when {
                !senderFilter.isNullOrBlank() -> "dari $senderFilter"
                !appFilter.isNullOrBlank() -> "dari $appFilter"
                onlyImportant -> "yang berstatus penting (HIGH / URGENT)"
                else -> "baru"
            }
            return NotificationQueryOutcome(
                found = false,
                matchedItems = emptyList(),
                userMessage = "Belum ada notifikasi $targetDesc saat ini."
            )
        }

        val topItem = filtered.first()
        _lastQueriedNotification.value = topItem

        if (readDetail || !senderFilter.isNullOrBlank()) {
            markAsRead(topItem.id)
            val msg = formatDetailedReading(topItem)
            return NotificationQueryOutcome(
                found = true,
                matchedItems = filtered,
                userMessage = msg
            )
        }

        // Optional AI analysis if Notification Analysis is ON and AIEngine is configured
        val aiSummary = if (_notificationAnalysisEnabled.value && aiEngine != null) {
            tryAnalyzeWithAiEngine(filtered.take(3))
        } else {
            null
        }

        val summaryMessage = aiSummary ?: formatConciseSummary(filtered, appFilter)
        return NotificationQueryOutcome(
            found = true,
            matchedItems = filtered,
            userMessage = summaryMessage,
            usedAiAnalysis = aiSummary != null
        )
    }

    /**
     * Analyzes a single [NotificationItem] (both locally and optionally via [AIEngine]
     * using `AICategory.NOTIFICATION` when `notificationAnalysisEnabled` is ON).
     */
    suspend fun analyzeSingleNotification(item: NotificationItem): NotificationAnalysisResult {
        val localClass = classifyLocally(item.title, item.content, item.category)
        val requiresAttention = localClass == NotificationClassification.HIGH ||
            localClass == NotificationClassification.URGENT

        if (!_notificationAnalysisEnabled.value || aiEngine == null) {
            return NotificationAnalysisResult(
                notificationId = item.id,
                sender = item.title.ifBlank { item.appName },
                messageSummary = "Pesan dari ${item.title.ifBlank { item.appName }} (${item.appName}): ${item.content}",
                classification = localClass,
                requiresAttention = requiresAttention,
                usedAiEngine = false
            )
        }

        val prompt = """
            Analisis notifikasi berikut secara singkat dalam Bahasa Indonesia:
            Aplikasi: ${item.appName}
            Pengirim/Judul: ${item.title}
            Isi: ${item.content}
            Klasifikasi lokal: ${localClass.displayName}
            Berikan ringkasan 1 kalimat yang menjawab siapa pengirimnya, inti pesan, dan tingkat kepentingannya.
        """.trimIndent()

        val request = AIRequest(
            category = AICategory.NOTIFICATION,
            messages = listOf(AIMessage(role = "user", content = prompt)),
            temperature = 0.2,
            maxTokens = 160,
            containsNotificationData = true
        )

        return when (val res = aiEngine.execute(request)) {
            is AIResult.Success -> NotificationAnalysisResult(
                notificationId = item.id,
                sender = item.title.ifBlank { item.appName },
                messageSummary = res.response.text.trim(),
                classification = localClass,
                requiresAttention = requiresAttention,
                usedAiEngine = true,
                aiProvider = res.response.provider,
                aiModel = res.response.model
            )
            is AIResult.Failure -> NotificationAnalysisResult(
                notificationId = item.id,
                sender = item.title.ifBlank { item.appName },
                messageSummary = "Pesan dari ${item.title.ifBlank { item.appName }} (${item.appName}): ${item.content}",
                classification = localClass,
                requiresAttention = requiresAttention,
                usedAiEngine = false
            )
        }
    }

    private suspend fun tryAnalyzeWithAiEngine(items: List<NotificationItem>): String? {
        val engine = aiEngine ?: return null
        val digest = items.joinToString("\n") { item ->
            "- [${item.appName} | ${item.priority.displayName}] Pengirim: ${item.title} | Isi: ${item.content}"
        }
        val request = AIRequest(
            category = AICategory.NOTIFICATION,
            messages = listOf(
                AIMessage(
                    role = "user",
                    content = "Rangkum notifikasi berikut dengan natural dan singkat untuk diucapkan asisten suara CAPKIDI:\n$digest"
                )
            ),
            temperature = 0.2,
            maxTokens = 180,
            containsNotificationData = true
        )
        return when (val result = engine.execute(request)) {
            is AIResult.Success -> result.response.text.trim().takeIf { it.isNotEmpty() }
            is AIResult.Failure -> null
        }
    }

    private fun formatConciseSummary(
        items: List<NotificationItem>,
        appFilter: String?
    ): String {
        val first = items.first()
        return if (items.size == 1) {
            val priorityNote = if (first.priority == NotificationClassification.HIGH ||
                first.priority == NotificationClassification.URGENT
            ) {
                " (${first.priority.displayName})"
            } else {
                ""
            }
            "Ada satu pesan ${first.appName} dari ${first.title}$priorityNote."
        } else {
            val senders = items.map { it.title }.distinct().take(3).joinToString(", ")
            val appLabel = appFilter ?: "notifikasi"
            "Ada ${items.size} $appLabel masuk dari $senders."
        }
    }

    private fun formatDetailedReading(item: NotificationItem): String {
        val priorityBadge = if (item.priority == NotificationClassification.HIGH ||
            item.priority == NotificationClassification.URGENT
        ) {
            " [${item.priority.displayName}]"
        } else {
            ""
        }
        return "Pesan ${item.appName} dari ${item.title}$priorityBadge: ${item.content}"
    }

    private fun markAsRead(id: String) {
        _notifications.value = _notifications.value.map { item ->
            if (item.id == id) item.copy(isRead = true) else item
        }
    }

    private fun pruneDisallowedAndExpired() {
        val now = System.currentTimeMillis()
        _notifications.value = _notifications.value.filter { item ->
            (now - item.timestamp <= TTL_MS) && isAppAllowed(item.packageName, item.appName)
        }
    }
}

data class NotificationQueryOutcome(
    val found: Boolean,
    val matchedItems: List<NotificationItem>,
    val userMessage: String,
    val usedAiAnalysis: Boolean = false
)
