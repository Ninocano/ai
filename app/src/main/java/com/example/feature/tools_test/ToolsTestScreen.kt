package com.example.feature.tools_test

import android.Manifest
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.orchestrator.OrchestratorExecutionReport
import com.example.core.tools.CapkidiPermission
import com.example.core.tools.CapkidiTool
import com.example.core.tools.PermissionManager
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
import com.example.ui.theme.CapkidiViolet

/**
 * Dedicated TOOLS TEST console screen (STEP 3).
 *
 * Displays:
 * 1. Master Orchestrator Natural Language Command Runner + 7 Final Test Presets
 * 2. Live Execution Result Card:
 *    - Tool
 *    - Arguments
 *    - Result & CAPKIDI Response
 *    - Success / Failure
 *    - Error (with quick Permission grant action if PERMISSION_REQUIRED)
 * 3. Individual Tool Test Cards for:
 *    - CREATE_ALARM
 *    - CREATE_TIMER
 *    - OPEN_APP
 *    - FLASHLIGHT_ON
 *    - FLASHLIGHT_OFF
 *    - GET_TIME
 *    - MEDIA_PLAY
 *    - MEDIA_PAUSE
 *    - MEDIA_NEXT
 *    - MEDIA_PREVIOUS
 *    (plus volume, reminder, camera, and foundation tools)
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ToolsTestScreen(
    viewModel: ToolsTestViewModel,
    permissionManager: PermissionManager,
    onNavigateBack: () -> Unit
) {
    BackHandler(onBack = onNavigateBack)

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    // Runtime permission launcher for CAMERA when user clicks Grant Permission
    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        // User can re-run the tool immediately after granting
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
                            text = "TOOLS TEST",
                            style = MaterialTheme.typography.headlineMedium,
                            color = CapkidiTextPrimary
                        )
                        Text(
                            text = "MasterOrchestrator • ToolRegistry • Android APIs",
                            style = MaterialTheme.typography.bodyMedium,
                            color = CapkidiTextMuted
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("tools_test_back_button")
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
                .widthIn(max = 620.dp),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // 1. MASTER ORCHESTRATOR NATURAL LANGUAGE RUNNER + 7 FINAL TEST PRESETS
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    color = CapkidiSurface,
                    border = BorderStroke(1.dp, CapkidiCyan.copy(alpha = 0.4f))
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Text(
                            text = "MASTER ORCHESTRATOR (NATURAL LANGUAGE)",
                            style = MaterialTheme.typography.labelLarge,
                            color = CapkidiCyan
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Ketik perintah natural atau pilih salah satu dari 7 Final Test preset di bawah:",
                            style = MaterialTheme.typography.bodyMedium,
                            color = CapkidiTextSecondary
                        )
                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ToolsTestViewModel.FINAL_TEST_PRESETS.forEachIndexed { idx, (label, cmd) ->
                                FilterChip(
                                    selected = uiState.naturalCommandInput == cmd,
                                    onClick = { viewModel.runNaturalCommand(cmd) },
                                    label = { Text(label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        containerColor = CapkidiSurfaceElevated,
                                        labelColor = CapkidiTextSecondary,
                                        selectedContainerColor = CapkidiCyan.copy(alpha = 0.2f),
                                        selectedLabelColor = CapkidiCyan
                                    ),
                                    modifier = Modifier.testTag("preset_test_${idx + 1}")
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        OutlinedTextField(
                            value = uiState.naturalCommandInput,
                            onValueChange = { viewModel.updateNaturalCommand(it) },
                            label = { Text("Perintah User") },
                            placeholder = { Text("Contoh: Bangunin gua jam 6") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("orchestrator_command_input"),
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = CapkidiCyan,
                                unfocusedBorderColor = CapkidiSurfaceBorder,
                                focusedTextColor = CapkidiTextPrimary,
                                unfocusedTextColor = CapkidiTextPrimary,
                                focusedLabelColor = CapkidiCyan,
                                unfocusedLabelColor = CapkidiTextSecondary
                            )
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        Button(
                            onClick = { viewModel.runNaturalCommand() },
                            enabled = !uiState.isExecuting,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("orchestrator_run_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CapkidiCyan,
                                contentColor = Color(0xFF04131D)
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "RUN ORCHESTRATOR",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // 2. EXECUTION RESULT TELEMETRY CARD (Tool, Arguments, Result, Success/Failure, Error)
            item {
                ToolExecutionReportCard(
                    report = uiState.lastReport,
                    onRequestPermission = { missingPerm ->
                        when (missingPerm) {
                            CapkidiPermission.CAMERA ->
                                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                            CapkidiPermission.MICROPHONE ->
                                cameraPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            else ->
                                context.startActivity(
                                    permissionManager.createSettingsIntent(missingPerm)
                                )
                        }
                    }
                )
            }

            // 3. SECTION HEADER FOR INDIVIDUAL TOOLS LIST
            item {
                Column(modifier = Modifier.padding(horizontal = 4.dp)) {
                    Text(
                        text = "REGISTERED ANDROID TOOLS (${uiState.registeredTools.size})",
                        style = MaterialTheme.typography.labelLarge,
                        color = CapkidiCyan
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Tekan tombol TEST pada masing-masing tool untuk menguji eksekusi Android API secara langsung.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = CapkidiTextSecondary
                    )
                }
            }

            // 4. INDIVIDUAL TOOL CARDS WITH TEST BUTTON
            items(
                items = uiState.registeredTools,
                key = { it.name }
            ) { tool ->
                IndividualToolTestCard(
                    tool = tool,
                    uiState = uiState,
                    onUpdateAlarm = { h, m, l -> viewModel.updateAlarmArgs(h, m, l) },
                    onUpdateTimer = { d, u -> viewModel.updateTimerArgs(d, u) },
                    onUpdateOpenApp = { app -> viewModel.updateOpenAppTarget(app) },
                    onUpdateReminder = { t, m -> viewModel.updateReminderArgs(t, m) },
                    onClickTest = { viewModel.testIndividualTool(tool.name) }
                )
            }

            // 5. SAFE TOOL AUDIT LOGS
            if (uiState.safeToolLogs.isNotEmpty()) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        color = CapkidiSurface,
                        border = BorderStroke(1.dp, CapkidiSurfaceBorder)
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Text(
                                text = "SAFE TOOL LOGS (INTENT • TOOL • PERMISSION • TIME)",
                                style = MaterialTheme.typography.labelLarge,
                                color = CapkidiCyan
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            uiState.safeToolLogs.take(8).forEach { log ->
                                Text(
                                    text = "[${log.incomingIntent}] tool=${log.selectedTool} args=${log.argumentsSummary} perm=${log.permissionState} (${log.executionTimeMs}ms) -> ${if (log.success) "SUCCESS" else "FAIL:${log.errorType}"}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (log.success) CapkidiTextSecondary else CapkidiCoralError,
                                    modifier = Modifier.padding(vertical = 3.dp)
                                )
                            }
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
private fun ToolExecutionReportCard(
    report: OrchestratorExecutionReport?,
    onRequestPermission: (CapkidiPermission) -> Unit
) {
    val toolResult = report?.toolResult
    val isSuccess = toolResult?.success ?: (report != null)
    val statusColor = when {
        report == null -> CapkidiTextSecondary
        isSuccess -> CapkidiEmerald
        else -> CapkidiCoralError
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("tools_test_result_card"),
        shape = RoundedCornerShape(22.dp),
        color = CapkidiSurface,
        border = BorderStroke(
            1.dp,
            if (report == null) CapkidiSurfaceBorder else statusColor.copy(alpha = 0.5f)
        )
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "TOOL EXECUTION RESULT",
                    style = MaterialTheme.typography.labelLarge,
                    color = CapkidiCyan
                )
                if (report != null) {
                    Icon(
                        imageVector = if (isSuccess) {
                            Icons.Outlined.CheckCircle
                        } else {
                            Icons.Outlined.ErrorOutline
                        },
                        contentDescription = null,
                        tint = statusColor,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            val toolNameDisplay = report?.toolCall?.toolName ?: (report?.intentCategory?.name ?: "-")
            val argsDisplay = report?.toolCall?.arguments?.takeIf { it.isNotEmpty() }
                ?.entries?.joinToString(", ", prefix = "{", postfix = "}") { "${it.key}: ${it.value}" }
                ?: "{}"
            val statusDisplay = when {
                report == null -> "IDLE"
                toolResult != null -> if (toolResult.success) "SUCCESS" else "FAILURE"
                else -> "CHAT / NO TOOL"
            }
            val errorDisplay = toolResult?.error?.name ?: "None"

            ReportRow("Tool", toolNameDisplay, "report_tool_name")
            ReportDivider()
            ReportRow("Arguments", argsDisplay, "report_tool_arguments")
            ReportDivider()
            ReportRow(
                label = "Success / Failure",
                value = statusDisplay,
                testTag = "report_tool_status",
                valueColor = statusColor
            )
            ReportDivider()
            ReportRow(
                label = "Error",
                value = errorDisplay,
                testTag = "report_tool_error",
                valueColor = if (toolResult?.error != null) CapkidiCoralError else CapkidiTextSecondary
            )
            ReportDivider()
            ReportRow(
                label = "Router & Latency",
                value = if (report != null) "${report.routerSource} (${report.totalLatencyMs} ms)" else "-",
                testTag = "report_tool_latency"
            )

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = "Result & CAPKIDI Response",
                style = MaterialTheme.typography.labelLarge,
                color = CapkidiTextSecondary
            )
            Spacer(modifier = Modifier.height(6.dp))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = CapkidiSurfaceElevated,
                border = BorderStroke(1.dp, CapkidiSurfaceBorder)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = report?.finalResponse ?: "Pilih tool atau jalankan perintah untuk melihat hasil.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (report == null) CapkidiTextSecondary else CapkidiTextPrimary,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.testTag("report_final_response")
                    )
                    if (toolResult != null && toolResult.data.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Data: ${
                                toolResult.data.entries.joinToString(", ") { "${it.key}=${it.value}" }
                            }",
                            style = MaterialTheme.typography.bodyMedium,
                            color = CapkidiCyan
                        )
                    }
                }
            }

            // If a permission was required, show a button to grant it
            val missingPerm = toolResult?.missingPermission
            if (missingPerm != null) {
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedButton(
                    onClick = { onRequestPermission(missingPerm) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("report_grant_permission_button"),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, CapkidiCoralError),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = CapkidiCoralError
                    )
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Security,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Izinkan ${missingPerm.displayName}")
                }
            }
        }
    }
}

@Composable
private fun IndividualToolTestCard(
    tool: CapkidiTool,
    uiState: ToolsTestUiState,
    onUpdateAlarm: (hour: String, minute: String, label: String) -> Unit,
    onUpdateTimer: (duration: String, unit: String) -> Unit,
    onUpdateOpenApp: (appName: String) -> Unit,
    onUpdateReminder: (title: String, minutes: String) -> Unit,
    onClickTest: () -> Unit
) {
    val badgeColor = if (tool.isFoundationOnly) CapkidiViolet else CapkidiCyan
    val toolTag = tool.name.lowercase()

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("tool_card_$toolTag"),
        shape = RoundedCornerShape(20.dp),
        color = CapkidiSurface,
        border = BorderStroke(1.dp, CapkidiSurfaceBorder)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.Build,
                            contentDescription = null,
                            tint = badgeColor,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = tool.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = CapkidiTextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = tool.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = CapkidiTextSecondary
                    )
                    if (tool.requiredPermissions.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Permission: ${
                                tool.requiredPermissions.joinToString { it.displayName }
                            }",
                            style = MaterialTheme.typography.labelMedium,
                            color = CapkidiIndigo
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Button(
                    onClick = onClickTest,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = badgeColor,
                        contentColor = Color(0xFF04131D)
                    ),
                    modifier = Modifier.testTag("test_button_$toolTag")
                ) {
                    Text(
                        text = "TEST",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Inline customizable parameters for parameterized tools
            when (tool.name) {
                "CREATE_ALARM" -> {
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = uiState.alarmHour,
                            onValueChange = {
                                onUpdateAlarm(it, uiState.alarmMinute, uiState.alarmLabel)
                            },
                            label = { Text("Hour (0-23)") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("alarm_hour_input"),
                            shape = RoundedCornerShape(12.dp)
                        )
                        OutlinedTextField(
                            value = uiState.alarmMinute,
                            onValueChange = {
                                onUpdateAlarm(uiState.alarmHour, it, uiState.alarmLabel)
                            },
                            label = { Text("Minute") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("alarm_minute_input"),
                            shape = RoundedCornerShape(12.dp)
                        )
                        OutlinedTextField(
                            value = uiState.alarmLabel,
                            onValueChange = {
                                onUpdateAlarm(uiState.alarmHour, uiState.alarmMinute, it)
                            },
                            label = { Text("Label") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1.4f)
                                .testTag("alarm_label_input"),
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                }

                "CREATE_TIMER" -> {
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = uiState.timerDuration,
                            onValueChange = { onUpdateTimer(it, uiState.timerUnit) },
                            label = { Text("Duration") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("timer_duration_input"),
                            shape = RoundedCornerShape(12.dp)
                        )
                        OutlinedTextField(
                            value = uiState.timerUnit,
                            onValueChange = { onUpdateTimer(uiState.timerDuration, it) },
                            label = { Text("Unit (minutes/seconds)") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1.4f)
                                .testTag("timer_unit_input"),
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                }

                "OPEN_APP" -> {
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = uiState.openAppTarget,
                        onValueChange = onUpdateOpenApp,
                        label = { Text("App Name or Package (e.g. Chrome, Settings, Capkidi)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("open_app_target_input"),
                        shape = RoundedCornerShape(12.dp)
                    )
                }

                "CREATE_REMINDER" -> {
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = uiState.reminderTitle,
                            onValueChange = { onUpdateReminder(it, uiState.reminderMinutes) },
                            label = { Text("Reminder Title") },
                            singleLine = true,
                            modifier = Modifier.weight(1.5f),
                            shape = RoundedCornerShape(12.dp)
                        )
                        OutlinedTextField(
                            value = uiState.reminderMinutes,
                            onValueChange = { onUpdateReminder(uiState.reminderTitle, it) },
                            label = { Text("Minutes") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReportRow(
    label: String,
    value: String,
    testTag: String,
    valueColor: Color = CapkidiTextPrimary
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = CapkidiTextSecondary
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = valueColor,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
private fun ReportDivider() {
    HorizontalDivider(
        thickness = 1.dp,
        color = CapkidiSurfaceBorder.copy(alpha = 0.55f)
    )
}
