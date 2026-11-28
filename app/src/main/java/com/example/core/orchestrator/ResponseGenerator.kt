package com.example.core.orchestrator

import com.example.core.tools.ToolErrorType
import com.example.core.tools.ToolResult

/**
 * Generates natural, conversational CAPKIDI assistant responses from a [ToolResult] (STEPS 3–7).
 *
 * Honesty Rule:
 * NEVER claims an action succeeded if [ToolResult.success] is `false`.
 */
class ResponseGenerator {

    fun generateFromToolResult(result: ToolResult): String {
        if (result.success) {
            return when (result.toolName) {
                "CREATE_ALARM" -> {
                    val time = result.data["formattedTime"] ?: ""
                    val period = result.data["period"] ?: ""
                    val day = result.data["dayOccurrence"] ?: ""
                    "Siap, alarm jam $time $period ($day) sudah gue pasang."
                }
                "CREATE_TIMER" -> {
                    val duration = result.data["duration"] ?: ""
                    val unit = result.data["unit"] ?: "menit"
                    "Siap, timer $duration $unit sudah gue mulai."
                }
                "CREATE_REMINDER" -> {
                    val title = result.data["title"] ?: ""
                    val mins = result.data["minutesFromNow"] ?: 15
                    "Siap, pengingat '$title' untuk $mins menit lagi sudah dibuat."
                }
                "GET_TIME" -> result.userMessage
                "OPEN_APP" -> {
                    val app = result.data["appName"] ?: "aplikasi"
                    "Siap, membuka $app sekarang."
                }
                "FLASHLIGHT_ON" -> "Siap, senter sudah dinyalakan."
                "FLASHLIGHT_OFF" -> "Siap, senter sudah dimatikan."
                "MEDIA_PLAY" -> "Siap, pemutaran media dilanjutkan."
                "MEDIA_PAUSE" -> "Siap, musik sudah dijeda."
                "MEDIA_NEXT" -> "Siap, berpindah ke lagu berikutnya."
                "MEDIA_PREVIOUS" -> "Siap, kembali ke lagu sebelumnya."
                "MEDIA_VOLUME_UP" -> result.userMessage
                "MEDIA_VOLUME_DOWN" -> result.userMessage
                "MEDIA_SET_VOLUME" -> result.userMessage
                "GET_CURRENT_MEDIA" -> result.userMessage
                "READ_NOTIFICATIONS" -> result.userMessage
                "ANALYZE_IMAGE" -> result.userMessage
                "WEB_SEARCH" -> result.userMessage
                "NEWS_SEARCH" -> result.userMessage
                "GET_WEATHER" -> result.userMessage
                "RESEARCH" -> result.userMessage
                "REAL_TIME_QUERY" -> result.userMessage
                "MEMORY_SAVE" -> result.userMessage
                "MEMORY_QUERY" -> result.userMessage
                "MEMORY_UPDATE" -> result.userMessage
                else -> "Siap! ${result.userMessage}"
            }
        }

        // Failure handling: strictly truthful to what failed on Android
        return when (result.error) {
            ToolErrorType.PERMISSION_REQUIRED ->
                "Maaf, gue belum bisa menjalankan perintah ini. ${result.userMessage}"
            ToolErrorType.NOTIFICATION_ACCESS_REQUIRED ->
                result.userMessage
            ToolErrorType.NOTIFICATION_NOT_FOUND ->
                result.userMessage
            ToolErrorType.MEDIA_SESSION_NOT_FOUND ->
                result.userMessage
            ToolErrorType.MEDIA_COMMAND_UNSUPPORTED ->
                "Maaf, ${result.userMessage}"
            ToolErrorType.CAMERA_PERMISSION_REQUIRED ->
                result.userMessage
            ToolErrorType.CAMERA_UNAVAILABLE ->
                "Maaf, ${result.userMessage}"
            ToolErrorType.IMAGE_CAPTURE_FAILED ->
                result.userMessage
            ToolErrorType.VISION_UNSUPPORTED ->
                result.userMessage
            ToolErrorType.VISION_ANALYSIS_FAILED ->
                "Maaf, analisis gambar gagal: ${result.userMessage}"
            ToolErrorType.IMAGE_TOO_LARGE ->
                "Maaf, ${result.userMessage}"
            ToolErrorType.NETWORK_ERROR ->
                result.userMessage
            ToolErrorType.SEARCH_FAILED ->
                "Maaf, ${result.userMessage}"
            ToolErrorType.NO_SEARCH_RESULTS ->
                result.userMessage
            ToolErrorType.WEATHER_FAILED ->
                "Maaf, ${result.userMessage}"
            ToolErrorType.LOCATION_UNAVAILABLE ->
                result.userMessage
            ToolErrorType.RESEARCH_FAILED ->
                "Maaf, ${result.userMessage}"
            ToolErrorType.MEMORY_DISABLED ->
                result.userMessage
            ToolErrorType.MEMORY_NOT_FOUND ->
                result.userMessage
            ToolErrorType.DATABASE_ERROR ->
                "Maaf, ${result.userMessage}"
            ToolErrorType.API_LIMIT ->
                "Maaf, batas kuota API (Rate Limit) tercapai: ${result.userMessage}"
            ToolErrorType.PROVIDER_ERROR ->
                "Maaf, terjadi gangguan pada provider layanan: ${result.userMessage}"
            ToolErrorType.NOT_FOUND ->
                "Maaf, ${result.userMessage}"
            ToolErrorType.NOT_SUPPORTED -> {
                if (result.userMessage == "Tool belum tersedia.") {
                    "Tool belum tersedia."
                } else {
                    "Maaf, ${result.userMessage}"
                }
            }
            ToolErrorType.INVALID_ARGUMENT ->
                "Maaf, parameter perintah belum tepat: ${result.userMessage}"
            ToolErrorType.INVALID_TOOL ->
                "Maaf, tool yang diminta tidak terdaftar di sistem keamanan CAPKIDI."
            ToolErrorType.TIMEOUT ->
                "Maaf, waktu eksekusi tool habis (timeout)."
            ToolErrorType.CANCELLED ->
                "Perintah dibatalkan."
            else ->
                "Maaf, perintah gagal dijalankan: ${result.userMessage}"
        }
    }
}
