package com.example.feature.settings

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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResetCapkidiScreen(
    settingsViewModel: SettingsViewModel,
    onNavigateBack: () -> Unit
) {
    BackHandler(onBack = onNavigateBack)

    var showClearEverythingDialog by remember { mutableStateOf(false) }
    var lastResetActionFeedback by remember { mutableStateOf<String?>(null) }

    if (showClearEverythingDialog) {
        AlertDialog(
            onDismissRequest = { showClearEverythingDialog = false },
            containerColor = CapkidiSurfaceElevated,
            titleContentColor = CapkidiTextPrimary,
            textContentColor = CapkidiTextSecondary,
            title = {
                Text(
                    text = "Confirm Clear Everything?",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "Tindakan ini akan menghapus seluruh AI History, Notification History, Local Room Memory, Encrypted API Keys di Android Keystore, dan mengembalikan seluruh Settings ke default.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        settingsViewModel.clearEverything()
                        lastResetActionFeedback = "Seluruh data Capkidi berhasil dihapus (Factory Reset selesai)."
                        showClearEverythingDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CapkidiCoralError,
                        contentColor = Color.White
                    ),
                    modifier = Modifier.testTag("confirm_clear_everything_button")
                ) {
                    Text("CLEAR EVERYTHING", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearEverythingDialog = false }) {
                    Text("Batal", color = CapkidiTextSecondary)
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
                            text = "Reset Capkidi",
                            style = MaterialTheme.typography.headlineMedium,
                            color = CapkidiTextPrimary
                        )
                        Text(
                            text = "STEP 7 Data Lifecycle & Factory Reset Controls",
                            style = MaterialTheme.typography.bodyMedium,
                            color = CapkidiTextMuted
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("reset_screen_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = "Back",
                            tint = CapkidiTextPrimary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = CapkidiBackground)
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .widthIn(max = 600.dp),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            lastResetActionFeedback?.let { feedback ->
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = CapkidiSurfaceElevated,
                        border = BorderStroke(1.dp, CapkidiEmerald)
                    ) {
                        Text(
                            text = feedback,
                            style = MaterialTheme.typography.bodyMedium,
                            color = CapkidiEmerald,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            }

            item {
                ResetOptionCard(
                    title = "Clear AI History",
                    description = "Hapus riwayat percakapan pendek di memori sesi MasterOrchestrator.",
                    buttonLabel = "Clear AI History",
                    testTag = "reset_btn_clear_ai_history",
                    onClick = {
                        settingsViewModel.clearAiHistory()
                        lastResetActionFeedback = "AI Conversation History berhasil dihapus."
                    }
                )
            }

            item {
                ResetOptionCard(
                    title = "Clear Notification History",
                    description = "Bersihkan seluruh cache notifikasi ephemeral di NotificationIntelligenceManager.",
                    buttonLabel = "Clear Notification History",
                    testTag = "reset_btn_clear_notifications",
                    onClick = {
                        settingsViewModel.clearNotificationHistory()
                        lastResetActionFeedback = "Notification History berhasil dibersihkan."
                    }
                )
            }

            item {
                ResetOptionCard(
                    title = "Clear Memory",
                    description = "Hapus seluruh User Preferences, User Facts, dan Conversation Summary dari Room Database.",
                    buttonLabel = "Clear Memory",
                    testTag = "reset_btn_clear_memory",
                    onClick = {
                        settingsViewModel.clearMemory()
                        lastResetActionFeedback = "Local Room Memory berhasil dihapus."
                    }
                )
            }

            item {
                ResetOptionCard(
                    title = "Clear API Keys",
                    description = "Hapus seluruh API Key terenkripsi (OpenRouter, Gemini, Custom API) dari Android Keystore.",
                    buttonLabel = "Clear API Keys",
                    testTag = "reset_btn_clear_api_keys",
                    onClick = {
                        settingsViewModel.clearApiKeys()
                        lastResetActionFeedback = "Seluruh API Key di Android Keystore berhasil dihapus."
                    }
                )
            }

            item {
                ResetOptionCard(
                    title = "Reset Settings",
                    description = "Kembalikan seluruh konfigurasi model, suara, bahasa, dan toggle ke pengaturan awal.",
                    buttonLabel = "Reset Settings",
                    testTag = "reset_btn_reset_settings",
                    onClick = {
                        settingsViewModel.resetSettingsOnly()
                        lastResetActionFeedback = "Pengaturan Capkidi berhasil di-reset ke default."
                    }
                )
            }

            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    color = CapkidiSurfaceElevated,
                    border = BorderStroke(1.5.dp, CapkidiCoralError)
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteForever,
                                contentDescription = null,
                                tint = CapkidiCoralError
                            )
                            Text(
                                text = "  CLEAR EVERYTHING (FACTORY RESET)",
                                style = MaterialTheme.typography.titleMedium,
                                color = CapkidiCoralError,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Hapus seluruh AI History, Notification History, Local Room Memory, Encrypted API Keys, dan Reset Settings sekaligus.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = CapkidiTextSecondary
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Button(
                            onClick = { showClearEverythingDialog = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("reset_btn_clear_everything"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CapkidiCoralError,
                                contentColor = Color.White
                            )
                        ) {
                            Text(
                                text = "CLEAR EVERYTHING",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun ResetOptionCard(
    title: String,
    description: String,
    buttonLabel: String,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = CapkidiSurface,
        border = BorderStroke(1.dp, CapkidiSurfaceBorder)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = CapkidiTextPrimary,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = CapkidiTextSecondary
            )
            Spacer(modifier = Modifier.height(12.dp))
            OutlinedButton(
                onClick = onClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(testTag),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, CapkidiCyan.copy(alpha = 0.7f))
            ) {
                Text(
                    text = buttonLabel,
                    color = CapkidiCyan,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
