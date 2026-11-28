package com.example.core.vision

import android.graphics.Bitmap
import com.example.core.ai.AICategory
import com.example.core.ai.AIEngine
import com.example.core.ai.AIEngineConfigSource
import com.example.core.ai.AIMessage
import com.example.core.ai.AIRequest
import com.example.core.ai.AIResult
import com.example.core.ai.CapabilityInspector
import com.example.core.ai.ModelCapability
import com.example.core.tools.CapkidiPermission
import com.example.core.tools.PermissionChecker
import com.example.core.tools.ToolErrorType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File

class VisionController(
    private val aiEngine: AIEngine,
    private val configSource: AIEngineConfigSource,
    private val permissionChecker: PermissionChecker
) {
    private val _state = MutableStateFlow(VisionState.IDLE)
    val state: StateFlow<VisionState> = _state.asStateFlow()

    private val _currentDraft = MutableStateFlow<CapturedImageDraft?>(null)
    val currentDraft: StateFlow<CapturedImageDraft?> = _currentDraft.asStateFlow()

    private val _lastReport = MutableStateFlow<VisionAnalysisReport?>(null)
    val lastReport: StateFlow<VisionAnalysisReport?> = _lastReport.asStateFlow()

    private val _statusMessage = MutableStateFlow("Kamera belum dibuka.")
    val statusMessage: StateFlow<String> = _statusMessage.asStateFlow()

    private val _visionAnalysisEnabled = MutableStateFlow(true)
    val visionAnalysisEnabled: StateFlow<Boolean> = _visionAnalysisEnabled.asStateFlow()

    private val trackedTempFiles = mutableListOf<File>()

    fun setVisionAnalysisEnabled(enabled: Boolean) {
        _visionAnalysisEnabled.value = enabled
    }

    fun isCameraPermissionGranted(): Boolean {
        return permissionChecker.isGranted(CapkidiPermission.CAMERA)
    }

    /**
     * Explicit user action to open camera preview. Never opens camera in background without user trigger.
     */
    fun openCamera(): VisionAnalysisReport? {
        if (!isCameraPermissionGranted()) {
            val report = VisionAnalysisReport(
                success = false,
                prompt = "",
                responseText = CapkidiPermission.CAMERA.requiredMessage,
                errorType = ToolErrorType.CAMERA_PERMISSION_REQUIRED,
                errorMessage = CapkidiPermission.CAMERA.requiredMessage
            )
            _state.value = VisionState.ERROR
            _lastReport.value = report
            _statusMessage.value = CapkidiPermission.CAMERA.requiredMessage
            return report
        }

        clearTemporaryData()
        _state.value = VisionState.CAMERA_OPEN
        _statusMessage.value = "Kamera aktif. Silakan ambil foto (CAPTURE)."
        return null
    }

    fun registerTempFile(file: File) {
        synchronized(trackedTempFiles) {
            trackedTempFiles.add(file)
        }
    }

    /**
     * Explicit user action to capture a single image and hold it in preview state waiting for user confirmation.
     */
    fun captureFromBytes(
        rawJpegBytes: ByteArray,
        sourceLabel: String = "CameraX",
        maxAllowedBytes: Int = ImageCompressor.MAX_IMAGE_BYTES
    ): ImageCompressionResult {
        if (!isCameraPermissionGranted()) {
            val msg = CapkidiPermission.CAMERA.requiredMessage
            _state.value = VisionState.ERROR
            _statusMessage.value = msg
            return ImageCompressionResult(
                success = false,
                errorType = ToolErrorType.CAMERA_PERMISSION_REQUIRED,
                errorMessage = msg
            )
        }

        _state.value = VisionState.COMPRESSING
        val compression = ImageCompressor.compressJpegBytes(
            rawBytes = rawJpegBytes,
            maxAllowedBytes = maxAllowedBytes
        )
        return handleCompressionResult(compression, sourceLabel)
    }

    fun captureFromBitmap(
        bitmap: Bitmap,
        sourceLabel: String = "CameraX",
        maxAllowedBytes: Int = ImageCompressor.MAX_IMAGE_BYTES
    ): ImageCompressionResult {
        if (!isCameraPermissionGranted()) {
            val msg = CapkidiPermission.CAMERA.requiredMessage
            _state.value = VisionState.ERROR
            _statusMessage.value = msg
            return ImageCompressionResult(
                success = false,
                errorType = ToolErrorType.CAMERA_PERMISSION_REQUIRED,
                errorMessage = msg
            )
        }

        _state.value = VisionState.COMPRESSING
        val compression = ImageCompressor.compressBitmap(
            bitmap = bitmap,
            maxAllowedBytes = maxAllowedBytes
        )
        return handleCompressionResult(compression, sourceLabel)
    }

    private fun handleCompressionResult(
        compression: ImageCompressionResult,
        sourceLabel: String
    ): ImageCompressionResult {
        deleteTrackedTempFiles()
        if (!compression.success) {
            val errorMsg = compression.errorMessage ?: "Gagal memproses foto dari kamera."
            _state.value = VisionState.ERROR
            _statusMessage.value = errorMsg
            _lastReport.value = VisionAnalysisReport(
                success = false,
                prompt = "",
                responseText = errorMsg,
                compressedSizeBytes = compression.compressedSizeBytes,
                errorType = compression.errorType ?: ToolErrorType.IMAGE_CAPTURE_FAILED,
                errorMessage = errorMsg
            )
            return compression
        }

        _currentDraft.value?.clearBytes()
        _currentDraft.value = CapturedImageDraft(
            jpegBytes = compression.jpegBytes,
            width = compression.width,
            height = compression.height,
            originalSizeBytes = compression.originalSizeBytes,
            compressedSizeBytes = compression.compressedSizeBytes,
            sourceLabel = sourceLabel
        )
        _state.value = VisionState.IMAGE_CAPTURED_PREVIEW
        _statusMessage.value =
            "Foto siap dianalisis (${compression.width}x${compression.height}, ${compression.compressedSizeBytes / 1024} KB). Konfirmasi untuk mengirim ke Vision AI."
        return compression
    }

    /**
     * Explicit user confirmation to send the captured preview image to AICategory.VISION.
     * Immediately deletes temporary image buffers and temp files after analysis completes.
     */
    suspend fun confirmAndAnalyze(
        prompt: String = "Jelaskan isi gambar ini secara ringkas dan akurat dalam bahasa Indonesia."
    ): VisionAnalysisReport {
        if (!isCameraPermissionGranted()) {
            val msg = CapkidiPermission.CAMERA.requiredMessage
            val report = VisionAnalysisReport(
                success = false,
                prompt = prompt,
                responseText = msg,
                errorType = ToolErrorType.CAMERA_PERMISSION_REQUIRED,
                errorMessage = msg
            )
            _state.value = VisionState.ERROR
            _lastReport.value = report
            _statusMessage.value = msg
            return report
        }

        if (!_visionAnalysisEnabled.value) {
            val msg = "Vision Analysis sedang dinonaktifkan di Settings."
            val report = VisionAnalysisReport(
                success = false,
                prompt = prompt,
                responseText = msg,
                errorType = ToolErrorType.VISION_UNSUPPORTED,
                errorMessage = msg
            )
            _state.value = VisionState.ERROR
            _lastReport.value = report
            _statusMessage.value = msg
            return report
        }

        val draft = _currentDraft.value
        val imageBytes = draft?.peekBytes()
        if (draft == null || imageBytes == null || imageBytes.isEmpty()) {
            val msg = "Belum ada foto yang diambil. Silakan buka kamera dan ambil foto terlebih dahulu."
            val report = VisionAnalysisReport(
                success = false,
                prompt = prompt,
                responseText = msg,
                errorType = ToolErrorType.IMAGE_CAPTURE_FAILED,
                errorMessage = msg
            )
            _state.value = VisionState.ERROR
            _lastReport.value = report
            _statusMessage.value = msg
            return report
        }

        val visionGroup = configSource.getCategoryGroup(AICategory.VISION)
        val configuredSlots = visionGroup.orderedSlots().filter { it.enabled && it.modelId.isNotBlank() }

        if (configuredSlots.isNotEmpty()) {
            val anySupportsVision = configuredSlots.any { slotCfg ->
                val inferred = CapabilityInspector.inferCapabilitiesFromModelId(
                    modelId = slotCfg.modelId,
                    category = AICategory.VISION
                )
                ModelCapability.IMAGE_INPUT in slotCfg.capabilities &&
                    ModelCapability.IMAGE_INPUT in inferred
            }
            if (!anySupportsVision) {
                clearTemporaryData()
                val msg = "Model tidak mendukung analisis gambar."
                val report = VisionAnalysisReport(
                    success = false,
                    prompt = prompt,
                    responseText = msg,
                    model = configuredSlots.first().modelId,
                    provider = configuredSlots.first().provider,
                    compressedSizeBytes = draft.compressedSizeBytes,
                    errorType = ToolErrorType.VISION_UNSUPPORTED,
                    errorMessage = msg
                )
                _state.value = VisionState.ERROR
                _lastReport.value = report
                _statusMessage.value = msg
                return report
            }
        }

        _state.value = VisionState.ANALYZING
        _statusMessage.value = "Mengirim gambar ke Vision AI..."
        val startMs = System.currentTimeMillis()

        return try {
            val effectivePrompt = prompt.trim().ifBlank {
                "Jelaskan isi gambar ini secara ringkas dan akurat dalam bahasa Indonesia."
            }
            val aiResult = aiEngine.execute(
                AIRequest(
                    category = AICategory.VISION,
                    systemPrompt = "Anda adalah asisten Vision CAPKIDI. Jawab pertanyaan user berdasarkan gambar yang diberikan secara jelas, jujur, dan ringkas dalam bahasa Indonesia.",
                    messages = listOf(
                        AIMessage(
                            role = "user",
                            content = effectivePrompt
                        )
                    ),
                    image = imageBytes
                )
            )
            val elapsed = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)

            when (aiResult) {
                is AIResult.Success -> {
                    val aiResponse = aiResult.response
                    val report = VisionAnalysisReport(
                        success = true,
                        prompt = effectivePrompt,
                        responseText = aiResponse.text.trim(),
                        provider = aiResponse.provider,
                        model = aiResponse.model,
                        slotUsed = aiResponse.usedSlot,
                        latencyMs = if (aiResponse.latencyMs > 0) aiResponse.latencyMs else elapsed,
                        compressedSizeBytes = draft.compressedSizeBytes
                    )
                    _state.value = VisionState.COMPLETED
                    _lastReport.value = report
                    _statusMessage.value = "Analisis gambar selesai."
                    report
                }

                is AIResult.Failure -> {
                    val aiResponse = aiResult.response
                    val rawErrMsg = aiResult.error.userMessage
                    val errorType = if (
                        rawErrMsg.contains("capability", ignoreCase = true) ||
                        rawErrMsg.contains("IMAGE_INPUT", ignoreCase = true) ||
                        rawErrMsg.contains("image input", ignoreCase = true)
                    ) {
                        ToolErrorType.VISION_UNSUPPORTED
                    } else {
                        ToolErrorType.VISION_ANALYSIS_FAILED
                    }
                    val errorMsg = if (errorType == ToolErrorType.VISION_UNSUPPORTED) {
                        "Model tidak mendukung analisis gambar."
                    } else {
                        rawErrMsg.ifBlank { "Gagal menganalisis gambar melalui Vision AI." }
                    }
                    val report = VisionAnalysisReport(
                        success = false,
                        prompt = effectivePrompt,
                        responseText = errorMsg,
                        provider = aiResponse.provider,
                        model = aiResponse.model,
                        slotUsed = aiResponse.usedSlot,
                        latencyMs = if (aiResponse.latencyMs > 0) aiResponse.latencyMs else elapsed,
                        compressedSizeBytes = draft.compressedSizeBytes,
                        errorType = errorType,
                        errorMessage = errorMsg
                    )
                    _state.value = VisionState.ERROR
                    _lastReport.value = report
                    _statusMessage.value = errorMsg
                    report
                }
            }
        } finally {
            // Mandatory privacy rule: wipe temporary captured image bytes & temp files after analysis
            clearTemporaryData()
        }
    }

    fun cancelPreview() {
        clearTemporaryData()
        _state.value = VisionState.IDLE
        _statusMessage.value = "Preview gambar dibatalkan dan file sementara dihapus."
    }

    fun clearTemporaryData() {
        _currentDraft.value?.clearBytes()
        _currentDraft.value = null
        deleteTrackedTempFiles()
    }

    private fun deleteTrackedTempFiles() {
        synchronized(trackedTempFiles) {
            trackedTempFiles.forEach { file ->
                runCatching {
                    if (file.exists()) {
                        file.delete()
                    }
                }
            }
            trackedTempFiles.clear()
        }
    }
}
