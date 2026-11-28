package com.example.core.tools

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout

/**
 * Safely validates and executes a [ToolCall] against [ToolRegistry] and [PermissionChecker].
 *
 * Execution steps:
 * 1. Receive [ToolCall]
 * 2. Verify tool exists in [ToolRegistry] (blocks arbitrary/unregistered commands)
 * 3. Validate parameters via [CapkidiTool.validateArguments]
 * 4. Check required permissions via [PermissionChecker]
 * 5. Run [CapkidiTool.execute] with timeout protection
 * 6. Catch and normalize any error into a structured [ToolResult]
 */
class ToolExecutor(
    private val toolRegistry: ToolRegistry,
    private val permissionChecker: PermissionChecker
) {

    suspend fun execute(
        toolCall: ToolCall,
        incomingIntentLabel: String = "ACTION",
        timeoutMs: Long = 10_000L
    ): ToolResult {
        val startMs = System.currentTimeMillis()
        val normalizedName = toolCall.toolName.trim().uppercase()

        // 1. Lookup tool in whitelist registry
        val tool = toolRegistry.getTool(normalizedName)
        if (tool == null) {
            val elapsed = System.currentTimeMillis() - startMs
            val invalidToolResult = ToolResult(
                success = false,
                toolName = normalizedName.ifBlank { "UNKNOWN_TOOL" },
                userMessage = "Tool '$normalizedName' tidak dikenali atau tidak terdaftar di CAPKIDI.",
                error = ToolErrorType.INVALID_TOOL,
                executionTimeMs = elapsed
            )
            SafeToolLogger.logExecution(
                incomingIntent = incomingIntentLabel,
                selectedTool = normalizedName,
                arguments = toolCall.arguments,
                permissionState = "N/A",
                executionTimeMs = elapsed,
                result = invalidToolResult
            )
            return invalidToolResult
        }

        // 2. Validate arguments
        val validationError = tool.validateArguments(toolCall.arguments)
        if (validationError != null) {
            val elapsed = System.currentTimeMillis() - startMs
            val invalidArgResult = ToolResult(
                success = false,
                toolName = tool.name,
                userMessage = validationError,
                error = ToolErrorType.INVALID_ARGUMENT,
                executionTimeMs = elapsed
            )
            SafeToolLogger.logExecution(
                incomingIntent = incomingIntentLabel,
                selectedTool = tool.name,
                arguments = toolCall.arguments,
                permissionState = "VALIDATED_FAILED",
                executionTimeMs = elapsed,
                result = invalidArgResult
            )
            return invalidArgResult
        }

        // 3. Check required permissions before executing
        val missingPermission = tool.requiredPermissions.firstOrNull { perm ->
            !permissionChecker.isGranted(perm)
        }
        if (missingPermission != null) {
            val elapsed = System.currentTimeMillis() - startMs
            val specificErrorType = when {
                missingPermission == CapkidiPermission.NOTIFICATION_LISTENER ->
                    ToolErrorType.NOTIFICATION_ACCESS_REQUIRED
                tool.name == "ANALYZE_IMAGE" && missingPermission == CapkidiPermission.CAMERA ->
                    ToolErrorType.CAMERA_PERMISSION_REQUIRED
                else -> ToolErrorType.PERMISSION_REQUIRED
            }
            val permResult = ToolResult(
                success = false,
                toolName = tool.name,
                userMessage = missingPermission.requiredMessage,
                error = specificErrorType,
                missingPermission = missingPermission,
                executionTimeMs = elapsed
            )
            SafeToolLogger.logExecution(
                incomingIntent = incomingIntentLabel,
                selectedTool = tool.name,
                arguments = toolCall.arguments,
                permissionState = "MISSING:${missingPermission.name}",
                executionTimeMs = elapsed,
                result = permResult
            )
            return permResult
        }

        val permissionStateLabel = if (tool.requiredPermissions.isEmpty()) {
            "NONE_REQUIRED"
        } else {
            "GRANTED:${tool.requiredPermissions.joinToString(",") { it.name }}"
        }

        // 4. Execute tool with timeout & error normalization
        val rawResult = try {
            withTimeout(timeoutMs) {
                tool.execute(toolCall.arguments)
            }
        } catch (te: TimeoutCancellationException) {
            ToolResult(
                success = false,
                toolName = tool.name,
                userMessage = "Waktu eksekusi ${tool.name} habis (timeout).",
                error = ToolErrorType.TIMEOUT
            )
        } catch (ce: CancellationException) {
            val elapsed = System.currentTimeMillis() - startMs
            val cancelledResult = ToolResult(
                success = false,
                toolName = tool.name,
                userMessage = "Eksekusi ${tool.name} dibatalkan.",
                error = ToolErrorType.CANCELLED,
                executionTimeMs = elapsed
            )
            SafeToolLogger.logExecution(
                incomingIntent = incomingIntentLabel,
                selectedTool = tool.name,
                arguments = toolCall.arguments,
                permissionState = permissionStateLabel,
                executionTimeMs = elapsed,
                result = cancelledResult
            )
            throw ce
        } catch (e: Exception) {
            ToolResult(
                success = false,
                toolName = tool.name,
                userMessage = "Gagal menjalankan ${tool.name}: ${e.message ?: "kesalahan sistem"}",
                error = ToolErrorType.EXECUTION_FAILED
            )
        }

        val totalElapsed = System.currentTimeMillis() - startMs
        val finalResult = rawResult.copy(executionTimeMs = totalElapsed)

        SafeToolLogger.logExecution(
            incomingIntent = incomingIntentLabel,
            selectedTool = tool.name,
            arguments = toolCall.arguments,
            permissionState = permissionStateLabel,
            executionTimeMs = totalElapsed,
            result = finalResult
        )

        return finalResult
    }
}
