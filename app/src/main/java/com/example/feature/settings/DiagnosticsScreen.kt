package com.example.feature.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.model.OrbState
import com.example.core.ui.CapkidiOrb
import com.example.service.floating.CapkidiFloatingService
import com.example.service.floating.FloatingOverlayPermissionHelper
import com.example.ui.theme.CapkidiBackground
import com.example.ui.theme.CapkidiCoralError
import com.example.ui.theme.CapkidiCyan
import com.example.ui.theme.CapkidiEmerald
import com.example.ui.theme.CapkidiSurface
import com.example.ui.theme.CapkidiSurfaceBorder
import com.example.ui.theme.CapkidiSurfaceElevated
import com.example.ui.theme.CapkidiTextMuted
import com.example.ui.theme.CapkidiTextPrimary
import com.example.ui.theme.CapkidiTextSecondary

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DiagnosticsScreen(
    onNavigateBack: () -> Unit,
    onNavigateToAITest: () -> Unit,
    onNavigateToToolsTest: () -> Unit,
    onNavigateToVoiceTest: () -> Unit,
    onNavigateToMediaTest: () -> Unit,
    onNavigateToVisionTest: () -> Unit,
    onNavigateToRealTimeTest: () -> Unit,
    onNavigateToMemoryTest: () -> Unit
) {
    BackHandler(onBack = onNavigateBack)

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val isFloatingActive by CapkidiFloatingService.isFloatingActive.collectAsStateWithLifecycle()

    var previewOrbState by remember { mutableStateOf(OrbState.IDLE) }
    var hasOverlayPermission by remember {
        mutableStateOf(FloatingOverlayPermissionHelper.canDrawOverlays(context))
    }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasOverlayPermission = FloatingOverlayPermissionHelper.canDrawOverlays(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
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
                            text = "Developer / Diagnostics",
                            style = MaterialTheme.typography.headlineMedium,
                            color = CapkidiTextPrimary
                        )
                        Text(
                            text = "Subsystem Test Consoles, Orb State Inspector & Overlay Service",
                            style = MaterialTheme.typography.bodyMedium,
                            color = CapkidiTextMuted
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("diagnostics_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = "Back to Settings",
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
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 600.dp),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                // 1. SUBSYSTEM TEST CONSOLES
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        color = CapkidiSurface,
                        border = BorderStroke(1.dp, CapkidiSurfaceBorder)
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.padding(
                                    start = 18.dp,
                                    end = 18.dp,
                                    top = 16.dp,
                                    bottom = 8.dp
                                ),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Science,
                                    contentDescription = null,
                                    tint = CapkidiCyan,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "SUBSYSTEM TEST CONSOLES",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = CapkidiCyan
                                )
                            }

                            DiagnosticsConsoleRow(
                                icon = Icons.Outlined.AutoAwesome,
                                title = "AI Test Console",
                                subtitle = "Test Primary / Fallback / Backup AI routing & latency",
                                testTag = "diag_nav_ai_test",
                                onClick = onNavigateToAITest
                            )
                            DiagnosticsDivider()
                            DiagnosticsConsoleRow(
                                icon = Icons.Outlined.Build,
                                title = "Tools Test Console",
                                subtitle = "MasterOrchestrator natural language -> 26 Android tools",
                                testTag = "diag_nav_tools_test",
                                onClick = onNavigateToToolsTest
                            )
                            DiagnosticsDivider()
                            DiagnosticsConsoleRow(
                                icon = Icons.Outlined.Mic,
                                title = "Voice Test Console",
                                subtitle = "STT, TTS, Wake Word \"Hey Cap\" & end-to-end voice pipeline",
                                testTag = "diag_nav_voice_test",
                                onClick = onNavigateToVoiceTest
                            )
                            DiagnosticsDivider()
                            DiagnosticsConsoleRow(
                                icon = Icons.Outlined.MusicNote,
                                title = "Media & Notification Test",
                                subtitle = "MediaSession transport controls & Notification Intelligence",
                                testTag = "diag_nav_media_test",
                                onClick = onNavigateToMediaTest
                            )
                            DiagnosticsDivider()
                            DiagnosticsConsoleRow(
                                icon = Icons.Outlined.CameraAlt,
                                title = "Vision Test Console",
                                subtitle = "CameraX capture preview & Vision AI multimodal analysis",
                                testTag = "diag_nav_vision_test",
                                onClick = onNavigateToVisionTest
                            )
                            DiagnosticsDivider()
                            DiagnosticsConsoleRow(
                                icon = Icons.Outlined.Public,
                                title = "Real-Time Intelligence Test",
                                subtitle = "Live Web Search, News Search, Open-Meteo Weather & Research",
                                testTag = "diag_nav_realtime_test",
                                onClick = onNavigateToRealTimeTest
                            )
                            DiagnosticsDivider()
                            DiagnosticsConsoleRow(
                                icon = Icons.Outlined.Memory,
                                title = "Memory Management & Test",
                                subtitle = "100% Local Room SQLite memories, facts & preference recall",
                                testTag = "diag_nav_memory_test",
                                onClick = onNavigateToMemoryTest
                            )
                        }
                    }
                }

                // 2. ORB STATE ANIMATION INSPECTOR
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        color = CapkidiSurface,
                        border = BorderStroke(1.dp, CapkidiSurfaceBorder)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.AutoAwesome,
                                    contentDescription = null,
                                    tint = CapkidiCyan,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "ORB ANIMATION STATE INSPECTOR",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = CapkidiCyan
                                )
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            CapkidiOrb(
                                state = previewOrbState,
                                size = 150.dp,
                                onClick = {
                                    previewOrbState = previewOrbState.next()
                                    CapkidiFloatingService.updateFloatingOrbState(previewOrbState)
                                }
                            )

                            Spacer(modifier = Modifier.height(10.dp))

                            Text(
                                text = "${previewOrbState.name} • ${previewOrbState.statusSubtitle}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (previewOrbState == OrbState.ERROR) {
                                    CapkidiCoralError
                                } else {
                                    CapkidiTextSecondary
                                }
                            )

                            Spacer(modifier = Modifier.height(14.dp))

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(
                                    6.dp,
                                    Alignment.CenterHorizontally
                                ),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                OrbState.entries.forEach { stateOption ->
                                    val isSelected = previewOrbState == stateOption
                                    val pillColor = when {
                                        !isSelected -> CapkidiSurfaceElevated
                                        stateOption == OrbState.ERROR -> CapkidiCoralError.copy(alpha = 0.22f)
                                        else -> CapkidiCyan.copy(alpha = 0.20f)
                                    }
                                    val textColor = when {
                                        !isSelected -> CapkidiTextMuted
                                        stateOption == OrbState.ERROR -> CapkidiCoralError
                                        else -> CapkidiCyan
                                    }

                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(pillColor)
                                            .clickable {
                                                previewOrbState = stateOption
                                                CapkidiFloatingService.updateFloatingOrbState(stateOption)
                                            }
                                            .padding(horizontal = 12.dp, vertical = 8.dp)
                                            .testTag("orb_state_pill_${stateOption.name.lowercase()}"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = stateOption.name,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = textColor,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 3. FLOATING OVERLAY SERVICE DIAGNOSTICS
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        color = CapkidiSurface,
                        border = BorderStroke(1.dp, CapkidiSurfaceBorder)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Outlined.Layers,
                                    contentDescription = null,
                                    tint = CapkidiCyan,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "FLOATING OVERLAY DIAGNOSTICS",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = CapkidiCyan
                                )
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            Text(
                                text = if (hasOverlayPermission) {
                                    "Overlay Permission: Granted • Service Active: $isFloatingActive"
                                } else {
                                    "Overlay Permission: Not Granted"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (hasOverlayPermission) CapkidiEmerald else CapkidiCoralError
                            )

                            Spacer(modifier = Modifier.height(12.dp))

                            if (!hasOverlayPermission) {
                                OutlinedButton(
                                    onClick = {
                                        context.startActivity(
                                            FloatingOverlayPermissionHelper
                                                .createManageOverlayPermissionIntent(context)
                                        )
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("diag_grant_overlay_button"),
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, CapkidiCyan)
                                ) {
                                    Text(
                                        text = "Grant Overlay Permission",
                                        color = CapkidiCyan,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            } else {
                                Button(
                                    onClick = {
                                        if (isFloatingActive) {
                                            CapkidiFloatingService.stopFloatingFoundation(context)
                                        } else {
                                            CapkidiFloatingService.startFloatingFoundation(context)
                                        }
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("diag_toggle_floating_service_button"),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (isFloatingActive) CapkidiCoralError else CapkidiCyan,
                                        contentColor = if (isFloatingActive) Color.White else Color(0xFF04131D)
                                    )
                                ) {
                                    Text(
                                        text = if (isFloatingActive) {
                                            "Stop Floating Orb Overlay"
                                        } else {
                                            "Start Floating Orb Overlay"
                                        },
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(20.dp))
                }
            }
        }
    }
}

@Composable
private fun DiagnosticsConsoleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    testTag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 14.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = CapkidiCyan,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(14.dp))
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = CapkidiTextPrimary
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = CapkidiTextSecondary
                )
            }
        }
        Spacer(modifier = Modifier.width(10.dp))
        Icon(
            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
            contentDescription = null,
            tint = CapkidiTextMuted,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun DiagnosticsDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 18.dp),
        thickness = 1.dp,
        color = CapkidiSurfaceBorder.copy(alpha = 0.65f)
    )
}
