package com.example.data.tools

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.AlarmClock
import com.example.MainActivity
import com.example.core.tools.CapkidiPermission
import com.example.core.tools.CapkidiTool
import com.example.core.tools.ToolErrorType
import com.example.core.tools.ToolParameterSpec
import com.example.core.tools.ToolResult
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * CREATE_ALARM tool implementation using Android [AlarmManager] (and system [AlarmClock] when available).
 *
 * Handles:
 * - AM/PM and Indonesian time-of-day modifiers ("pagi", "siang", "sore", "malam")
 * - 24-hour format (0..23)
 * - Past time rollover to next occurrence (tomorrow)
 */
class CreateAlarmTool(
    private val context: Context
) : CapkidiTool {

    override val name: String = "CREATE_ALARM"
    override val description: String =
        "Membuat alarm Android pada jam dan menit tertentu (format 24 jam atau AM/PM)."
    override val parameters: List<ToolParameterSpec> = listOf(
        ToolParameterSpec("hour", "integer", required = true, description = "Jam alarm (0-23)"),
        ToolParameterSpec("minute", "integer", required = false, description = "Menit alarm (0-59)"),
        ToolParameterSpec("label", "string", required = false, description = "Label alarm"),
        ToolParameterSpec("period", "string", required = false, description = "AM/PM atau pagi/siang/sore/malam")
    )
    override val requiredPermissions: Set<CapkidiPermission> = emptySet()

    override fun validateArguments(arguments: Map<String, Any?>): String? {
        val rawHour = parseIntArg(arguments["hour"])
            ?: return "Parameter 'hour' (jam) wajib diisi dengan angka."
        val period = arguments["period"]?.toString()?.trim()?.lowercase().orEmpty()
        val normalizedHour = normalizeHour(rawHour, period)
        if (normalizedHour !in 0..23) {
            return "Parameter 'hour' harus berada di antara 0 hingga 23."
        }
        val minute = parseIntArg(arguments["minute"]) ?: 0
        if (minute !in 0..59) {
            return "Parameter 'minute' harus berada di antara 0 hingga 59."
        }
        return null
    }

    override suspend fun execute(arguments: Map<String, Any?>): ToolResult {
        val rawHour = parseIntArg(arguments["hour"]) ?: return ToolResult(
            success = false,
            toolName = name,
            userMessage = "Parameter jam alarm tidak valid.",
            error = ToolErrorType.INVALID_ARGUMENT
        )
        val minute = (parseIntArg(arguments["minute"]) ?: 0).coerceIn(0, 59)
        val period = arguments["period"]?.toString()?.trim()?.lowercase().orEmpty()
        val hour24 = normalizeHour(rawHour, period)
        val label = arguments["label"]?.toString()?.trim()?.takeIf { it.isNotEmpty() }
            ?: "Alarm Capkidi"

        val now = Calendar.getInstance()
        val targetTime = computeNextOccurrence(now, hour24, minute)
        val rolledToTomorrow = targetTime.get(Calendar.DAY_OF_YEAR) != now.get(Calendar.DAY_OF_YEAR) ||
            targetTime.get(Calendar.YEAR) != now.get(Calendar.YEAR)

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
            ?: return ToolResult(
                success = false,
                toolName = name,
                userMessage = "Layanan AlarmManager tidak tersedia di perangkat ini.",
                error = ToolErrorType.NOT_SUPPORTED
            )

        val triggerAtMillis = targetTime.timeInMillis
        val requestCode = (hour24 * 60 + minute) + 10_000

        val receiverIntent = Intent(context, CapkidiAlarmReceiver::class.java).apply {
            putExtra(CapkidiAlarmReceiver.EXTRA_TYPE, "ALARM")
            putExtra(CapkidiAlarmReceiver.EXTRA_LABEL, label)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            receiverIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        var scheduledViaAlarmManager = false
        try {
            val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                alarmManager.canScheduleExactAlarms()
            } else {
                true
            }

            if (canExact) {
                val showIntent = Intent(context, MainActivity::class.java)
                val showPending = PendingIntent.getActivity(
                    context,
                    requestCode,
                    showIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                val clockInfo = AlarmManager.AlarmClockInfo(triggerAtMillis, showPending)
                alarmManager.setAlarmClock(clockInfo, pendingIntent)
            } else {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pendingIntent
                )
            }
            scheduledViaAlarmManager = true
        } catch (_: SecurityException) {
            try {
                alarmManager.set(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
                scheduledViaAlarmManager = true
            } catch (_: Exception) {
            }
        } catch (_: Exception) {
        }

        // Also dispatch system AlarmClock intent in background if a system clock handler exists
        try {
            val clockIntent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
                putExtra(AlarmClock.EXTRA_HOUR, hour24)
                putExtra(AlarmClock.EXTRA_MINUTES, minute)
                putExtra(AlarmClock.EXTRA_MESSAGE, label)
                putExtra(AlarmClock.EXTRA_SKIP_UI, true)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (clockIntent.resolveActivity(context.packageManager) != null) {
                context.startActivity(clockIntent)
            }
        } catch (_: Exception) {
            // System AlarmClock activity is optional when AlarmManager scheduling succeeds
        }

        if (!scheduledViaAlarmManager) {
            return ToolResult(
                success = false,
                toolName = name,
                userMessage = "Maaf, gagal menjadwalkan alarm pada sistem Android.",
                error = ToolErrorType.EXECUTION_FAILED
            )
        }

        val timeFormatted = String.format(Locale.US, "%02d:%02d", hour24, minute)
        val periodLabel = formatIndonesianPeriod(hour24)
        val dayNote = if (rolledToTomorrow) "besok" else "hari ini"
        val fullDateStr = SimpleDateFormat("EEEE, dd MMM yyyy HH:mm", Locale.forLanguageTag("id-ID"))
            .format(Date(triggerAtMillis))

        return ToolResult(
            success = true,
            toolName = name,
            data = mapOf(
                "hour" to hour24,
                "minute" to minute,
                "label" to label,
                "formattedTime" to timeFormatted,
                "period" to periodLabel,
                "dayOccurrence" to dayNote,
                "nextOccurrenceFormatted" to fullDateStr,
                "triggerAtMillis" to triggerAtMillis
            ),
            userMessage = "Alarm jam $timeFormatted $periodLabel ($dayNote) dengan label '$label' berhasil dibuat."
        )
    }

    companion object {
        fun normalizeHour(rawHour: Int, period: String): Int {
            val p = period.trim().lowercase()
            return when {
                rawHour in 1..11 && (p == "pm" || p == "sore" || p == "malam") -> rawHour + 12
                rawHour == 12 && (p == "am" || p == "pagi" || p == "dini hari") -> 0
                rawHour == 12 && (p == "pm" || p == "siang") -> 12
                else -> rawHour
            }
        }

        fun computeNextOccurrence(now: Calendar, hour24: Int, minute: Int): Calendar {
            val target = (now.clone() as Calendar).apply {
                set(Calendar.HOUR_OF_DAY, hour24)
                set(Calendar.MINUTE, minute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            if (!target.after(now)) {
                target.add(Calendar.DAY_OF_YEAR, 1)
            }
            return target
        }

        fun formatIndonesianPeriod(hour24: Int): String = when (hour24) {
            in 4..10 -> "pagi"
            in 11..14 -> "siang"
            in 15..18 -> "sore"
            else -> "malam"
        }
    }
}

/**
 * CREATE_TIMER tool implementation using Android [AlarmManager] and [AlarmClock.ACTION_SET_TIMER].
 */
class CreateTimerTool(
    private val context: Context
) : CapkidiTool {

    override val name: String = "CREATE_TIMER"
    override val description: String =
        "Membuat timer hitung mundur Android dengan durasi dan satuan waktu (detik, menit, jam)."
    override val parameters: List<ToolParameterSpec> = listOf(
        ToolParameterSpec("duration", "integer", required = true, description = "Durasi angka (> 0)"),
        ToolParameterSpec("unit", "string", required = false, description = "seconds / minutes / hours"),
        ToolParameterSpec("label", "string", required = false, description = "Label timer")
    )
    override val requiredPermissions: Set<CapkidiPermission> = emptySet()

    override fun validateArguments(arguments: Map<String, Any?>): String? {
        val duration = parseIntArg(arguments["duration"])
            ?: return "Parameter 'duration' wajib diisi dengan angka."
        if (duration <= 0) {
            return "Durasi timer harus lebih besar dari 0."
        }
        return null
    }

    override suspend fun execute(arguments: Map<String, Any?>): ToolResult {
        val duration = parseIntArg(arguments["duration"]) ?: return ToolResult(
            success = false,
            toolName = name,
            userMessage = "Durasi timer tidak valid.",
            error = ToolErrorType.INVALID_ARGUMENT
        )
        val rawUnit = arguments["unit"]?.toString()?.trim()?.lowercase() ?: "minutes"
        val label = arguments["label"]?.toString()?.trim()?.takeIf { it.isNotEmpty() }
            ?: "Timer Capkidi"

        val (totalSeconds, unitDisplay) = when {
            rawUnit.startsWith("sec") || rawUnit.startsWith("det") || rawUnit == "s" ->
                duration to "detik"
            rawUnit.startsWith("hour") || rawUnit.startsWith("jam") || rawUnit == "h" ->
                (duration * 3600) to "jam"
            else ->
                (duration * 60) to "menit"
        }

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
            ?: return ToolResult(
                success = false,
                toolName = name,
                userMessage = "Layanan AlarmManager tidak tersedia di perangkat ini.",
                error = ToolErrorType.NOT_SUPPORTED
            )

        val triggerAtMillis = System.currentTimeMillis() + (totalSeconds * 1000L)
        val receiverIntent = Intent(context, CapkidiAlarmReceiver::class.java).apply {
            putExtra(CapkidiAlarmReceiver.EXTRA_TYPE, "TIMER")
            putExtra(CapkidiAlarmReceiver.EXTRA_LABEL, label)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            20_000 + (totalSeconds % 9000),
            receiverIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        var scheduled = false
        try {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAtMillis,
                pendingIntent
            )
            scheduled = true
        } catch (_: Exception) {
            try {
                alarmManager.set(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
                scheduled = true
            } catch (_: Exception) {
            }
        }

        // Also attempt system AlarmClock timer intent if available
        try {
            val timerIntent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
                putExtra(AlarmClock.EXTRA_LENGTH, totalSeconds)
                putExtra(AlarmClock.EXTRA_MESSAGE, label)
                putExtra(AlarmClock.EXTRA_SKIP_UI, true)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (timerIntent.resolveActivity(context.packageManager) != null) {
                context.startActivity(timerIntent)
            }
        } catch (_: Exception) {
        }

        if (!scheduled) {
            return ToolResult(
                success = false,
                toolName = name,
                userMessage = "Gagal menjadwalkan timer pada sistem Android.",
                error = ToolErrorType.EXECUTION_FAILED
            )
        }

        return ToolResult(
            success = true,
            toolName = name,
            data = mapOf(
                "duration" to duration,
                "unit" to unitDisplay,
                "totalSeconds" to totalSeconds,
                "label" to label,
                "triggerAtMillis" to triggerAtMillis
            ),
            userMessage = "Timer selama $duration $unitDisplay ('$label') berhasil dijalankan."
        )
    }
}

/**
 * CREATE_REMINDER tool implementation using Android [AlarmManager].
 */
class CreateReminderTool(
    private val context: Context
) : CapkidiTool {

    override val name: String = "CREATE_REMINDER"
    override val description: String =
        "Membuat pengingat (reminder) terjadwal dengan pesan tertentu."
    override val parameters: List<ToolParameterSpec> = listOf(
        ToolParameterSpec("title", "string", required = true, description = "Isi pengingat"),
        ToolParameterSpec("minutesFromNow", "integer", required = false, description = "Menit dari sekarang")
    )
    override val requiredPermissions: Set<CapkidiPermission> = emptySet()

    override fun validateArguments(arguments: Map<String, Any?>): String? {
        val title = arguments["title"]?.toString()?.trim().orEmpty()
        if (title.isEmpty()) {
            return "Parameter 'title' (isi pengingat) wajib diisi."
        }
        return null
    }

    override suspend fun execute(arguments: Map<String, Any?>): ToolResult {
        val title = arguments["title"]?.toString()?.trim().orEmpty()
        val minutes = (parseIntArg(arguments["minutesFromNow"]) ?: 15).coerceAtLeast(1)

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
            ?: return ToolResult(
                success = false,
                toolName = name,
                userMessage = "Layanan AlarmManager tidak tersedia.",
                error = ToolErrorType.NOT_SUPPORTED
            )

        val triggerAtMillis = System.currentTimeMillis() + (minutes * 60_000L)
        val receiverIntent = Intent(context, CapkidiAlarmReceiver::class.java).apply {
            putExtra(CapkidiAlarmReceiver.EXTRA_TYPE, "REMINDER")
            putExtra(CapkidiAlarmReceiver.EXTRA_LABEL, title)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            30_000 + (title.hashCode() and 0x0FFF),
            receiverIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return try {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAtMillis,
                pendingIntent
            )
            ToolResult(
                success = true,
                toolName = name,
                data = mapOf(
                    "title" to title,
                    "minutesFromNow" to minutes,
                    "triggerAtMillis" to triggerAtMillis
                ),
                userMessage = "Pengingat '$title' berhasil dijadwalkan untuk $minutes menit ke depan."
            )
        } catch (e: Exception) {
            ToolResult(
                success = false,
                toolName = name,
                userMessage = "Gagal menjadwalkan pengingat: ${e.message ?: "kesalahan sistem"}",
                error = ToolErrorType.EXECUTION_FAILED
            )
        }
    }
}

internal fun parseIntArg(raw: Any?): Int? {
    return when (raw) {
        is Number -> raw.toInt()
        is String -> raw.trim().toDoubleOrNull()?.toInt()
        else -> null
    }
}
