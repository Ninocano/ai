package com.example.core.notification

import com.example.core.ai.ProviderType

/**
 * Importance classification levels for incoming notifications (STEP 5).
 *
 * Rules:
 * - Promo / marketing / discount -> [LOW]
 * - Regular chat / daily message -> [NORMAL]
 * - Important work / personal request / mention -> [HIGH]
 * - Security alert / OTP / urgent emergency -> [URGENT]
 */
enum class NotificationClassification(val displayName: String) {
    LOW("LOW"),
    NORMAL("NORMAL"),
    HIGH("HIGH"),
    URGENT("URGENT")
}

/**
 * Known popular applications that users can allow/disallow in Settings -> Notification Access.
 *
 * Security & Privacy Default:
 * ALL apps are OFF by default until the user explicitly enables them.
 */
enum class SupportedNotificationApp(
    val appKey: String,
    val displayName: String,
    val packageNames: Set<String>
) {
    WHATSAPP(
        appKey = "whatsapp",
        displayName = "WhatsApp",
        packageNames = setOf("com.whatsapp", "com.whatsapp.w4b")
    ),
    TELEGRAM(
        appKey = "telegram",
        displayName = "Telegram",
        packageNames = setOf("org.telegram.messenger", "org.telegram.messenger.web")
    ),
    INSTAGRAM(
        appKey = "instagram",
        displayName = "Instagram",
        packageNames = setOf("com.instagram.android")
    ),
    GMAIL(
        appKey = "gmail",
        displayName = "Gmail",
        packageNames = setOf("com.google.android.gm")
    ),
    MESSAGES(
        appKey = "messages",
        displayName = "Messages",
        packageNames = setOf(
            "com.google.android.apps.messaging",
            "com.android.mms",
            "com.samsung.android.messaging"
        )
    ),
    DISCORD(
        appKey = "discord",
        displayName = "Discord",
        packageNames = setOf("com.discord")
    );

    companion object {
        fun fromPackageOrName(packageOrName: String): SupportedNotificationApp? {
            val clean = packageOrName.trim().lowercase()
            if (clean.isEmpty()) return null
            return entries.firstOrNull { app ->
                app.appKey == clean ||
                    app.displayName.lowercase() == clean ||
                    app.packageNames.any { pkg -> pkg.lowercase() == clean } ||
                    clean.contains(app.appKey)
            }
        }
    }
}

/**
 * Ephemeral in-memory Notification data item (STEP 5).
 *
 * Privacy Rules:
 * - Never persisted permanently to disk or added automatically to long-term Memory.
 * - Never logged to Logcat (`title` and `content` are excluded from logs).
 * - CAPKIDI is strictly read-only: never replies or sends messages automatically.
 */
data class NotificationItem(
    val id: String,
    val packageName: String,
    val appName: String,
    val title: String,
    val content: String,
    val timestamp: Long = System.currentTimeMillis(),
    val priority: NotificationClassification = NotificationClassification.NORMAL,
    val category: String = "message",
    val isRead: Boolean = false,
    val conversationId: String? = null
)

/**
 * Structured AI / Local analysis result for a notification or set of notifications.
 */
data class NotificationAnalysisResult(
    val notificationId: String,
    val sender: String,
    val messageSummary: String,
    val classification: NotificationClassification,
    val requiresAttention: Boolean,
    val usedAiEngine: Boolean,
    val aiProvider: ProviderType? = null,
    val aiModel: String = ""
)
