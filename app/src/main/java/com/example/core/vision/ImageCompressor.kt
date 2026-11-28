package com.example.core.vision

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import com.example.core.tools.ToolErrorType
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

object ImageCompressor {
    const val MAX_DIMENSION_PX = 1600
    const val DEFAULT_JPEG_QUALITY = 85
    const val MIN_JPEG_QUALITY = 65
    const val MAX_IMAGE_BYTES = 4 * 1024 * 1024 // 4 MB limit after compression

    fun compressJpegBytes(
        rawBytes: ByteArray,
        maxDimensionPx: Int = MAX_DIMENSION_PX,
        jpegQuality: Int = DEFAULT_JPEG_QUALITY,
        maxAllowedBytes: Int = MAX_IMAGE_BYTES
    ): ImageCompressionResult {
        if (rawBytes.isEmpty()) {
            return ImageCompressionResult(
                success = false,
                errorType = ToolErrorType.IMAGE_CAPTURE_FAILED,
                errorMessage = "Data gambar kosong atau gagal diambil dari kamera."
            )
        }

        val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size)
            ?: return ImageCompressionResult(
                success = false,
                originalSizeBytes = rawBytes.size,
                errorType = ToolErrorType.IMAGE_CAPTURE_FAILED,
                errorMessage = "Format gambar tidak valid atau gagal didekode."
            )

        return try {
            compressBitmap(
                bitmap = decoded,
                originalSizeBytes = rawBytes.size,
                maxDimensionPx = maxDimensionPx,
                jpegQuality = jpegQuality,
                maxAllowedBytes = maxAllowedBytes
            )
        } finally {
            decoded.recycle()
        }
    }

    fun compressBitmap(
        bitmap: Bitmap,
        originalSizeBytes: Int = bitmap.byteCount,
        maxDimensionPx: Int = MAX_DIMENSION_PX,
        jpegQuality: Int = DEFAULT_JPEG_QUALITY,
        maxAllowedBytes: Int = MAX_IMAGE_BYTES
    ): ImageCompressionResult {
        val srcWidth = bitmap.width.coerceAtLeast(1)
        val srcHeight = bitmap.height.coerceAtLeast(1)
        val largestSide = max(srcWidth, srcHeight)

        val scaledBitmap = if (largestSide > maxDimensionPx) {
            val ratio = maxDimensionPx.toFloat() / largestSide.toFloat()
            val targetWidth = (srcWidth * ratio).roundToInt().coerceAtLeast(1)
            val targetHeight = (srcHeight * ratio).roundToInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(bitmap, targetWidth, targetHeight, true)
        } else {
            bitmap
        }

        try {
            var currentQuality = jpegQuality.coerceIn(MIN_JPEG_QUALITY, 95)
            var outputBytes: ByteArray

            do {
                val stream = ByteArrayOutputStream()
                scaledBitmap.compress(Bitmap.CompressFormat.JPEG, currentQuality, stream)
                outputBytes = stream.toByteArray()
                currentQuality -= 10
            } while (outputBytes.size > maxAllowedBytes && currentQuality >= MIN_JPEG_QUALITY)

            if (outputBytes.size > maxAllowedBytes) {
                return ImageCompressionResult(
                    success = false,
                    width = scaledBitmap.width,
                    height = scaledBitmap.height,
                    originalSizeBytes = originalSizeBytes,
                    compressedSizeBytes = outputBytes.size,
                    errorType = ToolErrorType.IMAGE_TOO_LARGE,
                    errorMessage = "Ukuran gambar (${outputBytes.size / 1024} KB) melebihi batas maksimum pengiriman (${maxAllowedBytes / 1024} KB)."
                )
            }

            return ImageCompressionResult(
                success = true,
                jpegBytes = outputBytes,
                width = scaledBitmap.width,
                height = scaledBitmap.height,
                originalSizeBytes = originalSizeBytes,
                compressedSizeBytes = outputBytes.size
            )
        } finally {
            if (scaledBitmap !== bitmap) {
                scaledBitmap.recycle()
            }
        }
    }

    /**
     * Generates a clean, legible sample document/object card bitmap for CameraX preview fallback
     * or automated Vision testing when physical camera hardware is unavailable.
     */
    fun createSampleCaptureBitmap(label: String = "CAPKIDI VISION DOCUMENT"): Bitmap {
        val width = 960
        val height = 640
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.rgb(20, 24, 33))

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(56, 189, 248)
            style = Paint.Style.STROKE
            strokeWidth = 6f
        }
        canvas.drawRect(32f, 32f, width - 32f, height - 32f, borderPaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 36f
            isFakeBoldText = true
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(203, 213, 225)
            textSize = 26f
        }

        canvas.drawText(label, 72f, 120f, titlePaint)
        canvas.drawText("Invoice #CK-2026-05", 72f, 190f, bodyPaint)
        canvas.drawText("Item: Smart Desk Lamp Pro", 72f, 245f, bodyPaint)
        canvas.drawText("Total: Rp 450.000", 72f, 300f, bodyPaint)
        canvas.drawText("Status: PAID / LUNAS", 72f, 355f, bodyPaint)
        return bitmap
    }
}
