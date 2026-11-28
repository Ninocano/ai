package com.example.service.floating

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings

/**
 * Helper for checking and requesting Android Overlay (`SYSTEM_ALERT_WINDOW`) permission
 * required by CAPKIDI's floating assistant window.
 */
object FloatingOverlayPermissionHelper {

    /**
     * Checks whether the user has granted the "Display over other apps" permission.
     */
    fun canDrawOverlays(context: Context): Boolean {
        return Settings.canDrawOverlays(context)
    }

    /**
     * Builds an Intent to open the system "Display over other apps" settings screen
     * for this package.
     */
    fun createManageOverlayPermissionIntent(context: Context): Intent {
        return Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${context.packageName}")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }
}
