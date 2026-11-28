package com.example.feature.media_test

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.notification.NotificationIntelligenceManager
import com.example.core.orchestrator.MasterOrchestrator
import com.example.core.orchestrator.OrchestratorExecutionReport
import com.example.core.tools.CapkidiPermission
import com.example.core.tools.PermissionManager
import com.example.domain.repository.SettingsRepository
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MediaTestScreen(
    masterOrchestrator: MasterOrchestrator,
    notificationManager: NotificationIntelligenceManager,
    settingsRepository: SettingsRepository,
    permissionManager: PermissionManager,
    onNavigateBack: () -> Unit
) {
    BackHandler(onBack = onNavigateBack)

    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val notifications by notificationManager.notifications.collectAsStateWithLifecycle()
    val allowedApps by notificationManager.allowedAppKeys.collectAsStateWithLifecycle()

    var lastReport by remember { mutableStateOf<OrchestratorExecutionReport?>(null) }
    var statusNotice by remember { mutableStateOf("Pilih tombol Media Control atau Notification Query untuk menguji Step 5.") }

    fun runTool(toolName: String, args: Map<String, Any?> = emptyMap()) {
        scope.launch {
            val report = masterOrchestrator.executeToolDirectly(toolName, args)
            lastReport = report
            statusNotice = report.finalResponse
        }
    }

    fun runNaturalCommand(command: String) {
        scope.launch {
            val report = masterOrchestrator.processUserInput(command)
            lastReport = report
            statusNotice = report.finalResponse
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
                            text = "MEDIA & NOTIFICATION TEST",
                            style = MaterialTheme.typography.headlineSmall,
                            color = CapkidiTextPrimary
                        )
                        Text(
                            text = "Step 5 • Android MediaSession, AudioManager & Notification Intelligence",
                            style = MaterialTheme.typography.bodySmall,
                            color = CapkidiTextMuted
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("media_test_back_button")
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
            verticalArrangement = Arrangement.spacedBy(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // 1. MEDIA TEST CARD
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
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Outlined.MusicNote,
                                contentDescription = null,
                                tint = CapkidiCyan,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "MEDIA TEST CONSOLE",
                                style = MaterialTheme.typography.labelLarge,
                                color = CapkidiCyan
                            )
                        }
                        Text(
                            text = "Menggunakan Android MediaSession, MediaController, dan AudioManager tanpa login akun pihak ketiga.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = CapkidiTextSecondary
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = { runTool("MEDIA_PLAY") },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("media_test_play_button"),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = CapkidiCyan,
                                    contentColor = Color(0xFF04131D)
                                )
                            ) {
                                Text("PLAY", fontWeight = FontWeight.Bold)
                            }
                            Button(
                                onClick = { runTool("MEDIA_PAUSE") },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("media_test_pause_button"),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = CapkidiIndigo,
                                    contentColor = Color.White
                                )
                            ) {
                                Text("PAUSE", fontWeight = FontWeight.Bold)
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = { runTool("MEDIA_PREVIOUS") },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("media_test_prev_button"),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, CapkidiCyan.copy(alpha = 0.6f))
                            ) {
                                Text("PREVIOUS", color = CapkidiCyan)
                            }
                            OutlinedButton(
                                onClick = { runTool("MEDIA_NEXT") },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("media_test_next_button"),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, CapkidiCyan.copy(alpha = 0.6f))
                            ) {
                                Text("NEXT", color = CapkidiCyan)
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = { runTool("MEDIA_VOLUME_DOWN") },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("media_test_vol_down_button"),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, CapkidiSurfaceBorder)
                            ) {
                                Text("VOLUME DOWN", color = CapkidiTextPrimary)
                            }
                            OutlinedButton(
                                onClick = { runTool("MEDIA_VOLUME_UP") },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("media_test_vol_up_button"),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, CapkidiSurfaceBorder)
                            ) {
                                Text("VOLUME UP", color = CapkidiTextPrimary)
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = { runNaturalCommand("Volume jadi 50 persen") },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("media_test_vol_50_button"),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, CapkidiEmerald.copy(alpha = 0.7f))
                            ) {
                                Text("VOLUME 50%", color = CapkidiEmerald)
                            }
                            Button(
                                onClick = { runTool("GET_CURRENT_MEDIA") },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("media_test_get_current_button"),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = CapkidiSurfaceElevated,
                                    contentColor = CapkidiCyan
                                )
                            ) {
                                Text("GET CURRENT MEDIA", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }

            // 2. NOTIFICATION INTELLIGENCE TEST HARNESS CARD
            item {
                val hasNotifPerm = permissionManager.isGranted(CapkidiPermission.NOTIFICATION_LISTENER)
                val isWhatsAppAllowed = "whatsapp" in allowedApps
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = CapkidiSurface,
                    border = BorderStroke(1.dp, CapkidiSurfaceBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Outlined.NotificationsActive,
                                contentDescription = null,
                                tint = CapkidiCyan,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "NOTIFICATION INTELLIGENCE TEST",
                                style = MaterialTheme.typography.labelLarge,
                                color = CapkidiCyan
                            )
                        }
                        Text(
                            text = "Status Izin: ${if (hasNotifPerm) "GRANTED" else "NOT GRANTED"} • WhatsApp Filter: ${if (isWhatsAppAllowed) "ON" else "OFF (Default)"} • In-Memory Notifs: ${notifications.size}",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isWhatsAppAllowed) CapkidiEmerald else CapkidiTextMuted
                        )

                        if (!hasNotifPerm) {
                            OutlinedButton(
                                onClick = {
                                    runCatching {
                                        context.startActivity(
                                            permissionManager.createSettingsIntent(
                                                CapkidiPermission.NOTIFICATION_LISTENER
                                            )
                                        )
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("media_test_open_notif_settings_button"),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, CapkidiCoralError)
                            ) {
                                Text(
                                    text = "OPEN NOTIFICATION SETTINGS",
                                    color = CapkidiCoralError,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    scope.launch {
                                        settingsRepository.setNotificationAppAllowed("whatsapp", true)
                                        notificationManager.updatePrivacyConfiguration(
                                            allowedKeys = allowedApps + "whatsapp",
                                            analysisEnabled = notificationManager.notificationAnalysisEnabled.value
                                        )
                                        val accepted = notificationManager.onNotificationPosted(
                                            id = "wa_dimas_1",
                                            packageName = "com.whatsapp",
                                            appName = "WhatsApp",
                                            title = "Dimas",
                                            content = "Bro, nanti jam 7 jadi ketemu?"
                                        )
                                        statusNotice = if (accepted) {
                                            "WhatsApp diaktifkan & simulasi pesan dari Dimas diterima di memori sementara."
                                        } else {
                                            "Notifikasi ditolak karena WhatsApp masih OFF."
                                        }
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("notif_test_simulate_dimas_button"),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, CapkidiCyan.copy(alpha = 0.6f))
                            ) {
                                Text("Simulasi WA Dimas", color = CapkidiCyan)
                            }

                            OutlinedButton(
                                onClick = { runNaturalCommand("Ada WhatsApp?") },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("notif_test_query_wa_button"),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, CapkidiIndigo.copy(alpha = 0.7f))
                            ) {
                                Text("\"Ada WhatsApp?\"", color = CapkidiTextPrimary)
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { runNaturalCommand("Bacain") },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("notif_test_bacain_button"),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, CapkidiSurfaceBorder)
                            ) {
                                Text("\"Bacain\"", color = CapkidiTextPrimary)
                            }

                            OutlinedButton(
                                onClick = { runNaturalCommand("Pesan Dimas tadi apa?") },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("notif_test_query_dimas_button"),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, CapkidiSurfaceBorder)
                            ) {
                                Text("\"Pesan Dimas tadi apa?\"", color = CapkidiTextPrimary)
                            }
                        }
                    }
                }
            }

            // 3. EXECUTION RESULT TELEMETRY CARD
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("media_test_result_card"),
                    shape = RoundedCornerShape(20.dp),
                    color = CapkidiSurfaceElevated,
                    border = BorderStroke(1.dp, CapkidiCyan.copy(alpha = 0.35f))
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "TOOL EXECUTION RESULT",
                            style = MaterialTheme.typography.labelLarge,
                            color = CapkidiCyan
                        )
                        val report = lastReport
                        val toolResult = report?.toolResult
                        Text(
                            text = "Response: $statusNotice",
                            style = MaterialTheme.typography.bodyLarge,
                            color = CapkidiTextPrimary,
                            fontWeight = FontWeight.Medium
                        )
                        if (report != null) {
                            Text(
                                text = "Tool: ${report.toolCall?.toolName ?: "-"} • Category: ${report.intentCategory.name}",
                                style = MaterialTheme.typography.bodySmall,
                                color = CapkidiTextSecondary
                            )
                            Text(
                                text = "Success: ${toolResult?.success ?: false} • Error: ${toolResult?.error?.name ?: "NONE"} • Latency: ${report.totalLatencyMs} ms",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (toolResult?.success == true) CapkidiEmerald else CapkidiCoralError
                            )
                            if (!toolResult?.data.isNullOrEmpty()) {
                                Text(
                                    text = "Data: ${toolResult?.data}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = CapkidiTextMuted
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
