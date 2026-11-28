package com.example.data.tools

import com.example.core.tools.CapkidiPermission
import com.example.core.tools.CapkidiTool
import com.example.core.tools.PermissionChecker
import com.example.core.tools.ToolErrorType
import com.example.core.tools.ToolParameterSpec
import com.example.core.tools.ToolResult
import com.example.core.vision.VisionController

class AnalyzeImageTool(
    private val visionController: VisionController,
    private val permissionChecker: PermissionChecker? = null
) : CapkidiTool {
    override val name: String = "ANALYZE_IMAGE"
    override val description: String =
        "Menganalisis gambar yang telah diambil dan dikonfirmasi user melalui kamera menggunakan Vision AI."
    override val requiredPermissions: Set<CapkidiPermission> = setOf(CapkidiPermission.CAMERA)
    override val parameters: List<ToolParameterSpec> = listOf(
        ToolParameterSpec(
            name = "prompt",
            type = "string",
            required = false,
            description = "Pertanyaan atau instruksi analisis gambar (contoh: Ini apa?, Baca dokumen ini)"
        )
    )

    override suspend fun execute(arguments: Map<String, Any?>): ToolResult {
        val hasCameraPerm = permissionChecker?.isGranted(CapkidiPermission.CAMERA)
            ?: visionController.isCameraPermissionGranted()
        if (!hasCameraPerm) {
            return ToolResult(
                success = false,
                toolName = name,
                data = mapOf("requiredPermission" to CapkidiPermission.CAMERA.name),
                userMessage = CapkidiPermission.CAMERA.requiredMessage,
                error = ToolErrorType.CAMERA_PERMISSION_REQUIRED,
                missingPermission = CapkidiPermission.CAMERA
            )
        }

        val prompt = arguments["prompt"]?.toString()?.trim()?.takeIf { it.isNotEmpty() }
            ?: "Jelaskan isi gambar ini secara ringkas dan akurat dalam bahasa Indonesia."

        val draft = visionController.currentDraft.value
        if (draft == null || draft.isCleared) {
            visionController.openCamera()
            return ToolResult(
                success = false,
                toolName = name,
                data = mapOf(
                    "visionState" to visionController.state.value.name,
                    "prompt" to prompt,
                    "requiresUserCaptureConfirmation" to true
                ),
                userMessage = "Kamera siap dibuka. Silakan ambil foto dan konfirmasi analisis di layar Vision.",
                error = ToolErrorType.IMAGE_CAPTURE_FAILED
            )
        }

        val report = visionController.confirmAndAnalyze(prompt)
        return if (report.success) {
            ToolResult(
                success = true,
                toolName = name,
                data = buildMap {
                    put("prompt", report.prompt)
                    put("response", report.responseText)
                    report.provider?.let { put("provider", it.displayName) }
                    if (report.model.isNotBlank()) put("model", report.model)
                    report.slotUsed?.let { put("slot", it.displayName) }
                    put("latencyMs", report.latencyMs)
                    put("compressedSizeBytes", report.compressedSizeBytes)
                },
                userMessage = report.responseText
            )
        } else {
            ToolResult(
                success = false,
                toolName = name,
                data = buildMap {
                    put("prompt", report.prompt)
                    report.provider?.let { put("provider", it.displayName) }
                    if (report.model.isNotBlank()) put("model", report.model)
                },
                userMessage = report.errorMessage ?: "Gagal menganalisis gambar.",
                error = report.errorType ?: ToolErrorType.VISION_ANALYSIS_FAILED
            )
        }
    }
}
