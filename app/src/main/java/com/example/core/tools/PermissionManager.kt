package com.example.core.tools

import android.Manifest
import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat

/**
 * Central permission checker and settings intent factory for CAPKIDI Android tools.
 *
 * Permissions are never requested silently in the background. If a tool requires a permission
 * that is not currently granted, [ToolExecutor] returns a [ToolResult] with
 * `error = ToolErrorType.PERMISSION_REQUIRED` and a clear user-facing message.
 */
interface PermissionChecker {
    fun isGranted(permission: CapkidiPermission): Boolean
}

class PermissionManager(
    private val context: Context
) : PermissionChecker {

    override fun isGranted(permission: CapkidiPermission): Boolean {
        return when (permission) {
            CapkidiPermission.CAMERA -> {
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.CAMERA
                ) == PackageManager.PERMISSION_GRANTED
            }

            CapkidiPermission.MICROPHONE -> {
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.RECORD_AUDIO
                ) == PackageManager.PERMISSION_GRANTED
            }

            CapkidiPermission.OVERLAY -> {
                Settings.canDrawOverlays(context)
            }

            CapkidiPermission.EXACT_ALARM -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    val alarmManager =
                        context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
                    alarmManager?.canScheduleExactAlarms() ?: true
                } else {
                    true
                }
            }

            CapkidiPermission.NOTIFICATION_LISTENER -> {
                val enabledListeners = Settings.Secure.getString(
                    context.contentResolver,
                    "enabled_notification_listeners"
                ).orEmpty()
                enabledListeners.contains(context.packageName)
            }

            CapkidiPermission.LOCATION -> {
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                ) == PackageManager.PERMISSION_GRANTED
            }
        }
    }

    /**
     * Checks all [permissions] and returns the first missing [CapkidiPermission], or `null` if all are granted.
     */
    fun findFirstMissingPermission(permissions: Set<CapkidiPermission>): CapkidiPermission? {
        return permissions.firstOrNull { !isGranted(it) }
    }

    /**
     * Builds an [Intent] to open the appropriate Android system settings screen for [permission].
     */
    fun createSettingsIntent(permission: CapkidiPermission): Intent {
        return when (permission) {
            CapkidiPermission.OVERLAY -> Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:${context.packageName}")
            )

            CapkidiPermission.EXACT_ALARM -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    Intent(
                        Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                        Uri.parse("package:${context.packageName}")
                    )
                } else {
                    createAppDetailsIntent()
                }
            }

            CapkidiPermission.NOTIFICATION_LISTENER -> Intent(
                Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS
            )

            CapkidiPermission.CAMERA,
            CapkidiPermission.MICROPHONE,
            CapkidiPermission.LOCATION -> createAppDetailsIntent()
        }.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    private fun createAppDetailsIntent(): Intent {
        return Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:${context.packageName}")
        )
    }
}
