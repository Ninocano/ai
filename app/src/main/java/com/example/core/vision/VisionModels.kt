package com.example.core.vision

import com.example.core.ai.ProviderType
import com.example.core.ai.SlotPriority
import com.example.core.tools.ToolErrorType

enum class VisionState(val displayName: String) {
    IDLE("IDLE"),
    CAMERA_OPEN("CAMERA_OPEN"),
    IMAGE_CAPTURED_PREVIEW("IMAGE_CAPTURED_PREVIEW"),
    COMPRESSING("COMPRESSING"),
    ANALYZING("ANALYZING"),
    COMPLETED("COMPLETED"),
    ERROR("ERROR")
}

class CapturedImageDraft(
    jpegBytes: ByteArray,
    val width: Int,
    val height: Int,
    val originalSizeBytes: Int,
    val compressedSizeBytes: Int,
    val capturedAtMillis: Long = System.currentTimeMillis(),
    val sourceLabel: String = "CameraX"
) {
    private var internalBytes: ByteArray? = jpegBytes.copyOf()

    val isCleared: Boolean
        get() = internalBytes == null

    fun peekBytes(): ByteArray? = internalBytes?.copyOf()

    fun clearBytes() {
        internalBytes?.fill(0)
        internalBytes = null
    }
}

data class ImageCompressionResult(
    val success: Boolean,
    val jpegBytes: ByteArray = ByteArray(0),
    val width: Int = 0,
    val height: Int = 0,
    val originalSizeBytes: Int = 0,
    val compressedSizeBytes: Int = 0,
    val errorType: ToolErrorType? = null,
    val errorMessage: String? = null
)

data class VisionAnalysisReport(
    val success: Boolean,
    val prompt: String,
    val responseText: String,
    val provider: ProviderType? = null,
    val model: String = "",
    val slotUsed: SlotPriority? = null,
    val latencyMs: Long = 0L,
    val compressedSizeBytes: Int = 0,
    val errorType: ToolErrorType? = null,
    val errorMessage: String? = null,
    val timestampMillis: Long = System.currentTimeMillis()
)
