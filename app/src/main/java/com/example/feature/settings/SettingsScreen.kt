package com.example.feature.settings

import android.Manifest
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.ai.AICategory
import com.example.core.notification.SupportedNotificationApp
import com.example.core.tools.CapkidiPermission
import com.example.core.tools.PermissionManager
import com.example.service.floating.CapkidiFloatingService
import com.example.service.floating.FloatingAssistantController
import com.example.service.floating.FloatingOverlayPermissionHelper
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
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    permissionManager: PermissionManager? = null,
    floatingAssistantController: FloatingAssistantController? = null,
    onNavigateBack: () -> Unit,
    onNavigateToAIModels: (AICategory) -> Unit = {},
    onNavigateToProviders: () -> Unit = {},
    onNavigateToDiagnostics: () -> Unit = {},
    onNavigateToAITest: () -> Unit = {},
    onNavigateToToolsTest: () -> Unit = {},
    onNavigateToVoiceTest: () -> Unit = {},
    onNavigateToMediaTest: () -> Unit = {},
    onNavigateToVisionTest: () -> Unit = {},
    onNavigateToRealTimeTest: () -> Unit = {},
    onNavigateToMemoryManagement: () -> Unit = {},
    onNavigateToOnboarding: () -> Unit = {},
    onNavigateToResetCapkidi: () -> Unit = {}
) {
    BackHandler(onBack = onNavigateBack)

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val isFloatingRunning by CapkidiFloatingService.isFloatingActive.collectAsStateWithLifecycle()
    val settings = uiState.settings
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var showClearMemoryConfirmDialog by remember { mutableStateOf(false) }
    var showLicensesDialog by remember { mutableStateOf(false) }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val notifGranted = permissionManager?.isGranted(CapkidiPermission.NOTIFICATION_LISTENER) ?: false
        val micGranted = permissionManager?.isGranted(CapkidiPermission.MICROPHONE) ?: false
        val locGranted = permissionManager?.isGranted(CapkidiPermission.LOCATION) ?: false
        viewModel.refreshStep5Permissions(
            notificationAccessGranted = notifGranted,
            cameraPermissionGranted = granted,
            microphonePermissionGranted = micGranted,
            locationPermissionGranted = locGranted
        )
    }

    val microphonePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val notifGranted = permissionManager?.isGranted(CapkidiPermission.NOTIFICATION_LISTENER) ?: false
        val camGranted = permissionManager?.isGranted(CapkidiPermission.CAMERA) ?: false
        val locGranted = permissionManager?.isGranted(CapkidiPermission.LOCATION) ?: false
        viewModel.refreshStep5Permissions(
            notificationAccessGranted = notifGranted,
            cameraPermissionGranted = camGranted,
            microphonePermissionGranted = granted,
            locationPermissionGranted = locGranted
        )
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val notifGranted = permissionManager?.isGranted(CapkidiPermission.NOTIFICATION_LISTENER) ?: false
        val camGranted = permissionManager?.isGranted(CapkidiPermission.CAMERA) ?: false
        val micGranted = permissionManager?.isGranted(CapkidiPermission.MICROPHONE) ?: false
        viewModel.refreshStep5Permissions(
            notificationAccessGranted = notifGranted,
            cameraPermissionGranted = camGranted,
            microphonePermissionGranted = micGranted,
            locationPermissionGranted = granted
        )
    }

    DisposableEffect(lifecycleOwner, context, permissionManager, floatingAssistantController) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val canDraw = FloatingOverlayPermissionHelper.canDrawOverlays(context)
                viewModel.refreshOverlayPermission(canDraw)
                floatingAssistantController?.syncWithSavedSettingsOnResume()
                val notifGranted =
                    permissionManager?.isGranted(CapkidiPermission.NOTIFICATION_LISTENER) ?: false
                val camGranted =
                    permissionManager?.isGranted(CapkidiPermission.CAMERA) ?: false
                val micGranted =
                    permissionManager?.isGranted(CapkidiPermission.MICROPHONE) ?: false
                val locGranted =
                    permissionManager?.isGranted(CapkidiPermission.LOCATION) ?: false
                viewModel.refreshStep5Permissions(
                    notificationAccessGranted = notifGranted,
                    cameraPermissionGranted = camGranted,
                    microphonePermissionGranted = micGranted,
                    locationPermissionGranted = locGranted
                )
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    if (showClearMemoryConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showClearMemoryConfirmDialog = false },
            containerColor = CapkidiSurfaceElevated,
            titleContentColor = CapkidiTextPrimary,
            textContentColor = CapkidiTextSecondary,
            title = {
                Text(
                    text = "Clear All Memory?",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "Tindakan ini akan menghapus seluruh Local Memory dan Conversation Summary yang tersimpan di Room Database secara permanen.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.clearMemory()
                        showClearMemoryConfirmDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CapkidiCoralError,
                        contentColor = Color.White
                    ),
                    modifier = Modifier.testTag("confirm_clear_memory_dialog_button")
                ) {
                    Text("CLEAR ALL MEMORY")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearMemoryConfirmDialog = false }) {
                    Text("Batal", color = CapkidiTextSecondary)
                }
            }
        )
    }

    if (showLicensesDialog) {
        AlertDialog(
            onDismissRequest = { showLicensesDialog = false },
            containerColor = CapkidiSurfaceElevated,
            titleContentColor = CapkidiTextPrimary,
            textContentColor = CapkidiTextSecondary,
            title = {
                Text(
                    text = "Open Source Licenses",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "• Kotlin & Kotlinx Coroutines / Serialization (Apache 2.0)\n" +
                        "• AndroidX Jetpack Compose & Material 3 (Apache 2.0)\n" +
                        "• AndroidX Room SQLite Local Database (Apache 2.0)\n" +
                        "• AndroidX DataStore & CameraX (Apache 2.0)\n" +
                        "• Open-Meteo Real-Time Weather API (CC BY 4.0)",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(onClick = { showLicensesDialog = false }) {
                    Text("Tutup", color = CapkidiCyan)
                }
            }
        )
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
                            text = stringResource(R.string.settings_title),
                            style = MaterialTheme.typography.headlineMedium,
                            color = CapkidiTextPrimary
                        )
                        Text(
                            text = "CAPKIDI Personal AI Assistant • Final v1.0",
                            style = MaterialTheme.typography.bodyMedium,
                            color = CapkidiTextMuted
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("settings_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = "Back to Home",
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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            AnimatedVisibility(visible = uiState.statusBannerMessage != null) {
                uiState.statusBannerMessage?.let { msg ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 600.dp)
                            .padding(horizontal = 20.dp, vertical = 6.dp)
                            .clickable { viewModel.dismissBanner() }
                            .testTag("settings_feedback_banner"),
                        shape = RoundedCornerShape(14.dp),
                        color = CapkidiSurfaceElevated,
                        border = BorderStroke(1.dp, CapkidiCyan.copy(alpha = 0.45f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodyMedium,
                                color = CapkidiCyan,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "Dismiss",
                                style = MaterialTheme.typography.labelMedium,
                                color = CapkidiTextMuted
                            )
                        }
                    }
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 600.dp),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(22.dp)
            ) {
                // 0. FLOATING ASSISTANT SECTION (System Overlay above other apps)
                item {
                    SettingsSectionCard(
                        title = "FLOATING ASSISTANT",
                        icon = Icons.Outlined.AutoAwesome,
                        subtitle = "Real floating Capkidi orb above YouTube, Chrome, WhatsApp, Instagram & Home screen"
                    ) {
                        SettingsSwitchRow(
                            label = "Floating Assistant",
                            description = "Show draggable Capkidi orb overlay above other apps",
                            checked = settings.floatingAssistantEnabled,
                            testTag = "permission_toggle_floating_foundation",
                            onCheckedChange = { enabled ->
                                viewModel.setFloatingAssistantEnabled(enabled)
                                if (enabled) {
                                    val canDraw = FloatingOverlayPermissionHelper.canDrawOverlays(context)
                                    viewModel.refreshOverlayPermission(canDraw)
                                    if (canDraw) {
                                        if (floatingAssistantController != null) {
                                            floatingAssistantController.start()
                                        } else {
                                            CapkidiFloatingService.startFloatingFoundation(context)
                                        }
                                    } else {
                                        floatingAssistantController?.start()
                                        runCatching {
                                            context.startActivity(
                                                FloatingOverlayPermissionHelper
                                                    .createManageOverlayPermissionIntent(context)
                                            )
                                        }
                                    }
                                } else {
                                    if (floatingAssistantController != null) {
                                        floatingAssistantController.stop()
                                    } else {
                                        CapkidiFloatingService.stopFloatingFoundation(context)
                                    }
                                }
                            }
                        )

                        SectionDivider()

                        val statusText = when {
                            !uiState.hasOverlayPermission -> "Permission Required"
                            isFloatingRunning || settings.floatingAssistantEnabled -> "● Active"
                            else -> "○ Inactive"
                        }
                        val statusColor = when {
                            !uiState.hasOverlayPermission -> CapkidiCoralError
                            isFloatingRunning || settings.floatingAssistantEnabled -> CapkidiEmerald
                            else -> CapkidiTextMuted
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Status",
                                style = MaterialTheme.typography.titleMedium,
                                color = CapkidiTextPrimary
                            )
                            Text(
                                text = statusText,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = statusColor,
                                modifier = Modifier.testTag("floating_assistant_status_text")
                            )
                        }

                        if (!uiState.hasOverlayPermission) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 18.dp, vertical = 10.dp)
                            ) {
                                Button(
                                    onClick = {
                                        runCatching {
                                            context.startActivity(
                                                FloatingOverlayPermissionHelper
                                                    .createManageOverlayPermissionIntent(context)
                                            )
                                        }
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("grant_overlay_permission_button"),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = CapkidiCyan,
                                        contentColor = Color(0xFF04131D)
                                    )
                                ) {
                                    Text(
                                        text = "Grant Overlay Permission",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }

                // 1. AI MODELS & PROVIDERS QUICK ACCESS
                item {
                    SettingsSectionCard(
                        title = "AI & PROVIDERS",
                        icon = Icons.Outlined.AutoAwesome,
                        subtitle = "Configure AI providers, encrypted API keys & category model routing"
                    ) {
                        SettingsActionRow(
                            label = "AI Providers & API Keys",
                            value = "OpenRouter, Gemini, Custom API",
                            valueColor = CapkidiCyan,
                            testTag = "nav_providers_button",
                            onClick = onNavigateToProviders
                        )
                        SectionDivider()
                        SettingsActionRow(
                            label = "AI Model Routing",
                            value = "Primary / Fallback / Backup",
                            valueColor = CapkidiCyan,
                            testTag = "nav_ai_models_button",
                            onClick = { onNavigateToAIModels(AICategory.TEXT) }
                        )
                    }
                }

                // STEP 6: REAL-TIME INTELLIGENCE SECTION
                item {
                    SettingsSectionCard(
                        title = "REAL-TIME",
                        icon = Icons.Outlined.Public,
                        subtitle = "Web search, news search, Open-Meteo real-time weather & verified web research"
                    ) {
                        SettingsSwitchRow(
                            label = "Web Access",
                            description = "Allow Capkidi to access live internet sources for real-time queries",
                            checked = settings.webAccessEnabled,
                            testTag = "realtime_toggle_web_access",
                            onCheckedChange = { viewModel.setWebAccessEnabled(it) }
                        )
                        SectionDivider()
                        SettingsSwitchRow(
                            label = "News Search",
                            description = "Enable real-time news feed lookup with verified source links",
                            checked = settings.newsSearchEnabled && settings.webAccessEnabled,
                            testTag = "realtime_toggle_news_search",
                            onCheckedChange = { viewModel.setNewsSearchEnabled(it) }
                        )
                        SectionDivider()
                        SettingsSwitchRow(
                            label = "Weather",
                            description = "Enable Open-Meteo real-time temperature, humidity, wind & condition",
                            checked = settings.weatherEnabled && settings.webAccessEnabled,
                            testTag = "realtime_toggle_weather",
                            onCheckedChange = { viewModel.setWeatherEnabled(it) }
                        )
                        SectionDivider()
                        SettingsSwitchRow(
                            label = "Research",
                            description = "Multi-source web synthesis with deduplication and verified citations",
                            checked = settings.researchEnabled && settings.webAccessEnabled,
                            testTag = "realtime_toggle_research",
                            onCheckedChange = { viewModel.setResearchEnabled(it) }
                        )
                        SectionDivider()
                        SettingsActionRow(
                            label = "REAL-TIME TEST Console",
                            value = "Web, News, Weather & Research",
                            valueColor = CapkidiCyan,
                            testTag = "realtime_row_open_test",
                            onClick = onNavigateToRealTimeTest
                        )
                    }
                }

                // STEP 6: MEMORY SECTION
                item {
                    SettingsSectionCard(
                        title = stringResource(R.string.section_memory),
                        icon = Icons.Outlined.Memory,
                        subtitle = "100% Local Room SQLite Memory (No cloud/VPS) • User preferences, facts & summaries"
                    ) {
                        SettingsSwitchRow(
                            label = "Enable Memory",
                            description = "Consent to store user preferences & facts locally (When OFF, no new memories are saved)",
                            checked = settings.memoryEnabled,
                            testTag = "memory_toggle_enable",
                            onCheckedChange = { viewModel.setMemoryEnabled(it) }
                        )
                        SectionDivider()
                        SettingsActionRow(
                            label = "Manage Memory",
                            value = "${uiState.liveMemoryCount} local items • View/Edit/Test",
                            valueColor = CapkidiCyan,
                            testTag = "memory_row_manage",
                            onClick = onNavigateToMemoryManagement
                        )
                        SectionDivider()
                        SettingsDestructiveRow(
                            label = "Clear All Memory",
                            subtitle = "Permanently delete all local Room memories and conversation summaries",
                            testTag = "memory_row_clear_all",
                            onClick = { showClearMemoryConfirmDialog = true }
                        )
                    }
                }

                // STEP 5 A. NOTIFICATIONS SECTION
                item {
                    SettingsSectionCard(
                        title = "NOTIFICATIONS",
                        icon = Icons.Outlined.NotificationsActive,
                        subtitle = "Read-only Notification Intelligence & per-app filter (Default: all OFF)"
                    ) {
                        SettingsActionRow(
                            label = "Notification Access",
                            value = if (uiState.hasNotificationAccess) {
                                "Granted • Active"
                            } else {
                                "Open Settings"
                            },
                            valueColor = if (uiState.hasNotificationAccess) {
                                CapkidiEmerald
                            } else {
                                CapkidiCoralError
                            },
                            testTag = "notif_row_open_settings",
                            onClick = {
                                permissionManager?.let { pm ->
                                    runCatching {
                                        context.startActivity(
                                            pm.createSettingsIntent(CapkidiPermission.NOTIFICATION_LISTENER)
                                        )
                                    }
                                }
                            }
                        )

                        if (!uiState.hasNotificationAccess) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 18.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = "Notification access diperlukan agar Capkidi dapat membaca notification.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = CapkidiCoralError
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                OutlinedButton(
                                    onClick = {
                                        permissionManager?.let { pm ->
                                            runCatching {
                                                context.startActivity(
                                                    pm.createSettingsIntent(CapkidiPermission.NOTIFICATION_LISTENER)
                                                )
                                            }
                                        }
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("open_notification_settings_button"),
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, CapkidiCyan)
                                ) {
                                    Text(
                                        text = "OPEN NOTIFICATION SETTINGS",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = CapkidiCyan,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        SectionDivider()
                        SettingsSwitchRow(
                            label = "Notification Analysis",
                            description = "Use Notification AI Model (Primary/Fallback/Backup) to summarize relevant messages",
                            checked = settings.notificationAnalysisEnabled,
                            testTag = "notif_toggle_analysis",
                            onCheckedChange = { viewModel.setNotificationAnalysisEnabled(it) }
                        )
                        SectionDivider()
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 12.dp)
                        ) {
                            Text(
                                text = "Allowed Apps",
                                style = MaterialTheme.typography.titleMedium,
                                color = CapkidiTextPrimary
                            )
                            Text(
                                text = "Semua aplikasi OFF secara default sampai Anda mengaktifkannya. Capkidi hanya membaca dan merangkum, tidak pernah membalas pesan otomatis.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = CapkidiTextSecondary
                            )
                        }

                        SupportedNotificationApp.entries.forEach { app ->
                            SectionDivider()
                            val isAllowed = app.appKey in settings.allowedNotificationApps
                            SettingsSwitchRow(
                                label = app.displayName,
                                description = if (isAllowed) {
                                    "ON • Notifikasi ${app.displayName} diizinkan untuk dianalisis"
                                } else {
                                    "OFF • Notifikasi ${app.displayName} diabaikan"
                                },
                                checked = isAllowed,
                                testTag = "notif_app_toggle_${app.appKey}",
                                onCheckedChange = { allowed ->
                                    viewModel.setNotificationAppAllowed(
                                        appKey = app.appKey,
                                        displayName = app.displayName,
                                        allowed = allowed
                                    )
                                }
                            )
                        }
                    }
                }

                // STEP 5 B. MEDIA SECTION
                item {
                    SettingsSectionCard(
                        title = "MEDIA",
                        icon = Icons.Outlined.MusicNote,
                        subtitle = "Android MediaSession, MediaController & AudioManager integration (no 3P login required)"
                    ) {
                        SettingsSwitchRow(
                            label = "Media Control",
                            description = "Enable play, pause, next, previous, volume, and current media inspection",
                            checked = settings.mediaControlEnabled,
                            testTag = "media_toggle_control_enabled",
                            onCheckedChange = { viewModel.setMediaControlEnabled(it) }
                        )
                        SectionDivider()
                        SettingsActionRow(
                            label = "MEDIA TEST Console",
                            value = "Open Media & Notification Test",
                            valueColor = CapkidiCyan,
                            testTag = "media_row_open_test",
                            onClick = onNavigateToMediaTest
                        )
                    }
                }

                // STEP 5 C. VISION SECTION
                item {
                    SettingsSectionCard(
                        title = "VISION",
                        icon = Icons.Outlined.CameraAlt,
                        subtitle = "CameraX capture preview, user confirmation & Vision AI analysis"
                    ) {
                        SettingsActionRow(
                            label = "Camera Permission",
                            value = if (uiState.hasCameraPermission) {
                                "Granted • Ready"
                            } else {
                                "Not Granted • Tap to Request"
                            },
                            valueColor = if (uiState.hasCameraPermission) {
                                CapkidiEmerald
                            } else {
                                CapkidiCoralError
                            },
                            testTag = "vision_row_camera_permission",
                            onClick = {
                                if (!uiState.hasCameraPermission) {
                                    cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                } else {
                                    permissionManager?.let { pm ->
                                        runCatching {
                                            context.startActivity(
                                                pm.createSettingsIntent(CapkidiPermission.CAMERA)
                                            )
                                        }
                                    }
                                }
                            }
                        )
                        SectionDivider()
                        SettingsSwitchRow(
                            label = "Vision Analysis",
                            description = "Allow sending user-confirmed camera captures to Vision AI (Primary/Fallback/Backup)",
                            checked = settings.visionAnalysisEnabled && !settings.disableCamera,
                            testTag = "vision_toggle_analysis_enabled",
                            onCheckedChange = { viewModel.setVisionAnalysisEnabled(it) }
                        )
                        SectionDivider()
                        SettingsActionRow(
                            label = "VISION TEST Console",
                            value = "Open Camera & Analyze Image",
                            valueColor = CapkidiCyan,
                            testTag = "vision_row_open_test",
                            onClick = onNavigateToVisionTest
                        )
                    }
                }

                // 1. AI MODELS SECTION (Tap any category to open Primary / Fallback / Backup configuration)
                item {
                    SettingsSectionCard(
                        title = stringResource(R.string.section_ai_models),
                        icon = Icons.Outlined.AutoAwesome,
                        subtitle = "Tap any category to configure Primary, Fallback, & Backup models"
                    ) {
                        SettingsActionRow(
                            label = "Text",
                            value = "Primary / Fallback / Backup",
                            testTag = "model_row_text",
                            onClick = { onNavigateToAIModels(AICategory.TEXT) }
                        )
                        SectionDivider()
                        SettingsActionRow(
                            label = "Reasoning",
                            value = "Primary / Fallback / Backup",
                            testTag = "model_row_reasoning",
                            onClick = { onNavigateToAIModels(AICategory.REASONING) }
                        )
                        SectionDivider()
                        SettingsActionRow(
                            label = "Tool",
                            value = "Primary / Fallback / Backup",
                            testTag = "model_row_tool",
                            onClick = { onNavigateToAIModels(AICategory.TOOL) }
                        )
                        SectionDivider()
                        SettingsActionRow(
                            label = "Vision",
                            value = "Primary / Fallback / Backup",
                            testTag = "model_row_vision",
                            onClick = { onNavigateToAIModels(AICategory.VISION) }
                        )
                        SectionDivider()
                        SettingsActionRow(
                            label = "Notification",
                            value = "Primary / Fallback / Backup",
                            testTag = "model_row_notification",
                            onClick = { onNavigateToAIModels(AICategory.NOTIFICATION) }
                        )
                        SectionDivider()
                        SettingsActionRow(
                            label = "Research",
                            value = "Primary / Fallback / Backup",
                            testTag = "model_row_research",
                            onClick = { onNavigateToAIModels(AICategory.RESEARCH) }
                        )
                        SectionDivider()
                        SettingsActionRow(
                            label = "Summary",
                            value = "Primary / Fallback / Backup",
                            testTag = "model_row_summary",
                            onClick = { onNavigateToAIModels(AICategory.SUMMARY) }
                        )
                        SectionDivider()
                        SettingsActionRow(
                            label = "Memory",
                            value = "Primary / Fallback / Backup",
                            testTag = "model_row_memory",
                            onClick = { onNavigateToAIModels(AICategory.MEMORY) }
                        )
                        SectionDivider()
                        SettingsActionRow(
                            label = "Speech To Text",
                            value = "Primary / Fallback / Backup",
                            testTag = "model_row_stt",
                            onClick = { onNavigateToAIModels(AICategory.STT) }
                        )
                        SectionDivider()
                        SettingsActionRow(
                            label = "Text To Speech",
                            value = "Primary / Fallback / Backup",
                            testTag = "model_row_tts",
                            onClick = { onNavigateToAIModels(AICategory.TTS) }
                        )
                    }
                }

                // 2. VOICE SECTION (STEP 4 & STEP 7 EXPANDED)
                item {
                    SettingsSectionCard(
                        title = stringResource(R.string.section_voice),
                        icon = Icons.Outlined.RecordVoiceOver,
                        subtitle = "Wake word (\"Hey Cap\"), sensitivity, STT/TTS model routing, and speech parameters"
                    ) {
                        SettingsSwitchRow(
                            label = "Wake Word",
                            description = "Local on-device detection when app or floating service is active",
                            checked = settings.wakeWordEnabled && !settings.disableWakeWord,
                            testTag = "voice_toggle_hey_cap",
                            onCheckedChange = { viewModel.setWakeWordEnabled(it) }
                        )
                        SectionDivider()
                        SettingsActionRow(
                            label = "Wake Phrase",
                            value = "\"${settings.wakePhrase}\"",
                            valueColor = CapkidiCyan,
                            testTag = "voice_row_wake_phrase",
                            onClick = { viewModel.cycleWakePhrase(settings.wakePhrase) }
                        )
                        SectionDivider()
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Wake Word Sensitivity",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = CapkidiTextPrimary
                                )
                                Text(
                                    text = String.format(
                                        Locale.US,
                                        "%d%%",
                                        (settings.wakeWordSensitivity * 100).toInt()
                                    ),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = CapkidiCyan,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Slider(
                                value = settings.wakeWordSensitivity,
                                onValueChange = { viewModel.setWakeWordSensitivity(it) },
                                valueRange = 0.1f..1.0f,
                                colors = SliderDefaults.colors(
                                    thumbColor = CapkidiCyan,
                                    activeTrackColor = CapkidiCyan,
                                    inactiveTrackColor = CapkidiSurfaceBorder
                                ),
                                modifier = Modifier.testTag("voice_slider_wake_sensitivity")
                            )
                        }
                        SectionDivider()
                        SettingsActionRow(
                            label = "STT (Primary / Fallback / Backup)",
                            value = "Configure Provider & Model",
                            valueColor = CapkidiCyan,
                            testTag = "voice_row_stt_config",
                            onClick = { onNavigateToAIModels(AICategory.STT) }
                        )
                        SectionDivider()
                        SettingsActionRow(
                            label = "TTS (Primary / Fallback / Backup)",
                            value = "Configure Provider & Model",
                            valueColor = CapkidiCyan,
                            testTag = "voice_row_tts_config",
                            onClick = { onNavigateToAIModels(AICategory.TTS) }
                        )
                        SectionDivider()
                        SettingsActionRow(
                            label = "Language",
                            value = settings.selectedLanguage,
                            testTag = "voice_row_language",
                            onClick = { viewModel.cycleLanguage(settings.selectedLanguage) }
                        )
                        SectionDivider()
                        SettingsActionRow(
                            label = "Voice",
                            value = settings.selectedVoice,
                            testTag = "voice_row_voice",
                            onClick = { viewModel.cycleVoice(settings.selectedVoice) }
                        )
                        SectionDivider()
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Speed",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = CapkidiTextPrimary
                                )
                                Text(
                                    text = String.format(
                                        Locale.US,
                                        "%.2fx",
                                        settings.voiceSpeed
                                    ),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = CapkidiCyan,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Slider(
                                value = settings.voiceSpeed,
                                onValueChange = { viewModel.setVoiceSpeed(it) },
                                valueRange = 0.75f..1.50f,
                                steps = 2,
                                colors = SliderDefaults.colors(
                                    thumbColor = CapkidiCyan,
                                    activeTrackColor = CapkidiCyan,
                                    inactiveTrackColor = CapkidiSurfaceBorder
                                ),
                                modifier = Modifier.testTag("voice_slider_speed")
                            )
                        }
                        SectionDivider()
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Pitch",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = CapkidiTextPrimary
                                )
                                Text(
                                    text = String.format(
                                        Locale.US,
                                        "%.2fx",
                                        settings.voicePitch
                                    ),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = CapkidiCyan,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Slider(
                                value = settings.voicePitch,
                                onValueChange = { viewModel.setVoicePitch(it) },
                                valueRange = 0.75f..1.50f,
                                steps = 2,
                                colors = SliderDefaults.colors(
                                    thumbColor = CapkidiCyan,
                                    activeTrackColor = CapkidiCyan,
                                    inactiveTrackColor = CapkidiSurfaceBorder
                                ),
                                modifier = Modifier.testTag("voice_slider_pitch")
                            )
                        }
                        SectionDivider()
                        SettingsSwitchRow(
                            label = "Auto Stop Listening",
                            description = "Automatically stop recording when speech silence is detected",
                            checked = settings.autoStopListening,
                            testTag = "voice_toggle_auto_stop",
                            onCheckedChange = { viewModel.setAutoStopListening(it) }
                        )
                        SectionDivider()
                        SettingsActionRow(
                            label = "Max Recording Duration",
                            value = "${settings.maxRecordingDurationSeconds} seconds",
                            valueColor = CapkidiCyan,
                            testTag = "voice_row_max_duration",
                            onClick = {
                                viewModel.cycleMaxRecordingDuration(settings.maxRecordingDurationSeconds)
                            }
                        )
                    }
                }

                // 3. PROVIDERS SECTION (Opens ProvidersSettingsScreen for Base URL & Keystore API Key)
                item {
                    SettingsSectionCard(
                        title = stringResource(R.string.section_providers),
                        icon = Icons.Outlined.Hub,
                        subtitle = "Tap any provider to configure Base URL, Android Keystore API Key, & Test Connection"
                    ) {
                        SettingsActionRow(
                            label = "OpenRouter",
                            value = "Configure Base URL & API Key",
                            valueColor = CapkidiCyan,
                            testTag = "provider_row_openrouter",
                            onClick = onNavigateToProviders
                        )
                        SectionDivider()
                        SettingsActionRow(
                            label = "Gemini",
                            value = "Configure Base URL & API Key",
                            valueColor = CapkidiCyan,
                            testTag = "provider_row_gemini",
                            onClick = onNavigateToProviders
                        )
                        SectionDivider()
                        SettingsActionRow(
                            label = "Custom API",
                            value = "Configure Base URL, Auth & API Key",
                            valueColor = CapkidiCyan,
                            testTag = "provider_row_custom_api",
                            onClick = onNavigateToProviders
                        )
                    }
                }

                // 4. PERMISSIONS SECTION
                item {
                    SettingsSectionCard(
                        title = stringResource(R.string.section_permissions),
                        icon = Icons.Outlined.Security,
                        subtitle = "Hardware & system overlay access controls (least-privilege)"
                    ) {
                        SettingsActionRow(
                            label = "Microphone",
                            value = if (uiState.hasMicrophonePermission) {
                                "Granted"
                            } else {
                                "Not Granted • Tap to Request"
                            },
                            valueColor = if (uiState.hasMicrophonePermission) {
                                CapkidiEmerald
                            } else {
                                CapkidiCoralError
                            },
                            testTag = "permission_toggle_microphone",
                            onClick = {
                                if (!uiState.hasMicrophonePermission) {
                                    microphonePermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            }
                        )
                        SectionDivider()
                        SettingsActionRow(
                            label = "Camera",
                            value = if (uiState.hasCameraPermission) {
                                "Granted"
                            } else {
                                "Not Granted • Request"
                            },
                            valueColor = if (uiState.hasCameraPermission) {
                                CapkidiEmerald
                            } else {
                                CapkidiCoralError
                            },
                            testTag = "permission_toggle_camera",
                            onClick = {
                                if (!uiState.hasCameraPermission) {
                                    cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                }
                            }
                        )
                        SectionDivider()
                        SettingsActionRow(
                            label = "Notification Access",
                            value = if (uiState.hasNotificationAccess) {
                                "Granted"
                            } else {
                                "Not Granted • Open Settings"
                            },
                            valueColor = if (uiState.hasNotificationAccess) {
                                CapkidiEmerald
                            } else {
                                CapkidiCoralError
                            },
                            testTag = "permission_toggle_notification",
                            onClick = {
                                permissionManager?.let { pm ->
                                    runCatching {
                                        context.startActivity(
                                            pm.createSettingsIntent(CapkidiPermission.NOTIFICATION_LISTENER)
                                        )
                                    }
                                }
                            }
                        )
                        SectionDivider()
                        SettingsActionRow(
                            label = "Overlay",
                            value = if (uiState.hasOverlayPermission) {
                                "Granted • Floating Ready"
                            } else {
                                "Not Granted • Tap to Configure"
                            },
                            valueColor = if (uiState.hasOverlayPermission) {
                                CapkidiEmerald
                            } else {
                                CapkidiCoralError
                            },
                            testTag = "permission_row_overlay",
                            onClick = {
                                context.startActivity(
                                    FloatingOverlayPermissionHelper
                                        .createManageOverlayPermissionIntent(context)
                                )
                            }
                        )
                        SectionDivider()
                        SettingsActionRow(
                            label = "Location (Optional for Weather)",
                            value = if (uiState.hasLocationPermission) {
                                "Granted"
                            } else {
                                "Optional • Tap to Request"
                            },
                            valueColor = if (uiState.hasLocationPermission) {
                                CapkidiEmerald
                            } else {
                                CapkidiTextSecondary
                            },
                            testTag = "permission_row_location",
                            onClick = {
                                if (!uiState.hasLocationPermission) {
                                    locationPermissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                                }
                            }
                        )
                    }
                }

                // 6. PRIVACY SECTION (Complete Step 6 & Step 7 Privacy Controls)
                item {
                    SettingsSectionCard(
                        title = stringResource(R.string.section_privacy),
                        icon = Icons.Outlined.Lock,
                        subtitle = "Feature kill-switches, consent toggles & local data erasure"
                    ) {
                        SettingsSwitchRow(
                            label = "Allow Web Access",
                            description = "Permit real-time search, news, and weather calls over HTTPS",
                            checked = settings.webAccessEnabled,
                            testTag = "privacy_toggle_allow_web",
                            onCheckedChange = { viewModel.setWebAccessEnabled(it) }
                        )
                        SectionDivider()
                        SettingsSwitchRow(
                            label = "Allow Memory Context",
                            description = "Inject stored local preferences & facts into AI prompt context",
                            checked = settings.allowMemoryContext,
                            testTag = "privacy_toggle_allow_memory_context",
                            onCheckedChange = { viewModel.setAllowMemoryContext(it) }
                        )
                        SectionDivider()
                        SettingsSwitchRow(
                            label = "Disable Voice",
                            description = "Completely block all STT recording and TTS speech playback",
                            checked = settings.disableVoice,
                            testTag = "privacy_toggle_disable_voice",
                            onCheckedChange = { viewModel.setDisableVoice(it) }
                        )
                        SectionDivider()
                        SettingsSwitchRow(
                            label = "Disable Wake Word",
                            description = "Block local \"${settings.wakePhrase}\" wake word detector",
                            checked = settings.disableWakeWord,
                            testTag = "privacy_toggle_disable_wake_word",
                            onCheckedChange = { viewModel.setDisableWakeWord(it) }
                        )
                        SectionDivider()
                        SettingsSwitchRow(
                            label = "Disable Camera",
                            description = "Block CameraX capture and Vision AI requests",
                            checked = settings.disableCamera,
                            testTag = "privacy_toggle_disable_camera",
                            onCheckedChange = { viewModel.setDisableCamera(it) }
                        )
                        SectionDivider()
                        SettingsSwitchRow(
                            label = "Disable Notification Analysis",
                            description = "Turn off AI notification summarization",
                            checked = !settings.notificationAnalysisEnabled,
                            testTag = "privacy_toggle_disable_notification_analysis",
                            onCheckedChange = { disabled ->
                                viewModel.setNotificationAnalysisEnabled(!disabled)
                            }
                        )
                        SectionDivider()
                        SettingsDestructiveRow(
                            label = "Clear AI History",
                            subtitle = "Remove local assistant interaction logs",
                            testTag = "privacy_clear_ai_history",
                            onClick = { viewModel.clearAiHistory() }
                        )
                        SectionDivider()
                        SettingsDestructiveRow(
                            label = "Clear Notification History",
                            subtitle = "Purge ephemeral in-memory notification digests",
                            testTag = "privacy_clear_notification_history",
                            onClick = { viewModel.clearNotificationHistory() }
                        )
                        SectionDivider()
                        SettingsDestructiveRow(
                            label = "Clear Memory",
                            subtitle = "Reset all stored personal memory records in Room DB",
                            testTag = "privacy_clear_memory",
                            onClick = { showClearMemoryConfirmDialog = true }
                        )
                        SectionDivider()
                        SettingsDestructiveRow(
                            label = "Clear API Keys",
                            subtitle = "Wipe all encrypted API keys from Android Keystore",
                            testTag = "privacy_clear_api_keys",
                            onClick = { viewModel.clearApiKeys() }
                        )
                    }
                }

                // 7. GENERAL SECTION (STEP 7)
                item {
                    SettingsSectionCard(
                        title = "GENERAL",
                        icon = Icons.Outlined.Tune,
                        subtitle = "Language, visual theme, floating assistant & personality"
                    ) {
                        SettingsActionRow(
                            label = "Language",
                            value = settings.selectedLanguage,
                            valueColor = CapkidiCyan,
                            testTag = "general_row_language",
                            onClick = { viewModel.cycleLanguage(settings.selectedLanguage) }
                        )
                        SectionDivider()
                        SettingsActionRow(
                            label = "Theme",
                            value = settings.theme,
                            valueColor = CapkidiCyan,
                            testTag = "general_row_theme",
                            onClick = { viewModel.cycleTheme(settings.theme) }
                        )
                        SectionDivider()
                        SettingsActionRow(
                            label = "Personality",
                            value = settings.personality,
                            valueColor = CapkidiCyan,
                            testTag = "general_row_personality",
                            onClick = { viewModel.cyclePersonality(settings.personality) }
                        )
                    }
                }

                // 8. ABOUT SECTION (STEP 7)
                item {
                    SettingsSectionCard(
                        title = "ABOUT",
                        icon = Icons.Outlined.Info,
                        subtitle = "Build info, Onboarding setup wizard, Reset Capkidi & Licenses"
                    ) {
                        SettingsActionRow(
                            label = "Version",
                            value = "1.0.0-final (Step 7 Release Ready)",
                            valueColor = CapkidiEmerald,
                            testTag = "about_row_version",
                            onClick = {}
                        )
                        SectionDivider()
                        SettingsActionRow(
                            label = "Test AI Models",
                            value = "Open AI Model Test Center",
                            valueColor = CapkidiCyan,
                            testTag = "about_row_test_ai_models",
                            onClick = onNavigateToAITest
                        )
                        SectionDivider()
                        SettingsActionRow(
                            label = "Onboarding Wizard",
                            value = "Launch 8-Step Setup Guide",
                            valueColor = CapkidiCyan,
                            testTag = "about_row_onboarding",
                            onClick = onNavigateToOnboarding
                        )
                        SectionDivider()
                        SettingsActionRow(
                            label = "Reset Capkidi",
                            value = "Granular or Full Factory Reset",
                            valueColor = CapkidiCoralError,
                            testTag = "about_row_reset_capkidi",
                            onClick = onNavigateToResetCapkidi
                        )
                        SectionDivider()
                        SettingsActionRow(
                            label = "Open Source Licenses",
                            value = "View Third-Party Licenses",
                            valueColor = CapkidiTextSecondary,
                            testTag = "about_row_licenses",
                            onClick = { showLicensesDialog = true }
                        )
                    }
                }

                // 9. DEVELOPER / DIAGNOSTICS SECTION
                item {
                    SettingsSectionCard(
                        title = "DEVELOPER",
                        icon = Icons.Outlined.Science,
                        subtitle = "Diagnostics, Orb State Inspector, and Subsystem Test Consoles"
                    ) {
                        SettingsActionRow(
                            label = "Developer / Diagnostics",
                            value = "Orb Inspector & All Consoles",
                            valueColor = CapkidiCyan,
                            testTag = "settings_row_developer_diagnostics",
                            onClick = onNavigateToDiagnostics
                        )
                        SectionDivider()
                        SettingsActionRow(
                            label = "AI Test",
                            value = "Model Routing & Latency",
                            valueColor = CapkidiTextSecondary,
                            testTag = "nav_ai_test_button",
                            onClick = onNavigateToAITest
                        )
                        SectionDivider()
                        SettingsActionRow(
                            label = "Tools Test",
                            value = "Orchestrator & Android Tools",
                            valueColor = CapkidiTextSecondary,
                            testTag = "nav_tools_test_button",
                            onClick = onNavigateToToolsTest
                        )
                        SectionDivider()
                        SettingsActionRow(
                            label = "Voice Test",
                            value = "STT, TTS & Wake Word",
                            valueColor = CapkidiTextSecondary,
                            testTag = "nav_voice_test_button",
                            onClick = onNavigateToVoiceTest
                        )
                        SectionDivider()
                        SettingsActionRow(
                            label = "Media & Notification Test",
                            value = "MediaSession & Notification AI",
                            valueColor = CapkidiTextSecondary,
                            testTag = "nav_media_test_button",
                            onClick = onNavigateToMediaTest
                        )
                        SectionDivider()
                        SettingsActionRow(
                            label = "Vision Test",
                            value = "CameraX & Vision AI",
                            valueColor = CapkidiTextSecondary,
                            testTag = "nav_vision_test_button",
                            onClick = onNavigateToVisionTest
                        )
                        SectionDivider()
                        SettingsActionRow(
                            label = "Real-Time Test",
                            value = "Web, News, Weather & Research",
                            valueColor = CapkidiTextSecondary,
                            testTag = "nav_realtime_test_button",
                            onClick = onNavigateToRealTimeTest
                        )
                        SectionDivider()
                        SettingsActionRow(
                            label = "Memory Test",
                            value = "Local Room SQLite Memory",
                            valueColor = CapkidiTextSecondary,
                            testTag = "nav_memory_test_button",
                            onClick = onNavigateToMemoryManagement
                        )
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(24.dp))
                }
            }
        }
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    icon: ImageVector,
    subtitle: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = CapkidiCyan,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = CapkidiCyan
            )
        }
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = CapkidiTextMuted,
            modifier = Modifier.padding(start = 4.dp, end = 4.dp, bottom = 10.dp)
        )
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            color = CapkidiSurface,
            border = BorderStroke(1.dp, CapkidiSurfaceBorder)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                content = content
            )
        }
    }
}

@Composable
private fun SettingsActionRow(
    label: String,
    value: String,
    testTag: String,
    valueColor: Color = CapkidiTextSecondary,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 16.dp)
            .testTag(testTag),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            color = CapkidiTextPrimary,
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                color = valueColor
            )
            Spacer(modifier = Modifier.width(6.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = null,
                tint = CapkidiTextMuted,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    label: String,
    description: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 18.dp, vertical = 14.dp)
            .testTag(testTag),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium,
                color = CapkidiTextPrimary
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = CapkidiTextSecondary
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color(0xFF04131D),
                checkedTrackColor = CapkidiCyan,
                uncheckedThumbColor = CapkidiTextSecondary,
                uncheckedTrackColor = CapkidiSurfaceElevated,
                uncheckedBorderColor = CapkidiSurfaceBorder
            )
        )
    }
}

@Composable
private fun SettingsDestructiveRow(
    label: String,
    subtitle: String,
    testTag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 15.dp)
            .testTag(testTag),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium,
                color = CapkidiCoralError
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = CapkidiTextSecondary
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Icon(
            imageVector = Icons.Outlined.DeleteSweep,
            contentDescription = label,
            tint = CapkidiCoralError,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun SectionDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 18.dp),
        thickness = 1.dp,
        color = CapkidiSurfaceBorder.copy(alpha = 0.65f)
    )
}
