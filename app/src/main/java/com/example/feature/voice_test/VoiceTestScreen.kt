package com.example.feature.voice_test

import android.Manifest
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.StopCircle
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.ai.AICategory
import com.example.core.ui.CapkidiOrb
import com.example.core.voice.VoiceState
import com.example.ui.theme.CapkidiAmber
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun VoiceTestScreen(
    viewModel: VoiceTestViewModel,
    onNavigateBack: () -> Unit,
    onNavigateToVoiceModels: (AICategory) -> Unit = {}
) {
    BackHandler(onBack = onNavigateBack)

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        viewModel.refreshMicPermission()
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
                            text = "VOICE TEST",
                            style = MaterialTheme.typography.headlineMedium,
                            color = CapkidiTextPrimary
                        )
                        Text(
                            text = "STEP 4 • STT, TTS, Wake Word (\"${uiState.wakePhrase}\") & Failover",
                            style = MaterialTheme.typography.bodyMedium,
                            color = CapkidiTextMuted
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("voice_test_back_button")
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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 600.dp),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                // 1. LIVE VOICE STATE ORB + CANCEL/INTERRUPT CARD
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
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "VOICE STATE: ${uiState.voiceState.displayName}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = CapkidiCyan,
                                    modifier = Modifier.testTag("voice_state_badge")
                                )
                                Text(
                                    text = if (uiState.hasMicPermission) "MIC: GRANTED" else "MIC: REQUIRED",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (uiState.hasMicPermission) CapkidiEmerald else CapkidiCoralError
                                )
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            CapkidiOrb(
                                state = uiState.voiceState.toOrbState(),
                                size = 148.dp,
                                onClick = {
                                    if (!uiState.hasMicPermission && uiState.voiceState == VoiceState.IDLE) {
                                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    } else {
                                        viewModel.onOrbTapped()
                                    }
                                },
                                modifier = Modifier.testTag("voice_test_orb")
                            )

                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = uiState.voiceState.statusSubtitle,
                                style = MaterialTheme.typography.bodyMedium,
                                color = CapkidiTextSecondary
                            )

                            if (uiState.voiceState != VoiceState.IDLE) {
                                Spacer(modifier = Modifier.height(10.dp))
                                OutlinedButton(
                                    onClick = { viewModel.cancelActiveVoiceSession() },
                                    modifier = Modifier.testTag("voice_cancel_interrupt_button"),
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, CapkidiCoralError)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.StopCircle,
                                        contentDescription = "Cancel Voice",
                                        tint = CapkidiCoralError,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Cancel / Interrupt (Back to IDLE)",
                                        color = CapkidiCoralError
                                    )
                                }
                            }

                            if (!uiState.hasMicPermission) {
                                Spacer(modifier = Modifier.height(10.dp))
                                OutlinedButton(
                                    onClick = {
                                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("request_mic_permission_button"),
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, CapkidiAmber)
                                ) {
                                    Text(
                                        text = "Grant RECORD_AUDIO Permission",
                                        color = CapkidiAmber
                                    )
                                }
                            }
                        }
                    }
                }

                // 2. QUICK ROUTING SLOTS & FAILOVER PRESETS
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        color = CapkidiSurfaceElevated,
                        border = BorderStroke(1.dp, CapkidiIndigo.copy(alpha = 0.5f))
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = "VOICE MODEL ROUTER CONFIGURATION",
                                style = MaterialTheme.typography.labelLarge,
                                color = CapkidiCyan
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "STT Slots: ${uiState.sttConfiguredSummary}",
                                style = MaterialTheme.typography.bodySmall,
                                color = CapkidiTextSecondary
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "TTS Slots: ${uiState.ttsConfiguredSummary}",
                                style = MaterialTheme.typography.bodySmall,
                                color = CapkidiTextSecondary
                            )

                            uiState.statusNotice?.let { notice ->
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = notice,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = CapkidiEmerald
                                )
                            }

                            Spacer(modifier = Modifier.height(10.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                AssistChip(
                                    onClick = { viewModel.applyQuickLocalTestVoiceSlots() },
                                    label = { Text("Use Local Test Slots") },
                                    modifier = Modifier.testTag("btn_use_local_voice_slots"),
                                    colors = AssistChipDefaults.assistChipColors(
                                        labelColor = CapkidiCyan
                                    )
                                )
                                AssistChip(
                                    onClick = { viewModel.configureFailoverDemoSlots() },
                                    label = { Text("Test Primary -> Fallback Failover") },
                                    modifier = Modifier.testTag("btn_configure_failover_demo"),
                                    colors = AssistChipDefaults.assistChipColors(
                                        labelColor = CapkidiAmber
                                    )
                                )
                                AssistChip(
                                    onClick = { onNavigateToVoiceModels(AICategory.STT) },
                                    label = { Text("Edit STT Models") },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Outlined.Settings,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                )
                                AssistChip(
                                    onClick = { onNavigateToVoiceModels(AICategory.TTS) },
                                    label = { Text("Edit TTS Models") },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Outlined.Settings,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                )
                            }
                        }
                    }
                }

                // 3. STT TEST SECTION (Required by Step 4 specification)
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        color = CapkidiSurface,
                        border = BorderStroke(1.dp, CapkidiSurfaceBorder)
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Outlined.Mic,
                                    contentDescription = null,
                                    tint = CapkidiCyan,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "STT TEST",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = CapkidiTextPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Record from device microphone (or test audio buffer) and route through STT Primary -> Fallback -> Backup.",
                                style = MaterialTheme.typography.bodySmall,
                                color = CapkidiTextSecondary
                            )

                            Spacer(modifier = Modifier.height(10.dp))

                            OutlinedTextField(
                                value = uiState.sttPromptHint,
                                onValueChange = { viewModel.updateSttPromptHint(it) },
                                label = { Text("Simulated Speech Phrase (for Emulator / Test Audio)") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("stt_prompt_hint_input"),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = CapkidiCyan,
                                    unfocusedBorderColor = CapkidiSurfaceBorder,
                                    focusedTextColor = CapkidiTextPrimary,
                                    unfocusedTextColor = CapkidiTextPrimary
                                )
                            )

                            Spacer(modifier = Modifier.height(12.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = {
                                        if (!uiState.hasMicPermission && !uiState.isRecording) {
                                            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                        }
                                        viewModel.onStartOrStopSttRecording()
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("stt_start_recording_button"),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (uiState.isRecording) CapkidiCoralError else CapkidiCyan,
                                        contentColor = Color(0xFF04131D)
                                    )
                                ) {
                                    Icon(
                                        imageVector = if (uiState.isRecording) Icons.Outlined.StopCircle else Icons.Outlined.Mic,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (uiState.isRecording) "STOP RECORDING" else "START RECORDING",
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                OutlinedButton(
                                    onClick = { viewModel.runSttTestWithSimulatedAudio() },
                                    modifier = Modifier.testTag("stt_test_simulated_button"),
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, CapkidiCyan.copy(alpha = 0.6f))
                                ) {
                                    Text(
                                        text = "TEST AUDIO",
                                        color = CapkidiCyan
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(14.dp))
                            HorizontalDivider(color = CapkidiSurfaceBorder)
                            Spacer(modifier = Modifier.height(10.dp))

                            val stt = uiState.lastSttResult
                            TelemetryRow("Provider", stt?.provider?.displayName ?: "-")
                            TelemetryRow(
                                "Model",
                                if (stt != null && stt.model.isNotBlank()) {
                                    buildString {
                                        append(stt.model)
                                        stt.slotUsed?.let { append(" [${it.displayName}]") }
                                        if (stt.fallbackUsed) append(" (Failover)")
                                    }
                                } else {
                                    "-"
                                }
                            )
                            TelemetryRow("Transcription", stt?.text?.ifBlank { "-" } ?: "-")
                            TelemetryRow(
                                "Confidence",
                                if (stt != null && stt.success) {
                                    String.format(Locale.US, "%.0f%%", stt.confidence * 100f)
                                } else {
                                    "-"
                                }
                            )
                            TelemetryRow("Latency", if (stt != null) "${stt.latencyMs} ms" else "-")
                            TelemetryRow(
                                label = "Status",
                                value = when {
                                    stt == null -> "Ready"
                                    stt.success -> "SUCCESS"
                                    else -> "FAILED: ${stt.error?.message ?: stt.error?.type?.name}"
                                },
                                valueColor = when {
                                    stt == null -> CapkidiTextMuted
                                    stt.success -> CapkidiEmerald
                                    else -> CapkidiCoralError
                                }
                            )
                        }
                    }
                }

                // 4. TTS TEST SECTION (Required by Step 4 specification)
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        color = CapkidiSurface,
                        border = BorderStroke(1.dp, CapkidiSurfaceBorder)
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.VolumeUp,
                                    contentDescription = null,
                                    tint = CapkidiCyan,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "TTS TEST",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = CapkidiTextPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Synthesize speech through TTS Primary -> Fallback -> Backup and play audio on device speaker.",
                                style = MaterialTheme.typography.bodySmall,
                                color = CapkidiTextSecondary
                            )

                            Spacer(modifier = Modifier.height(10.dp))

                            OutlinedTextField(
                                value = uiState.ttsInputText,
                                onValueChange = { viewModel.updateTtsInputText(it) },
                                label = { Text("Input Text") },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("tts_input_text_field"),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = CapkidiCyan,
                                    unfocusedBorderColor = CapkidiSurfaceBorder,
                                    focusedTextColor = CapkidiTextPrimary,
                                    unfocusedTextColor = CapkidiTextPrimary
                                )
                            )

                            Spacer(modifier = Modifier.height(12.dp))

                            Button(
                                onClick = { viewModel.runTtsSpeakTest() },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("tts_speak_button"),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = CapkidiCyan,
                                    contentColor = Color(0xFF04131D)
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.VolumeUp,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "SPEAK",
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            Spacer(modifier = Modifier.height(14.dp))
                            HorizontalDivider(color = CapkidiSurfaceBorder)
                            Spacer(modifier = Modifier.height(10.dp))

                            val tts = uiState.lastTtsResult
                            TelemetryRow("Provider", tts?.provider?.displayName ?: "-")
                            TelemetryRow(
                                "Model",
                                if (tts != null && tts.model.isNotBlank()) {
                                    buildString {
                                        append(tts.model)
                                        tts.slotUsed?.let { append(" [${it.displayName}]") }
                                        if (tts.fallbackUsed) append(" (Failover)")
                                    }
                                } else {
                                    "-"
                                }
                            )
                            TelemetryRow("Latency", if (tts != null) "${tts.latencyMs} ms" else "-")
                            TelemetryRow(
                                label = "Status",
                                value = when {
                                    tts == null -> "Ready"
                                    tts.success -> "SUCCESS (Audio Played)"
                                    else -> "FAILED (Text Displayed Only): ${tts.error?.message ?: tts.error?.type?.name}"
                                },
                                valueColor = when {
                                    tts == null -> CapkidiTextMuted
                                    tts.success -> CapkidiEmerald
                                    else -> CapkidiCoralError
                                }
                            )
                        }
                    }
                }

                // 5. WAKE WORD ("Hey Cap") + FULL VOICE PIPELINE TEST
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        color = CapkidiSurface,
                        border = BorderStroke(1.dp, CapkidiCyan.copy(alpha = 0.45f))
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Outlined.RecordVoiceOver,
                                    contentDescription = null,
                                    tint = CapkidiCyan,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "WAKE WORD (\"${uiState.wakePhrase}\") & FULL PIPELINE",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = CapkidiTextPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Wake Word -> STT -> MasterOrchestrator -> Android Tool -> Response -> TTS -> Speaker",
                                style = MaterialTheme.typography.bodySmall,
                                color = CapkidiTextSecondary
                            )

                            Spacer(modifier = Modifier.height(10.dp))

                            OutlinedTextField(
                                value = uiState.wakeCommandInput,
                                onValueChange = { viewModel.updateWakeCommandInput(it) },
                                label = { Text("Spoken Utterance with Wake Word") },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("wake_pipeline_input"),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = CapkidiCyan,
                                    unfocusedBorderColor = CapkidiSurfaceBorder,
                                    focusedTextColor = CapkidiTextPrimary,
                                    unfocusedTextColor = CapkidiTextPrimary
                                )
                            )

                            Spacer(modifier = Modifier.height(10.dp))

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                AssistChip(
                                    onClick = {
                                        val cmd = "${uiState.wakePhrase}, nyalakan senter"
                                        viewModel.updateWakeCommandInput(cmd)
                                        viewModel.runWakeWordAndFullPipelineTest(cmd)
                                    },
                                    label = { Text("\"${uiState.wakePhrase}, nyalakan senter\"") },
                                    modifier = Modifier.testTag("chip_wake_flashlight")
                                )
                                AssistChip(
                                    onClick = {
                                        val cmd = "${uiState.wakePhrase}, bangunin gua jam 6"
                                        viewModel.updateWakeCommandInput(cmd)
                                        viewModel.runWakeWordAndFullPipelineTest(cmd)
                                    },
                                    label = { Text("\"${uiState.wakePhrase}, bangunin gua jam 6\"") },
                                    modifier = Modifier.testTag("chip_wake_alarm")
                                )
                                AssistChip(
                                    onClick = {
                                        val cmd = "${uiState.wakePhrase}, timer 10 menit"
                                        viewModel.updateWakeCommandInput(cmd)
                                        viewModel.runWakeWordAndFullPipelineTest(cmd)
                                    },
                                    label = { Text("\"${uiState.wakePhrase}, timer 10 menit\"") },
                                    modifier = Modifier.testTag("chip_wake_timer")
                                )
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            Button(
                                onClick = { viewModel.runWakeWordAndFullPipelineTest() },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("run_full_voice_pipeline_button"),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = CapkidiIndigo,
                                    contentColor = Color.White
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Bolt,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "RUN WAKE WORD + FULL PIPELINE",
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            uiState.lastPipelineReport?.let { report ->
                                Spacer(modifier = Modifier.height(14.dp))
                                HorizontalDivider(color = CapkidiSurfaceBorder)
                                Spacer(modifier = Modifier.height(10.dp))

                                TelemetryRow(
                                    "Wake Word Detected",
                                    if (report.wakeWordTriggered) "YES (\"${report.wakePhraseUsed}\")" else "Manual / Push-to-Talk"
                                )
                                TelemetryRow(
                                    "STT Transcription",
                                    report.sttResult?.text ?: "-"
                                )
                                TelemetryRow(
                                    "MasterOrchestrator Intent",
                                    report.orchestratorReport?.intentCategory?.name ?: "-"
                                )
                                TelemetryRow(
                                    "Selected Tool",
                                    report.orchestratorReport?.toolCall?.toolName ?: "(Chat / No Tool)"
                                )
                                TelemetryRow(
                                    "Tool Execution Status",
                                    when (report.orchestratorReport?.toolResult?.success) {
                                        true -> "SUCCESS"
                                        false -> "FAILED (${report.orchestratorReport.toolResult.error?.name ?: "ERROR"})"
                                        null -> "-"
                                    }
                                )
                                TelemetryRow(
                                    "AI / Assistant Response",
                                    report.responseText.ifBlank { "-" }
                                )
                                TelemetryRow(
                                    "TTS Delivery",
                                    when {
                                        report.ttsResult?.success == true ->
                                            "Audio Played via ${report.ttsResult.provider?.displayName} (${report.ttsResult.model})"
                                        report.textOnlyFallbackDisplayed ->
                                            "Text-Only Fallback (TTS Failed/Unavailable)"
                                        else -> "-"
                                    }
                                )
                                TelemetryRow(
                                    "Total Pipeline Latency",
                                    "${report.totalPipelineLatencyMs} ms"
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
}

@Composable
private fun TelemetryRow(
    label: String,
    value: String,
    valueColor: Color = CapkidiTextPrimary
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = "$label:",
            style = MaterialTheme.typography.bodySmall,
            color = CapkidiTextMuted,
            modifier = Modifier.weight(0.38f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = valueColor,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(0.62f)
        )
    }
}
