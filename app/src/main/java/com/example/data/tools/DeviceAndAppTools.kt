package com.example.data.tools

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.provider.MediaStore
import android.provider.Settings
import com.example.core.tools.CapkidiPermission
import com.example.core.tools.CapkidiTool
import com.example.core.tools.ToolErrorType
import com.example.core.tools.ToolParameterSpec
import com.example.core.tools.ToolResult
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * GET_TIME tool implementation using Android system clock and timezone.
 */
class GetTimeTool : CapkidiTool {
    override val name: String = "GET_TIME"
    override val description: String =
        "Mengambil waktu saat ini, tanggal lengkap, dan zona waktu sistem Android."
    override val parameters: List<ToolParameterSpec> = emptyList()
    override val requiredPermissions: Set<CapkidiPermission> = emptySet()

    override suspend fun execute(arguments: Map<String, Any?>): ToolResult {
        val now = Date()
        val timeZone = TimeZone.getDefault()
        val localeId = Locale.forLanguageTag("id-ID")

        val timeFormat = SimpleDateFormat("HH:mm:ss", localeId)
        val shortTimeFormat = SimpleDateFormat("HH:mm", localeId)
        val dateFormat = SimpleDateFormat("EEEE, dd MMMM yyyy", localeId)

        val currentTime = timeFormat.format(now)
        val shortTime = shortTimeFormat.format(now)
        val currentDate = dateFormat.format(now)
        val tzId = timeZone.id
        val tzDisplay = timeZone.getDisplayName(false, TimeZone.SHORT, localeId)

        return ToolResult(
            success = true,
            toolName = name,
            data = mapOf(
                "currentTime" to currentTime,
                "shortTime" to shortTime,
                "date" to currentDate,
                "timezone" to tzId,
                "timezoneDisplay" to tzDisplay
            ),
            userMessage = "Sekarang pukul $shortTime ($tzDisplay) pada hari $currentDate (Zona waktu: $tzId)."
        )
    }
}

/**
 * OPEN_APP tool implementation.
 * Resolves installed launchable apps by packageName or human-friendly app name
 * (e.g. "Chrome", "YouTube", "Settings", "Calculator") and launches them legally via PackageManager.
 * Returns a clear ToolErrorType.NOT_FOUND failure if the app is not installed.
 */
class OpenAppTool(
    private val context: Context
) : CapkidiTool {

    override val name: String = "OPEN_APP"
    override val description: String =
        "Membuka aplikasi Android yang sudah terinstall berdasarkan nama aplikasi atau packageName."
    override val parameters: List<ToolParameterSpec> = listOf(
        ToolParameterSpec(
            name = "appName",
            type = "string",
            required = true,
            description = "Nama aplikasi atau packageName (contoh: Chrome atau com.android.chrome)"
        )
    )
    override val requiredPermissions: Set<CapkidiPermission> = emptySet()

    override fun validateArguments(arguments: Map<String, Any?>): String? {
        val target = (arguments["appName"] ?: arguments["packageName"])?.toString()?.trim().orEmpty()
        if (target.isEmpty()) {
            return "Parameter 'appName' atau 'packageName' wajib diisi."
        }
        return null
    }

    override suspend fun execute(arguments: Map<String, Any?>): ToolResult {
        val target = (arguments["appName"] ?: arguments["packageName"])?.toString()?.trim().orEmpty()
        val pm = context.packageManager
        val lowerTarget = target.lowercase()

        // 1. Handle built-in system Settings shortcut gracefully if requested
        if (lowerTarget == "settings" || lowerTarget == "pengaturan" || lowerTarget == "setelan") {
            return try {
                val intent = Intent(Settings.ACTION_SETTINGS).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                ToolResult(
                    success = true,
                    toolName = name,
                    data = mapOf("appName" to target, "resolvedPackage" to "com.android.settings"),
                    userMessage = "Berhasil membuka aplikasi Pengaturan."
                )
            } catch (_: Exception) {
                ToolResult(
                    success = false,
                    toolName = name,
                    userMessage = "Gagal membuka aplikasi Pengaturan.",
                    error = ToolErrorType.EXECUTION_FAILED
                )
            }
        }

        // 2. Direct package name lookup + common alias lookup
        val candidatePackages = mutableListOf<String>()
        if (target.contains(".")) {
            candidatePackages.add(target)
        }
        KNOWN_APP_PACKAGES[lowerTarget]?.let { candidatePackages.addAll(it) }

        for (pkg in candidatePackages) {
            val launchIntent = pm.getLaunchIntentForPackage(pkg)
            if (launchIntent != null) {
                return launchWithIntent(launchIntent, target, pkg)
            }
        }

        // 3. Search all installed launcher activities by visible label or package substring
        val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolveInfos = try {
            pm.queryIntentActivities(mainIntent, 0)
        } catch (_: Exception) {
            emptyList()
        }

        val matchedInfo = resolveInfos.firstOrNull { info ->
            val label = info.loadLabel(pm)?.toString()?.trim()?.lowercase().orEmpty()
            val pkg = info.activityInfo?.packageName?.lowercase().orEmpty()
            label == lowerTarget ||
                label.contains(lowerTarget) ||
                pkg == lowerTarget ||
                pkg.endsWith(".$lowerTarget")
        }

        if (matchedInfo != null) {
            val matchedPkg = matchedInfo.activityInfo.packageName
            val matchedLabel = matchedInfo.loadLabel(pm)?.toString() ?: target
            val launchIntent = pm.getLaunchIntentForPackage(matchedPkg)
            if (launchIntent != null) {
                return launchWithIntent(launchIntent, matchedLabel, matchedPkg)
            }
        }

        return ToolResult(
            success = false,
            toolName = name,
            data = mapOf("requestedApp" to target),
            userMessage = "Aplikasi '$target' tidak ditemukan atau belum terinstall di perangkat ini.",
            error = ToolErrorType.NOT_FOUND
        )
    }

    private fun launchWithIntent(
        launchIntent: Intent,
        displayAppName: String,
        resolvedPackage: String
    ): ToolResult {
        return try {
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(launchIntent)
            ToolResult(
                success = true,
                toolName = name,
                data = mapOf(
                    "appName" to displayAppName,
                    "resolvedPackage" to resolvedPackage
                ),
                userMessage = "Berhasil membuka aplikasi $displayAppName."
            )
        } catch (e: Exception) {
            ToolResult(
                success = false,
                toolName = name,
                data = mapOf("appName" to displayAppName, "resolvedPackage" to resolvedPackage),
                userMessage = "Gagal membuka aplikasi $displayAppName: ${e.message ?: "kesalahan sistem"}",
                error = ToolErrorType.EXECUTION_FAILED
            )
        }
    }

    companion object {
        private val KNOWN_APP_PACKAGES: Map<String, List<String>> = mapOf(
            "chrome" to listOf("com.android.chrome", "com.chrome.beta", "com.chrome.dev"),
            "google chrome" to listOf("com.android.chrome"),
            "youtube" to listOf("com.google.android.youtube"),
            "gmail" to listOf("com.google.android.gm"),
            "maps" to listOf("com.google.android.apps.maps"),
            "google maps" to listOf("com.google.android.apps.maps"),
            "whatsapp" to listOf("com.whatsapp"),
            "spotify" to listOf("com.spotify.music"),
            "calculator" to listOf("com.google.android.calculator", "com.android.calculator2"),
            "kalkulator" to listOf("com.google.android.calculator", "com.android.calculator2"),
            "clock" to listOf("com.google.android.deskclock", "com.android.deskclock"),
            "jam" to listOf("com.google.android.deskclock", "com.android.deskclock"),
            "calendar" to listOf("com.google.android.calendar", "com.android.calendar"),
            "kalender" to listOf("com.google.android.calendar", "com.android.calendar"),
            "files" to listOf("com.google.android.documentsui", "com.android.documentsui"),
            "phone" to listOf("com.google.android.dialer", "com.android.dialer"),
            "telepon" to listOf("com.google.android.dialer", "com.android.dialer"),
            "messages" to listOf("com.google.android.apps.messaging", "com.android.messaging"),
            "pesan" to listOf("com.google.android.apps.messaging", "com.android.messaging"),
            "capkidi" to listOf("com.aistudio.capkidi.kxmpzq", "com.example")
        )
    }
}

/**
 * Shared helper for FLASHLIGHT_ON and FLASHLIGHT_OFF using Android [CameraManager] torch API.
 * Checks hardware flash availability and handles devices without a flashlight honestly.
 */
object FlashlightController {

    fun setTorch(
        context: Context,
        toolName: String,
        turnOn: Boolean
    ): ToolResult {
        val pm = context.packageManager
        val hasFlashFeature = pm.hasSystemFeature(PackageManager.FEATURE_CAMERA_FLASH)

        val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
            ?: return ToolResult(
                success = false,
                toolName = toolName,
                userMessage = "Layanan CameraManager tidak tersedia di perangkat ini.",
                error = ToolErrorType.NOT_SUPPORTED
            )

        return try {
            val torchCameraId = cameraManager.cameraIdList.firstOrNull { id ->
                val characteristics = cameraManager.getCameraCharacteristics(id)
                characteristics.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }

            if (torchCameraId == null || !hasFlashFeature) {
                return ToolResult(
                    success = false,
                    toolName = toolName,
                    data = mapOf("hasFlashHardware" to false),
                    userMessage = "Perangkat ini tidak memiliki lampu senter (flashlight).",
                    error = ToolErrorType.NOT_SUPPORTED
                )
            }

            cameraManager.setTorchMode(torchCameraId, turnOn)
            val actionLabel = if (turnOn) "dinyalakan" else "dimatikan"
            ToolResult(
                success = true,
                toolName = toolName,
                data = mapOf(
                    "cameraId" to torchCameraId,
                    "torchEnabled" to turnOn
                ),
                userMessage = "Senter berhasil $actionLabel."
            )
        } catch (_: SecurityException) {
            ToolResult(
                success = false,
                toolName = toolName,
                userMessage = CapkidiPermission.CAMERA.requiredMessage,
                error = ToolErrorType.PERMISSION_REQUIRED,
                missingPermission = CapkidiPermission.CAMERA
            )
        } catch (e: Exception) {
            ToolResult(
                success = false,
                toolName = toolName,
                userMessage = "Gagal mengubah status senter: ${e.message ?: "perangkat tidak mendukung"}",
                error = ToolErrorType.EXECUTION_FAILED
            )
        }
    }
}

class FlashlightOnTool(
    private val context: Context
) : CapkidiTool {
    override val name: String = "FLASHLIGHT_ON"
    override val description: String = "Menyalakan lampu senter (flashlight/torch) perangkat Android."
    override val parameters: List<ToolParameterSpec> = emptyList()
    override val requiredPermissions: Set<CapkidiPermission> = emptySet()

    override suspend fun execute(arguments: Map<String, Any?>): ToolResult {
        return FlashlightController.setTorch(context, name, turnOn = true)
    }
}

class FlashlightOffTool(
    private val context: Context
) : CapkidiTool {
    override val name: String = "FLASHLIGHT_OFF"
    override val description: String = "Mematikan lampu senter (flashlight/torch) perangkat Android."
    override val parameters: List<ToolParameterSpec> = emptyList()
    override val requiredPermissions: Set<CapkidiPermission> = emptySet()

    override suspend fun execute(arguments: Map<String, Any?>): ToolResult {
        return FlashlightController.setTorch(context, name, turnOn = false)
    }
}

/**
 * LAUNCH_CAMERA tool implementation requiring [CapkidiPermission.CAMERA].
 */
class LaunchCameraTool(
    private val context: Context
) : CapkidiTool {
    override val name: String = "LAUNCH_CAMERA"
    override val description: String = "Membuka aplikasi kamera perangkat Android."
    override val parameters: List<ToolParameterSpec> = emptyList()
    override val requiredPermissions: Set<CapkidiPermission> = setOf(CapkidiPermission.CAMERA)

    override suspend fun execute(arguments: Map<String, Any?>): ToolResult {
        return try {
            val intent = Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (intent.resolveActivity(context.packageManager) != null) {
                context.startActivity(intent)
                ToolResult(
                    success = true,
                    toolName = name,
                    userMessage = "Kamera berhasil dibuka."
                )
            } else {
                ToolResult(
                    success = false,
                    toolName = name,
                    userMessage = "Tidak ada aplikasi kamera yang ditemukan di perangkat ini.",
                    error = ToolErrorType.NOT_FOUND
                )
            }
        } catch (e: Exception) {
            ToolResult(
                success = false,
                toolName = name,
                userMessage = "Gagal membuka kamera: ${e.message ?: "kesalahan sistem"}",
                error = ToolErrorType.EXECUTION_FAILED
            )
        }
    }
}
