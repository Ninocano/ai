package com.example.feature.ai_test

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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

/**
 * Dedicated internal AI Test console screen (STEP 2).
 *
 * Allows testing any [AICategory] (default `TEXT`) with input prompt (default `"Hello Capkidi"`),
 * and displays:
 * - Provider
 * - Model
 * - Response
 * - Latency
 * - Status
 * - Error (if any)
 * - Failover routing trace (Primary -> Fallback -> Backup)
 * - Safe audit logs (never displaying API keys)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AITestScreen(
    viewModel: AITestViewModel,
    onNavigateBack: () -> Unit
) {
    BackHandler(onBack = onNavigateBack)

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val isBusy = uiState.status == AITestStatus.THINKING || uiState.status == AITestStatus.STREAMING

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = CapkidiBackground,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "AI Test",
                            style = MaterialTheme.typography.headlineMedium,
                            color = CapkidiTextPrimary
                        )
                        Text(
                            text = "AIEngine • ModelRouter • Failover Diagnostic",
                            style = MaterialTheme.typography.bodyMedium,
                            color = CapkidiTextMuted
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("ai_test_back_button")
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
            // 1. REQUEST INPUT CARD
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    color = CapkidiSurface,
                    border = BorderStroke(1.dp, CapkidiSurfaceBorder)
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Text(
                            text = "Select Category",
                            style = MaterialTheme.typography.labelLarge,
                            color = CapkidiCyan
                        )
                        Spacer(modifier = Modifier.height(8.dp))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AICategory.entries.forEach { category ->
                                val selected = uiState.selectedCategory == category
                                FilterChip(
                                    selected = selected,
                                    onClick = { viewModel.selectCategory(category) },
                                    label = { Text(category.name) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        containerColor = CapkidiSurfaceElevated,
                                        labelColor = CapkidiTextSecondary,
                                        selectedContainerColor = CapkidiCyan.copy(alpha = 0.2f),
                                        selectedLabelColor = CapkidiCyan
                                    ),
                                    modifier = Modifier.testTag(
                                        "ai_test_category_${category.name.lowercase()}"
                                    )
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        OutlinedTextField(
                            value = uiState.promptInput,
                            onValueChange = { viewModel.updatePrompt(it) },
                            label = { Text("Input Prompt") },
                            placeholder = { Text("Hello Capkidi") },
                            minLines = 2,
                            maxLines = 4,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("ai_test_prompt_input"),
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

                        // Temperature & Streaming controls
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Temperature: ${
                                    String.format(Locale.US, "%.2f", uiState.temperature)
                                }",
                                style = MaterialTheme.typography.bodyMedium,
                                color = CapkidiTextSecondary
                            )
                            Text(
                                text = "Max Tokens: ${uiState.maxTokens}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = CapkidiTextSecondary
                            )
                        }
                        Slider(
                            value = uiState.temperature.toFloat(),
                            onValueChange = { viewModel.updateTemperature(it.toDouble()) },
                            valueRange = 0.0f..1.2f,
                            colors = SliderDefaults.colors(
                                thumbColor = CapkidiCyan,
                                activeTrackColor = CapkidiCyan,
                                inactiveTrackColor = CapkidiSurfaceBorder
                            )
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Streaming Foundation",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = CapkidiTextPrimary
                                )
                                Text(
                                    text = "Show 'Thinking...' then progressive text chunks",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = CapkidiTextSecondary
                                )
                            }
                            Switch(
                                checked = uiState.useStreaming,
                                onCheckedChange = { viewModel.toggleStreaming(it) },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color(0xFF04131D),
                                    checkedTrackColor = CapkidiCyan
                                ),
                                modifier = Modifier.testTag("ai_test_stream_switch")
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = { viewModel.runTest() },
                                enabled = !isBusy,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(52.dp)
                                    .testTag("ai_test_run_button"),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = CapkidiCyan,
                                    contentColor = Color(0xFF04131D)
                                )
                            ) {
                                if (isBusy) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        color = Color(0xFF04131D),
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Outlined.PlayArrow,
                                        contentDescription = null,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "TEST",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            if (isBusy) {
                                OutlinedButton(
                                    onClick = { viewModel.cancelRunningRequest() },
                                    modifier = Modifier
                                        .height(52.dp)
                                        .testTag("ai_test_cancel_button"),
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, CapkidiCoralError),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        contentColor = CapkidiCoralError
                                    )
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Cancel,
                                        contentDescription = "Cancel",
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Cancel")
                                }
                            }
                        }
                    }
                }
            }

            // 2. TELEMETRY & RESPONSE RESULT CARD
            item {
                val statusColor = when (uiState.status) {
                    AITestStatus.SUCCESS -> CapkidiEmerald
                    AITestStatus.FAILED -> CapkidiCoralError
                    AITestStatus.THINKING, AITestStatus.STREAMING -> CapkidiCyan
                    AITestStatus.CANCELLED -> CapkidiIndigo
                    AITestStatus.IDLE -> CapkidiTextSecondary
                }

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_test_result_card"),
                    shape = RoundedCornerShape(22.dp),
                    color = CapkidiSurface,
                    border = BorderStroke(1.dp, CapkidiSurfaceBorder)
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Text(
                            text = "EXECUTION RESULT",
                            style = MaterialTheme.typography.labelLarge,
                            color = CapkidiCyan
                        )
                        Spacer(modifier = Modifier.height(12.dp))

                        TelemetryMetricRow(
                            label = "Status",
                            value = uiState.status.label,
                            valueColor = statusColor,
                            testTag = "ai_test_status_value"
                        )
                        MetricDivider()
                        TelemetryMetricRow(
                            label = "Provider",
                            value = if (uiState.usedSlotDisplay != "-") {
                                "${uiState.providerDisplay} (${uiState.usedSlotDisplay})"
                            } else {
                                uiState.providerDisplay
                            },
                            testTag = "ai_test_provider_value"
                        )
                        MetricDivider()
                        TelemetryMetricRow(
                            label = "Model",
                            value = uiState.modelDisplay,
                            testTag = "ai_test_model_value"
                        )
                        MetricDivider()
                        TelemetryMetricRow(
                            label = "Latency",
                            value = "${uiState.latencyMs} ms",
                            testTag = "ai_test_latency_value"
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        // Response box
                        Text(
                            text = "Response",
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
                            Text(
                                text = when {
                                    uiState.status == AITestStatus.THINKING -> "Thinking..."
                                    uiState.responseText.isNotBlank() -> uiState.responseText
                                    else -> "Belum ada response."
                                },
                                style = MaterialTheme.typography.bodyLarge,
                                color = if (uiState.status == AITestStatus.THINKING) {
                                    CapkidiCyan
                                } else {
                                    CapkidiTextPrimary
                                },
                                modifier = Modifier
                                    .padding(14.dp)
                                    .testTag("ai_test_response_value")
                            )
                        }

                        // Error display if any
                        if (!uiState.errorText.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "Error",
                                style = MaterialTheme.typography.labelLarge,
                                color = CapkidiCoralError
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                color = CapkidiCoralError.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, CapkidiCoralError.copy(alpha = 0.5f))
                            ) {
                                Text(
                                    text = uiState.errorText.orEmpty(),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = CapkidiCoralError,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier
                                        .padding(14.dp)
                                        .testTag("ai_test_error_value")
                                )
                            }
                        }

                        // Failover Routing Trace (Primary -> Fallback -> Backup)
                        if (uiState.attempts.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = "ModelRouter Failover Trace",
                                style = MaterialTheme.typography.labelLarge,
                                color = CapkidiIndigo
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            uiState.attempts.forEach { attempt ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${attempt.priority.name} • ${attempt.provider.displayName} (${attempt.modelId})",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = CapkidiTextSecondary,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = if (attempt.success) {
                                            "OK (${attempt.latencyMs}ms)"
                                        } else {
                                            attempt.error?.typeName ?: "Failed"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (attempt.success) CapkidiEmerald else CapkidiCoralError
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 3. SAFE AUDIT LOGS (Verifying zero API keys appear in logs)
            if (uiState.safeLogs.isNotEmpty()) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        color = CapkidiSurface,
                        border = BorderStroke(1.dp, CapkidiSurfaceBorder)
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Text(
                                text = "SAFE AI LOGS (NO API KEYS / NO PROMPTS)",
                                style = MaterialTheme.typography.labelLarge,
                                color = CapkidiCyan
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            uiState.safeLogs.take(6).forEach { entry ->
                                Text(
                                    text = "[${entry.category}/${entry.slot}] provider=${entry.provider} model=${entry.model} latency=${entry.latencyMs}ms success=${entry.success}${
                                        entry.errorType?.let { " err=$it" }.orEmpty()
                                    }",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (entry.success) CapkidiTextSecondary else CapkidiCoralError,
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
private fun TelemetryMetricRow(
    label: String,
    value: String,
    testTag: String,
    valueColor: Color = CapkidiTextPrimary
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = CapkidiTextSecondary
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            color = valueColor,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
private fun MetricDivider() {
    HorizontalDivider(
        thickness = 1.dp,
        color = CapkidiSurfaceBorder.copy(alpha = 0.6f)
    )
}
