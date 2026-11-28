package com.example.feature.assistant

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.core.model.OrbState
import com.example.core.orchestrator.OrchestratorExecutionReport
import com.example.core.ui.CapkidiOrb
import com.example.ui.theme.CapkidiCoralError
import com.example.ui.theme.CapkidiCyan
import com.example.ui.theme.CapkidiEmerald
import com.example.ui.theme.CapkidiSurface
import com.example.ui.theme.CapkidiSurfaceBorder
import com.example.ui.theme.CapkidiSurfaceElevated
import com.example.ui.theme.CapkidiTextMuted
import com.example.ui.theme.CapkidiTextPrimary
import com.example.ui.theme.CapkidiTextSecondary

/**
 * Interactive CAPKIDI Assistant Companion Sheet opened via "Open Assistant" on the Home Screen.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AssistantQuickSheet(
    orbState: OrbState,
    hasOverlayPermission: Boolean,
    isFloatingServiceActive: Boolean,
    lastOrchestratorReport: OrchestratorExecutionReport?,
    onSendCommand: (String) -> Unit,
    onOpenToolsTest: () -> Unit,
    onOpenVoiceTest: () -> Unit = {},
    onSelectOrbState: (OrbState) -> Unit,
    onRequestOverlayPermission: () -> Unit,
    onToggleFloatingFoundation: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var commandText by rememberSaveable { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = CapkidiSurface,
        contentColor = CapkidiTextPrimary,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .background(
                                color = if (orbState == OrbState.ERROR) CapkidiCoralError else CapkidiCyan,
                                shape = CircleShape
                            )
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "CAPKIDI COMPANION",
                        style = MaterialTheme.typography.labelLarge,
                        color = CapkidiTextSecondary
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("close_assistant_sheet_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Close assistant panel",
                        tint = CapkidiTextSecondary
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            CapkidiOrb(
                state = orbState,
                size = 136.dp,
                onClick = { onSelectOrbState(orbState.next()) },
                onLongPress = { onSelectOrbState(OrbState.LISTENING) }
            )

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = orbState.displayName,
                style = MaterialTheme.typography.titleLarge,
                color = if (orbState == OrbState.ERROR) CapkidiCoralError else CapkidiCyan
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = lastOrchestratorReport?.finalResponse ?: orbState.statusSubtitle,
                style = MaterialTheme.typography.bodyLarge,
                color = CapkidiTextPrimary,
                textAlign = TextAlign.Center,
                modifier = Modifier.testTag("assistant_sheet_response_text")
            )

            if (lastOrchestratorReport?.toolCall != null) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Tool: ${lastOrchestratorReport.toolCall.toolName} (${
                        if (lastOrchestratorReport.toolResult?.success == true) "Success" else "Failed"
                    })",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (lastOrchestratorReport.toolResult?.success == true) {
                        CapkidiEmerald
                    } else {
                        CapkidiCoralError
                    }
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Natural Language Command Input to MasterOrchestrator
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = commandText,
                    onValueChange = { commandText = it },
                    placeholder = { Text("Bangunin gua jam 6 / Timer 10 menit...") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("assistant_sheet_command_input"),
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CapkidiCyan,
                        unfocusedBorderColor = CapkidiSurfaceBorder,
                        focusedTextColor = CapkidiTextPrimary,
                        unfocusedTextColor = CapkidiTextPrimary
                    )
                )
                Button(
                    onClick = {
                        if (commandText.isNotBlank()) {
                            onSendCommand(commandText)
                            commandText = ""
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CapkidiCyan,
                        contentColor = Color(0xFF04131D)
                    ),
                    modifier = Modifier
                        .height(52.dp)
                        .testTag("assistant_sheet_send_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.Send,
                        contentDescription = "Send command"
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // State Simulator Chips
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OrbState.entries.forEach { candidate ->
                    val selected = candidate == orbState
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectOrbState(candidate) },
                        label = {
                            Text(
                                text = candidate.displayName,
                                style = MaterialTheme.typography.labelMedium
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = CapkidiSurfaceElevated,
                            labelColor = CapkidiTextSecondary,
                            selectedContainerColor = if (candidate == OrbState.ERROR) {
                                CapkidiCoralError.copy(alpha = 0.2f)
                            } else {
                                CapkidiCyan.copy(alpha = 0.18f)
                            },
                            selectedLabelColor = if (candidate == OrbState.ERROR) {
                                CapkidiCoralError
                            } else {
                                CapkidiCyan
                            }
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = CapkidiSurfaceBorder,
                            selectedBorderColor = if (candidate == OrbState.ERROR) {
                                CapkidiCoralError
                            } else {
                                CapkidiCyan
                            }
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onOpenVoiceTest,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("sheet_open_voice_test_button"),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, CapkidiCyan.copy(alpha = 0.6f)),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = CapkidiCyan
                    )
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Mic,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Voice Test",
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                OutlinedButton(
                    onClick = onOpenToolsTest,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("sheet_open_tools_test_button"),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, CapkidiCyan.copy(alpha = 0.6f)),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = CapkidiCyan
                    )
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Build,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Tools Test",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Floating Overlay Foundation Status Card
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = CapkidiSurfaceElevated,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (hasOverlayPermission) {
                        CapkidiCyan.copy(alpha = 0.35f)
                    } else {
                        CapkidiCoralError.copy(alpha = 0.45f)
                    }
                )
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (hasOverlayPermission) {
                                Icons.Outlined.CheckCircle
                            } else {
                                Icons.Outlined.WarningAmber
                            },
                            contentDescription = "Overlay Permission Status",
                            tint = if (hasOverlayPermission) CapkidiEmerald else CapkidiCoralError,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Floating Window Foundation",
                            style = MaterialTheme.typography.titleMedium,
                            color = CapkidiTextPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = if (hasOverlayPermission) {
                            if (isFloatingServiceActive) {
                                "Overlay permission is active. Floating Assistant service foundation is running."
                            } else {
                                "Overlay permission is granted. CAPKIDI is ready to float above other applications."
                            }
                        } else {
                            "Overlay permission ('Display over other apps') has not been granted yet."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = CapkidiTextSecondary
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    if (!hasOverlayPermission) {
                        Button(
                            onClick = onRequestOverlayPermission,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("sheet_grant_overlay_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CapkidiCyan,
                                contentColor = Color(0xFF04131D)
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Layers,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Grant Overlay Permission",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    } else {
                        OutlinedButton(
                            onClick = onToggleFloatingFoundation,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("sheet_toggle_floating_service_button"),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, CapkidiCyan.copy(alpha = 0.6f)),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = CapkidiCyan
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Layers,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isFloatingServiceActive) {
                                    "Stop Floating Service Foundation"
                                } else {
                                    "Activate Floating Service Foundation"
                                },
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Step 4 Voice System, Master Orchestrator & Android Tools Active",
                style = MaterialTheme.typography.bodyMedium,
                color = CapkidiTextMuted
            )
        }
    }
}
