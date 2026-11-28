package com.example.service.notification

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.example.core.notification.NotificationIntelligenceManager
import com.example.core.notification.SupportedNotificationApp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Android [NotificationListenerService] for CAPKIDI (STEP 5).
 *
 * Security & Privacy Guarantees:
 * - Strictly READ-ONLY: Never invokes any `RemoteInput` or `PendingIntent` to auto-reply or send messages.
 * - Lightweight & Event-Driven: Filters notifications immediately via [NotificationIntelligenceManager.isAppAllowed]
 *   before parsing or storing in ephemeral memory.
 * - Never writes notification content to Logcat or permanent disk storage.
 */
class CapkidiNotificationListenerService : NotificationListenerService() {

    companion object {
        private val _isServiceConnected = MutableStateFlow(false)
        val isServiceConnected: StateFlow<Boolean> = _isServiceConnected.asStateFlow()

        @Volatile
        var intelligenceManager: NotificationIntelligenceManager? = null

        fun componentName(context: Context): ComponentName {
            return ComponentName(context, CapkidiNotificationListenerService::class.java)
        }
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        _isServiceConnected.value = true
    }

    override fun onListenerDisconnected() {
        _isServiceConnected.value = false
        super.onListenerDisconnected()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        val pkg = sbn.packageName ?: return
        // Ignore our own foreground service notifications
        if (pkg == applicationContext.packageName) return

        val manager = intelligenceManager ?: return
        val resolvedAppName = resolveAppLabel(pkg)

        // Fast local filter: if app is OFF in Settings, drop immediately
        if (!manager.isAppAllowed(pkg, resolvedAppName)) {
            return
        }

        val notification = sbn.notification ?: return
        val extras = notification.extras ?: return

        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim()
            ?: extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)?.toString()?.trim()
            ?: resolvedAppName

        val content = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim()
            ?: extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim()
            ?: ""

        if (content.isEmpty()) return

        val category = notification.category ?: "message"
        val conversationId = sbn.tag ?: notification.group

        manager.onNotificationPosted(
            id = sbn.key ?: "${pkg}_${sbn.id}_${sbn.postTime}",
            packageName = pkg,
            appName = resolvedAppName,
            title = title,
            content = content,
            timestamp = sbn.postTime.takeIf { it > 0L } ?: System.currentTimeMillis(),
            category = category,
            conversationId = conversationId
        )
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        val key = sbn?.key ?: return
        intelligenceManager?.onNotificationRemoved(key)
    }

    private fun resolveAppLabel(packageName: String): String {
        SupportedNotificationApp.fromPackageOrName(packageName)?.let {
            return it.displayName
        }
        return try {
            val pm = applicationContext.packageManager
            val info = pm.getApplicationInfo(packageName, 0)
            pm.getApplicationLabel(info).toString()
        } catch (_: PackageManager.NameNotFoundException) {
            packageName.substringAfterLast('.').replaceFirstChar { it.uppercase() }
        }
    }
}
