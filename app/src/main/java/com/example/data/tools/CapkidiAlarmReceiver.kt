package com.example.data.tools

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log

/**
 * BroadcastReceiver triggered by Android [android.app.AlarmManager] when a CAPKIDI alarm,
 * timer, or reminder reaches its scheduled time.
 */
class CapkidiAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val type = intent?.getStringExtra(EXTRA_TYPE) ?: "ALARM"
        val label = intent?.getStringExtra(EXTRA_LABEL) ?: "Capkidi"
        try {
            Log.i("CapkidiAlarmReceiver", "Triggered $type: $label")
        } catch (_: Exception) {
        }
    }

    companion object {
        const val EXTRA_TYPE = "extra_capkidi_alarm_type"
        const val EXTRA_LABEL = "extra_capkidi_alarm_label"
    }
}
