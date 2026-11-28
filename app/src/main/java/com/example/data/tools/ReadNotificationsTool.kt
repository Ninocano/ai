package com.example.data.tools

import com.example.core.notification.NotificationIntelligenceManager
import com.example.core.tools.CapkidiPermission
import com.example.core.tools.CapkidiTool
import com.example.core.tools.PermissionChecker
import com.example.core.tools.ToolErrorType
import com.example.core.tools.ToolParameterSpec
import com.example.core.tools.ToolResult

/**
 * Active Step 5 implementation of `READ_NOTIFICATIONS`.
 *
 * Capabilities:
 * - Verifies `NOTIFICATION_LISTENER` permission first (returns `ToolErrorType.NOTIFICATION_ACCESS_REQUIRED`
 *   with `"Notification access diperlukan agar Capkidi dapat membaca notification."` if missing).
 * - Filters by `appName` (e.g. "WhatsApp"), `sender` (e.g. "Dimas"), `onlyImportant` (true/false),
 *   and `readDetail` (true/false for "Bacain" / "Pesan Dimas tadi apa?").
 * - Never sends automatic replies or logs notification content.
 */
class ReadNotificationsTool(
    private val notificationManager: NotificationIntelligenceManager,
    private val permissionChecker: PermissionChecker? = null
) : CapkidiTool {

    override val name: String = "READ_NOTIFICATIONS"
    override val description: String =
        "Membaca, merangkum, atau mencari notifikasi Android dari aplikasi yang diizinkan (seperti WhatsApp, Telegram, Instagram, Gmail) tanpa pernah mengirim balasan otomatis."

    override val parameters: List<ToolParameterSpec> = listOf(
        ToolParameterSpec(
            name = "appName",
            type = "string",
            required = false,
            description = "Nama aplikasi yang ingin diperiksa (contoh: WhatsApp, Telegram, Gmail)"
        ),
        ToolParameterSpec(
            name = "sender",
            type = "string",
            required = false,
            description = "Nama pengirim pesan yang dicari (contoh: Dimas)"
        ),
        ToolParameterSpec(
            name = "onlyImportant",
            type = "boolean",
            required = false,
            description = "Set true jika hanya ingin memeriksa notifikasi penting (HIGH / URGENT)"
        ),
        ToolParameterSpec(
            name = "readDetail",
            type = "boolean",
            required = false,
            description = "Set true jika user meminta untuk membacakan isi pesan lengkap"
        )
    )

    override val requiredPermissions: Set<CapkidiPermission> =
        setOf(CapkidiPermission.NOTIFICATION_LISTENER)

    override suspend fun execute(arguments: Map<String, Any?>): ToolResult {
        if (permissionChecker != null &&
            !permissionChecker.isGranted(CapkidiPermission.NOTIFICATION_LISTENER)
        ) {
            return ToolResult(
                success = false,
                toolName = name,
                userMessage = "Notification access diperlukan agar Capkidi dapat membaca notification.",
                error = ToolErrorType.NOTIFICATION_ACCESS_REQUIRED,
                missingPermission = CapkidiPermission.NOTIFICATION_LISTENER
            )
        }

        val appFilter = arguments["appName"]?.toString()?.trim()?.takeIf { it.isNotEmpty() }
        val senderFilter = arguments["sender"]?.toString()?.trim()?.takeIf { it.isNotEmpty() }
        val onlyImportant = when (val raw = arguments["onlyImportant"]) {
            is Boolean -> raw
            is String -> raw.equals("true", ignoreCase = true)
            else -> false
        }
        val readDetail = when (val raw = arguments["readDetail"]) {
            is Boolean -> raw
            is String -> raw.equals("true", ignoreCase = true)
            else -> false
        }

        val outcome = notificationManager.queryNotifications(
            appFilter = appFilter,
            senderFilter = senderFilter,
            onlyImportant = onlyImportant,
            readDetail = readDetail
        )

        return if (outcome.found) {
            val top = outcome.matchedItems.first()
            ToolResult(
                success = true,
                toolName = name,
                data = mapOf(
                    "count" to outcome.matchedItems.size,
                    "topAppName" to top.appName,
                    "topSender" to top.title,
                    "topPriority" to top.priority.displayName,
                    "usedAiAnalysis" to outcome.usedAiAnalysis
                ),
                userMessage = outcome.userMessage
            )
        } else {
            ToolResult(
                success = false,
                toolName = name,
                data = mapOf("count" to 0),
                userMessage = outcome.userMessage,
                error = ToolErrorType.NOTIFICATION_NOT_FOUND
            )
        }
    }
}
