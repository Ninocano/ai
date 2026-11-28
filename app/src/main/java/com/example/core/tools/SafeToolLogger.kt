package com.example.core.tools

import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Audit log entry for a single tool execution inside CAPKIDI Step 3.
 *
 * Strictly records:
 * - incomingIntent
 * - selectedTool
 * - sanitizedArguments
 * - permissionState
 * - executionTimeMs
 * - success / errorType
 *
 * Never records API keys, authentication headers, sensitive notification contents, or private data.
 */
data class SafeToolLogEntry(
    val timestampMs: Long,
    val incomingIntent: String,
    val selectedTool: String,
    val argumentsSummary: String,
    val permissionState: String,
    val executionTimeMs: Long,
    val success: Boolean,
    val resultSummary: String,
    val errorType: String? = null
)

object SafeToolLogger {
    private const val TAG = "CapkidiSafeTool"
    private const val MAX_ENTRIES = 50

    private val _recentLogs = MutableStateFlow<List<SafeToolLogEntry>>(emptyList())
    val recentLogs: StateFlow<List<SafeToolLogEntry>> = _recentLogs.asStateFlow()

    fun logExecution(
        incomingIntent: String,
        selectedTool: String,
        arguments: Map<String, Any?>,
        permissionState: String,
        executionTimeMs: Long,
        result: ToolResult
    ) {
        val safeArgs = sanitizeArguments(arguments)
        val entry = SafeToolLogEntry(
            timestampMs = System.currentTimeMillis(),
            incomingIntent = incomingIntent,
            selectedTool = selectedTool,
            argumentsSummary = safeArgs,
            permissionState = permissionState,
            executionTimeMs = executionTimeMs,
            success = result.success,
            resultSummary = result.userMessage.take(120),
            errorType = result.error?.name
        )

        _recentLogs.value = (listOf(entry) + _recentLogs.value).take(MAX_ENTRIES)

        val logLine = buildString {
            append("intent=").append(entry.incomingIntent)
            append(" tool=").append(entry.selectedTool)
            append(" args=").append(entry.argumentsSummary)
            append(" perm=").append(entry.permissionState)
            append(" timeMs=").append(entry.executionTimeMs)
            append(" success=").append(entry.success)
            if (entry.errorType != null) {
                append(" error=").append(entry.errorType)
            }
        }
        try {
            Log.i(TAG, logLine)
        } catch (_: Exception) {
            // Ignored in local unit tests when android.util.Log is not mocked
        }
    }

    fun clearLogs() {
        _recentLogs.value = emptyList()
    }

    private fun sanitizeArguments(arguments: Map<String, Any?>): String {
        if (arguments.isEmpty()) return "{}"
        return arguments.entries.joinToString(prefix = "{", postfix = "}") { (k, v) ->
            val keyLower = k.lowercase()
            val safeValue = when {
                keyLower.contains("key") || keyLower.contains("token") || keyLower.contains("secret") ->
                    "[REDACTED]"
                v == null -> "null"
                else -> v.toString().replace(Regex("sk-[A-Za-z0-9_-]+"), "[REDACTED]").take(48)
            }
            "$k=$safeValue"
        }
    }
}
