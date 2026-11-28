package com.example.data.voice

import android.app.KeyguardManager
import android.content.Context

/**
 * Helper for lock-screen voice behavior (STEP 4).
 *
 * When the device is on the lock screen:
 * - Basic voice commands and questions (e.g., asking time, alarm, timer, flashlight, media pause)
 *   are permitted when `MainActivity` is shown over the lock screen (`showWhenLocked="true"`).
 * - Sensitive actions (e.g., modifying security settings or opening private apps) require
 *   unlocking the device first.
 */
class LockScreenVoiceHelper(
    private val context: Context
) {
    fun isDeviceLocked(): Boolean {
        val keyguardManager = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        return keyguardManager?.isKeyguardLocked == true
    }

    fun isCommandSensitiveOnLockScreen(commandText: String): Boolean {
        val lower = commandText.trim().lowercase()
        val sensitiveKeywords = listOf(
            "hapus",
            "delete",
            "api key",
            "password",
            "buka whatsapp",
            "buka pesan",
            "buka email",
            "pengaturan keamanan"
        )
        return sensitiveKeywords.any { lower.contains(it) }
    }
}
