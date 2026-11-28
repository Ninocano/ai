package com.example.feature.vision_test

import android.Manifest
import android.graphics.BitmapFactory
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.ai.AICategory
import com.example.core.vision.ImageCompressor
import com.example.core.vision.VisionController
import com.example.core.vision.VisionState
import com.example.ui.theme.CapkidiBackground
import com.example.ui.theme.CapkidiCoralError
import com.example.ui.theme.CapkidiCyan
import com.example.ui.theme.CapkidiEmerald
import com.example.ui.theme.CapkidiIndigo
import com.example.ui.theme.CapkidiSurface
import com.example.ui.theme.CapkidiSurfaceBorder
import com.example.ui.theme.CapkidiSurfaceElevated
import com.example.ui.theme.CapkidiTextMuted
import com.example.ui.theme.CapkidiTextPrimary
import com.example.ui.theme.CapkidiTextSecondary
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VisionTestScreen(
    visionController: VisionController,
    onNavigateBack: () -> Unit,
    onNavigateToVisionModels: (AICategory) -> Unit = {}
) {
    BackHandler(onBack = onNavigateBack)

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    val visionState by visionController.state.collectAsStateWithLifecycle()
    val currentDraft by visionController.currentDraft.collectAsStateWithLifecycle()
    val lastReport by visionController.lastReport.collectAsStateWithLifecycle()
    val statusMessage by visionController.statusMessage.collectAsStateWithLifecycle()

    var promptText by remember { mutableStateOf("Ini apa? Jelaskan isi gambar ini secara ringkas.") }
    var imageCaptureRef by remember { mutableStateOf<ImageCapture?>(null) }
    var cameraBindError by remember { mutableStateOf<String?>(null) }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            visionController.openCamera()
        }
    }

    val previewBitmap = remember(currentDraft) {
        val bytes = currentDraft?.peekBytes()
        if (bytes != null && bytes.isNotEmpty()) {
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
        } else {
            null
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = CapkidiBackground,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "VISION TEST",
                            style = MaterialTheme.typography.headlineSmall,
                            color = CapkidiTextPrimary
                        )
                        Text(
                            text = "Step 5 • CameraX Capture, Preview, Compression & Vision AI",
                            style = MaterialTheme.typography.bodySmall,
                            color = CapkidiTextMuted
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("vision_test_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = "Back",
                            tint = CapkidiTextPrimary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = CapkidiBackground
                )
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .widthIn(max = 600.dp),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // 1. CAMERA CONTROLS & PREVIEW CARD
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = CapkidiSurface,
                    border = BorderStroke(1.dp, CapkidiSurfaceBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Outlined.CameraAlt,
                                    contentDescription = null,
                                    tint = CapkidiCyan,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "CAMERAX PIPELINE",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = CapkidiCyan
                                )
                            }
                            Text(
                                text = "State: ${visionState.displayName}",
                                style = MaterialTheme.typography.labelMedium,
                                color = CapkidiEmerald
                            )
                        }

                        Text(
                            text = statusMessage,
                            style = MaterialTheme.typography.bodyMedium,
                            color = CapkidiTextSecondary
                        )

                        // CameraX PreviewView when CAMERA_OPEN
                        if (visionState == VisionState.CAMERA_OPEN && visionController.isCameraPermissionGranted()) {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(220.dp),
                                shape = RoundedCornerShape(16.dp),
                                color = Color.Black,
                                border = BorderStroke(1.dp, CapkidiCyan.copy(alpha = 0.5f))
                            ) {
                                AndroidView(
                                    modifier = Modifier.fillMaxSize(),
                                    factory = { ctx ->
                                        val previewView = PreviewView(ctx).apply {
                                            layoutParams = ViewGroup.LayoutParams(
                                                ViewGroup.LayoutParams.MATCH_PARENT,
                                                ViewGroup.LayoutParams.MATCH_PARENT
                                            )
                                        }
                                        val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                                        cameraProviderFuture.addListener({
                                            runCatching {
                                                val cameraProvider = cameraProviderFuture.get()
                                                val preview = Preview.Builder().build().also {
                                                    it.setSurfaceProvider(previewView.surfaceProvider)
                                                }
                                                val imageCapture = ImageCapture.Builder()
                                                    .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                                                    .build()
                                                imageCaptureRef = imageCapture
                                                cameraProvider.unbindAll()
                                                cameraProvider.bindToLifecycle(
                                                    lifecycleOwner,
                                                    CameraSelector.DEFAULT_BACK_CAMERA,
                                                    preview,
                                                    imageCapture
                                                )
                                                cameraBindError = null
                                            }.onFailure { err ->
                                                cameraBindError = err.message
                                            }
                                        }, ContextCompat.getMainExecutor(ctx))
                                        previewView
                                    }
                                )
                            }
                        }

                        // Captured Image Preview waiting for User Confirmation
                        if (previewBitmap != null) {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(200.dp),
                                shape = RoundedCornerShape(16.dp),
                                color = CapkidiSurfaceElevated,
                                border = BorderStroke(1.dp, CapkidiEmerald.copy(alpha = 0.6f))
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Image(
                                        bitmap = previewBitmap,
                                        contentDescription = "Captured Image Preview",
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Fit
                                    )
                                }
                            }
                            currentDraft?.let { draft ->
                                Text(
                                    text = "Preview siap dikonfirmasi: ${draft.width}x${draft.height} px • Compressed: ${draft.compressedSizeBytes / 1024} KB (Sumber: ${draft.sourceLabel})",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = CapkidiEmerald
                                )
                            }
                        }

                        // Action Buttons: OPEN CAMERA, CAPTURE, ANALYZE IMAGE
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = {
                                    if (!visionController.isCameraPermissionGranted()) {
                                        visionController.openCamera()
                                        cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                    } else {
                                        visionController.openCamera()
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("vision_open_camera_button"),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = CapkidiCyan,
                                    contentColor = Color(0xFF04131D)
                                )
                            ) {
                                Text("OPEN CAMERA", fontWeight = FontWeight.Bold)
                            }

                            Button(
                                onClick = {
                                    if (!visionController.isCameraPermissionGranted()) {
                                        visionController.openCamera()
                                        return@Button
                                    }
                                    val captureUseCase = imageCaptureRef
                                    if (captureUseCase != null && cameraBindError == null) {
                                        val tempFile = File.createTempFile(
                                            "capkidi_vision_",
                                            ".jpg",
                                            context.cacheDir
                                        )
                                        visionController.registerTempFile(tempFile)
                                        val outputOptions =
                                            ImageCapture.OutputFileOptions.Builder(tempFile).build()
                                        captureUseCase.takePicture(
                                            outputOptions,
                                            ContextCompat.getMainExecutor(context),
                                            object : ImageCapture.OnImageSavedCallback {
                                                override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                                                    val rawBytes = runCatching { tempFile.readBytes() }
                                                        .getOrDefault(ByteArray(0))
                                                    visionController.captureFromBytes(
                                                        rawJpegBytes = rawBytes,
                                                        sourceLabel = "CameraX Hardware"
                                                    )
                                                }

                                                override fun onError(exception: ImageCaptureException) {
                                                    // Fallback to sample document capture on emulator without physical camera feed
                                                    val sample = ImageCompressor.createSampleCaptureBitmap()
                                                    visionController.captureFromBitmap(
                                                        bitmap = sample,
                                                        sourceLabel = "CameraX Sample Frame"
                                                    )
                                                }
                                            }
                                        )
                                    } else {
                                        // Emulator / device without active camera feed fallback
                                        val sample = ImageCompressor.createSampleCaptureBitmap()
                                        visionController.captureFromBitmap(
                                            bitmap = sample,
                                            sourceLabel = "CameraX Sample Frame"
                                        )
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("vision_capture_button"),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = CapkidiIndigo,
                                    contentColor = Color.White
                                )
                            ) {
                                Text("CAPTURE", fontWeight = FontWeight.Bold)
                            }
                        }

                        OutlinedTextField(
                            value = promptText,
                            onValueChange = { promptText = it },
                            label = { Text("Vision Prompt (contoh: Ini apa?, Baca dokumen ini)") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("vision_prompt_input"),
                            singleLine = false,
                            maxLines = 3
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = {
                                    scope.launch {
                                        visionController.confirmAndAnalyze(promptText)
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("vision_analyze_button"),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = CapkidiEmerald,
                                    contentColor = Color(0xFF04131D)
                                )
                            ) {
                                Text("ANALYZE IMAGE", fontWeight = FontWeight.Bold)
                            }

                            if (currentDraft != null) {
                                OutlinedButton(
                                    onClick = { visionController.cancelPreview() },
                                    modifier = Modifier.testTag("vision_cancel_preview_button"),
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, CapkidiCoralError)
                                ) {
                                    Text("BATAL", color = CapkidiCoralError)
                                }
                            }
                        }

                        OutlinedButton(
                            onClick = { onNavigateToVisionModels(AICategory.VISION) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("vision_configure_models_button"),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, CapkidiCyan.copy(alpha = 0.5f))
                        ) {
                            Text(
                                text = "Configure Vision AI Models (PRIMARY / FALLBACK / BACKUP)",
                                color = CapkidiCyan
                            )
                        }
                    }
                }
            }

            // 2. VISION TELEMETRY CARD (Provider, Model, Latency, Response, Status)
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("vision_telemetry_card"),
                    shape = RoundedCornerShape(20.dp),
                    color = CapkidiSurfaceElevated,
                    border = BorderStroke(1.dp, CapkidiCyan.copy(alpha = 0.35f))
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "VISION AI TELEMETRY",
                            style = MaterialTheme.typography.labelLarge,
                            color = CapkidiCyan
                        )
                        val report = lastReport
                        Text(
                            text = "Provider: ${report?.provider?.displayName ?: "-"}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = CapkidiTextPrimary
                        )
                        Text(
                            text = "Model: ${report?.model?.ifBlank { "-" } ?: "-"} ${report?.slotUsed?.let { "(${it.displayName})" } ?: ""}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = CapkidiTextPrimary
                        )
                        Text(
                            text = "Latency: ${report?.latencyMs ?: 0L} ms • Compressed Size: ${(report?.compressedSizeBytes ?: 0) / 1024} KB",
                            style = MaterialTheme.typography.bodyMedium,
                            color = CapkidiTextSecondary
                        )
                        Text(
                            text = "Status: ${if (report == null) visionState.displayName else if (report.success) "SUCCESS" else "FAILED (${report.errorType?.name ?: "ERROR"})"}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (report?.success == true) CapkidiEmerald else if (report != null) CapkidiCoralError else CapkidiTextSecondary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Response: ${report?.responseText ?: "Belum ada analisis gambar yang dijalankan."}",
                            style = MaterialTheme.typography.bodyLarge,
                            color = CapkidiTextPrimary
                        )
                    }
                }
            }
        }
    }
}
