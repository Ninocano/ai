package com.example.feature.settings.ai

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.NetworkCheck
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.ai.AICategory
import com.example.core.ai.CapabilityInspector
import com.example.core.ai.ModelCapability
import com.example.core.ai.ModelSlotConfig
import com.example.core.ai.ProviderType
import com.example.core.ai.SlotPriority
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
 * Dedicated AI Models configuration screen (STEP 2).
 *
 * Allows configuring all 10 AI categories:
 * - Text, Reasoning, Tool, Vision, Notification, Research, Summary, Memory, Speech To Text, Text To Speech
 *
 * Each category contains 3 failover priority slots:
 * - PRIMARY
 * - FALLBACK
 * - BACKUP
 *
 * Each slot has:
 * - Provider (OpenRouter, Gemini, Custom API)
 * - Model ID (user-defined)
 * - Base URL (user-defined)
 * - API Key (Android Keystore masked display + Save / Update / Delete)
 * - Capabilities metadata + compatibility warning
 * - Enabled toggle
 * - TEST CONNECTION button
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AIModelsSettingsScreen(
    viewModel: AISettingsViewModel,
    initialCategory: AICategory = AICategory.TEXT,
    onNavigateBack: () -> Unit
) {
    BackHandler(onBack = onNavigateBack)

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val selectedCategory = uiState.selectedCategory
    val categoryGroup = uiState.snapshot.categories[selectedCategory]

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = CapkidiBackground,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "AI Models",
                            style = MaterialTheme.typography.headlineMedium,
                            color = CapkidiTextPrimary
                        )
                        Text(
                            text = "Primary • Fallback • Backup Routing",
                            style = MaterialTheme.typography.bodyMedium,
                            color = CapkidiTextMuted
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("ai_models_back_button")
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
            // Horizontal Category Selector Tabs for all 10 categories
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AICategory.entries.forEach { category ->
                    val isSelected = category == selectedCategory
                    FilterChip(
                        selected = isSelected,
                        onClick = { viewModel.selectCategory(category) },
                        label = {
                            Text(
                                text = category.displayName,
                                style = MaterialTheme.typography.labelLarge
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = CapkidiSurfaceElevated,
                            labelColor = CapkidiTextSecondary,
                            selectedContainerColor = CapkidiCyan.copy(alpha = 0.2f),
                            selectedLabelColor = CapkidiCyan
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = isSelected,
                            borderColor = CapkidiSurfaceBorder,
                            selectedBorderColor = CapkidiCyan
                        ),
                        modifier = Modifier.testTag("category_chip_${category.name.lowercase()}")
                    )
                }
            }

            // Status notice banner
            AnimatedVisibility(visible = uiState.statusNotice != null) {
                uiState.statusNotice?.let { notice ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 620.dp)
                            .padding(horizontal = 20.dp, vertical = 4.dp)
                            .clickable { viewModel.dismissNotice() },
                        shape = RoundedCornerShape(14.dp),
                        color = CapkidiSurfaceElevated,
                        border = BorderStroke(1.dp, CapkidiCyan.copy(alpha = 0.4f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = notice,
                                style = MaterialTheme.typography.bodyMedium,
                                color = CapkidiCyan,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "Tutup",
                                style = MaterialTheme.typography.labelMedium,
                                color = CapkidiTextMuted
                            )
                        }
                    }
                }
            }

            if (categoryGroup != null) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 620.dp),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    // Category header card showing required capabilities
                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(18.dp),
                            color = CapkidiSurfaceElevated,
                            border = BorderStroke(1.dp, CapkidiSurfaceBorder)
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(
                                    text = "${selectedCategory.displayName.uppercase()} ROUTING PIPELINE",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = CapkidiCyan
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = selectedCategory.description,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = CapkidiTextSecondary
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Required Capabilities: ${
                                        selectedCategory.requiredCapabilities()
                                            .joinToString { it.displayName }
                                    }",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = CapkidiIndigo
                                )
                            }
                        }
                    }

                    items(
                        items = categoryGroup.orderedSlots(),
                        key = { "${it.category.name}_${it.priority.name}" }
                    ) { slot ->
                        val targetId = "slot_${slot.category.name}_${slot.priority.name}"
                        val feedback = uiState.testFeedback?.takeIf { it.targetId == targetId }
                        val maskedKey = uiState.getMaskedKeyForSlot(slot)
                        val hasDedicatedKey = uiState.hasDedicatedSlotKey(slot)

                        ModelSlotConfigCard(
                            slot = slot,
                            maskedKeyDisplay = maskedKey,
                            hasDedicatedKey = hasDedicatedKey,
                            testFeedback = feedback,
                            onUpdateSlot = { provider, modelId, baseUrl, enabled ->
                                viewModel.updateSlot(
                                    slot = slot,
                                    newProvider = provider,
                                    newModelId = modelId,
                                    newBaseUrl = baseUrl,
                                    newEnabled = enabled
                                )
                            },
                            onToggleCapability = { cap ->
                                viewModel.toggleSlotCapability(slot, cap)
                            },
                            onSaveApiKey = { rawKey ->
                                viewModel.saveSlotApiKey(slot, rawKey)
                            },
                            onDeleteApiKey = {
                                viewModel.deleteSlotApiKey(slot)
                            },
                            onTestConnection = { currentSlot ->
                                viewModel.testSlotConnection(currentSlot)
                            }
                        )
                    }

                    item {
                        Spacer(modifier = Modifier.height(24.dp))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ModelSlotConfigCard(
    slot: ModelSlotConfig,
    maskedKeyDisplay: String,
    hasDedicatedKey: Boolean,
    testFeedback: ConnectionTestFeedback?,
    onUpdateSlot: (
        provider: ProviderType,
        modelId: String,
        baseUrl: String,
        enabled: Boolean
    ) -> Unit,
    onToggleCapability: (ModelCapability) -> Unit,
    onSaveApiKey: (String) -> Unit,
    onDeleteApiKey: () -> Unit,
    onTestConnection: (ModelSlotConfig) -> Unit
) {
    val slotTag = "${slot.category.name.lowercase()}_${slot.priority.name.lowercase()}"

    var modelIdInput by rememberSaveable(slot.category, slot.priority, slot.modelId) {
        mutableStateOf(slot.modelId)
    }
    var baseUrlInput by rememberSaveable(slot.category, slot.priority, slot.baseUrl) {
        mutableStateOf(slot.baseUrl)
    }
    var apiKeyInput by rememberSaveable(slot.category, slot.priority) {
        mutableStateOf("")
    }

    val liveDraftSlot = slot.copy(
        modelId = modelIdInput.trim(),
        baseUrl = baseUrlInput.trim()
    )
    val capabilityWarning = CapabilityInspector.getCapabilityWarning(liveDraftSlot)

    val badgeColor = when (slot.priority) {
        SlotPriority.PRIMARY -> CapkidiCyan
        SlotPriority.FALLBACK -> CapkidiIndigo
        SlotPriority.BACKUP -> CapkidiViolet
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("slot_card_$slotTag"),
        shape = RoundedCornerShape(22.dp),
        color = CapkidiSurface,
        border = BorderStroke(
            width = 1.dp,
            color = if (slot.enabled) badgeColor.copy(alpha = 0.45f) else CapkidiSurfaceBorder
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp)
        ) {
            // Slot Header: PRIORITY + Enabled Toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = slot.priority.name,
                        style = MaterialTheme.typography.titleLarge,
                        color = badgeColor,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = when (slot.priority) {
                            SlotPriority.PRIMARY -> "First choice model for ${slot.category.displayName}"
                            SlotPriority.FALLBACK -> "Automatic failover if Primary fails"
                            SlotPriority.BACKUP -> "Final backup slot if Fallback fails"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = CapkidiTextSecondary
                    )
                }

                Switch(
                    checked = slot.enabled,
                    onCheckedChange = { enabled ->
                        onUpdateSlot(slot.provider, modelIdInput, baseUrlInput, enabled)
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color(0xFF04131D),
                        checkedTrackColor = badgeColor,
                        uncheckedThumbColor = CapkidiTextSecondary,
                        uncheckedTrackColor = CapkidiSurfaceElevated,
                        uncheckedBorderColor = CapkidiSurfaceBorder
                    ),
                    modifier = Modifier.testTag("slot_enabled_switch_$slotTag")
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Provider Selector Chips
            Text(
                text = "Provider",
                style = MaterialTheme.typography.labelLarge,
                color = CapkidiTextSecondary
            )
            Spacer(modifier = Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ProviderType.entries.forEach { providerOption ->
                    val isSelected = slot.provider == providerOption
                    FilterChip(
                        selected = isSelected,
                        onClick = {
                            val newBase = providerOption.defaultBaseUrl
                            baseUrlInput = newBase
                            onUpdateSlot(providerOption, modelIdInput, newBase, slot.enabled)
                        },
                        label = { Text(providerOption.displayName) },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = CapkidiSurfaceElevated,
                            labelColor = CapkidiTextSecondary,
                            selectedContainerColor = badgeColor.copy(alpha = 0.22f),
                            selectedLabelColor = badgeColor
                        ),
                        modifier = Modifier.testTag(
                            "slot_provider_${slotTag}_${providerOption.name.lowercase()}"
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Model ID Field (User-defined, never hardcoded)
            OutlinedTextField(
                value = modelIdInput,
                onValueChange = { newValue ->
                    modelIdInput = newValue
                    onUpdateSlot(slot.provider, newValue, baseUrlInput, slot.enabled)
                },
                label = { Text("Model ID") },
                placeholder = {
                    Text(
                        when (slot.provider) {
                            ProviderType.OPENROUTER -> "e.g. openai/gpt-4o-mini or anthropic/claude-3.7-sonnet"
                            ProviderType.GEMINI -> "e.g. gemini-2.0-flash"
                            ProviderType.CUSTOM_API -> "e.g. gpt-4o-mini or deepseek-chat"
                        }
                    )
                },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("slot_model_id_input_$slotTag"),
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = badgeColor,
                    unfocusedBorderColor = CapkidiSurfaceBorder,
                    focusedTextColor = CapkidiTextPrimary,
                    unfocusedTextColor = CapkidiTextPrimary,
                    focusedLabelColor = badgeColor,
                    unfocusedLabelColor = CapkidiTextSecondary
                )
            )

            // Live OpenRouter / Model Capability Warning Banner
            AnimatedVisibility(visible = capabilityWarning != null) {
                capabilityWarning?.let { warningText ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp)
                            .testTag("slot_capability_warning_$slotTag"),
                        shape = RoundedCornerShape(12.dp),
                        color = CapkidiCoralError.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, CapkidiCoralError.copy(alpha = 0.5f))
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.WarningAmber,
                                contentDescription = "Capability Warning",
                                tint = CapkidiCoralError,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = warningText,
                                style = MaterialTheme.typography.bodyMedium,
                                color = CapkidiCoralError,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Base URL Field
            OutlinedTextField(
                value = baseUrlInput,
                onValueChange = { newUrl ->
                    baseUrlInput = newUrl
                    onUpdateSlot(slot.provider, modelIdInput, newUrl, slot.enabled)
                },
                label = { Text("Base URL") },
                placeholder = { Text(slot.provider.defaultBaseUrl) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("slot_base_url_input_$slotTag"),
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = badgeColor,
                    unfocusedBorderColor = CapkidiSurfaceBorder,
                    focusedTextColor = CapkidiTextPrimary,
                    unfocusedTextColor = CapkidiTextPrimary,
                    focusedLabelColor = badgeColor,
                    unfocusedLabelColor = CapkidiTextSecondary
                )
            )

            Spacer(modifier = Modifier.height(12.dp))

            // API Key status & input (Masked Keystore view)
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = CapkidiSurfaceElevated,
                border = BorderStroke(1.dp, CapkidiSurfaceBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Key,
                            contentDescription = null,
                            tint = if (maskedKeyDisplay.isNotBlank()) CapkidiEmerald else CapkidiTextMuted,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "API Key (Masked)",
                                style = MaterialTheme.typography.labelMedium,
                                color = CapkidiTextMuted
                            )
                            Text(
                                text = maskedKeyDisplay.ifBlank { "Belum diatur" },
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (maskedKeyDisplay.isNotBlank()) {
                                    CapkidiEmerald
                                } else {
                                    CapkidiTextSecondary
                                },
                                modifier = Modifier.testTag("slot_masked_key_$slotTag")
                            )
                        }
                    }

                    if (hasDedicatedKey) {
                        IconButton(
                            onClick = onDeleteApiKey,
                            modifier = Modifier.testTag("slot_delete_key_$slotTag")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = "Delete slot API key",
                                tint = CapkidiCoralError
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = apiKeyInput,
                    onValueChange = { apiKeyInput = it },
                    label = { Text("API Key (Optional override / save)") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("slot_api_key_input_$slotTag"),
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = badgeColor,
                        unfocusedBorderColor = CapkidiSurfaceBorder,
                        focusedTextColor = CapkidiTextPrimary,
                        unfocusedTextColor = CapkidiTextPrimary,
                        focusedLabelColor = badgeColor,
                        unfocusedLabelColor = CapkidiTextSecondary
                    )
                )

                Button(
                    onClick = {
                        if (apiKeyInput.isNotBlank()) {
                            onSaveApiKey(apiKeyInput)
                            apiKeyInput = ""
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = badgeColor,
                        contentColor = Color(0xFF04131D)
                    ),
                    modifier = Modifier
                        .height(52.dp)
                        .testTag("slot_save_key_button_$slotTag")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Save,
                        contentDescription = "Save Key",
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Model Capabilities Chips
            Text(
                text = "Model Capabilities Metadata",
                style = MaterialTheme.typography.labelLarge,
                color = CapkidiTextSecondary
            )
            Spacer(modifier = Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ModelCapability.entries.forEach { capability ->
                    val hasCap = capability in slot.capabilities
                    FilterChip(
                        selected = hasCap,
                        onClick = { onToggleCapability(capability) },
                        label = {
                            Text(
                                text = capability.displayName,
                                style = MaterialTheme.typography.labelMedium
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = CapkidiSurfaceElevated,
                            labelColor = CapkidiTextMuted,
                            selectedContainerColor = badgeColor.copy(alpha = 0.18f),
                            selectedLabelColor = badgeColor
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // TEST CONNECTION button
            OutlinedButton(
                onClick = {
                    if (apiKeyInput.isNotBlank()) {
                        onSaveApiKey(apiKeyInput)
                        apiKeyInput = ""
                    }
                    val currentSlot = slot.copy(
                        modelId = modelIdInput.trim(),
                        baseUrl = baseUrlInput.trim().ifBlank { slot.provider.defaultBaseUrl }
                    )
                    onUpdateSlot(
                        currentSlot.provider,
                        currentSlot.modelId,
                        currentSlot.baseUrl,
                        currentSlot.enabled
                    )
                    onTestConnection(currentSlot)
                },
                enabled = testFeedback?.isRunning != true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("slot_test_connection_button_$slotTag"),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.7f)),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = badgeColor
                )
            ) {
                if (testFeedback?.isRunning == true) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        color = badgeColor,
                        strokeWidth = 2.dp
                    )
                } else {
                    Icon(
                        imageVector = Icons.Outlined.NetworkCheck,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "TEST CONNECTION",
                    style = MaterialTheme.typography.labelLarge
                )
            }

            // Connection Test Feedback
            if (testFeedback != null && !testFeedback.isRunning) {
                Spacer(modifier = Modifier.height(10.dp))
                val isSuccess = testFeedback.success == true
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("slot_test_result_$slotTag"),
                    shape = RoundedCornerShape(12.dp),
                    color = if (isSuccess) {
                        CapkidiEmerald.copy(alpha = 0.12f)
                    } else {
                        CapkidiCoralError.copy(alpha = 0.14f)
                    },
                    border = BorderStroke(
                        1.dp,
                        if (isSuccess) CapkidiEmerald.copy(alpha = 0.5f) else CapkidiCoralError.copy(alpha = 0.5f)
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (isSuccess) {
                                Icons.Outlined.CheckCircle
                            } else {
                                Icons.Outlined.ErrorOutline
                            },
                            contentDescription = null,
                            tint = if (isSuccess) CapkidiEmerald else CapkidiCoralError,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = testFeedback.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (isSuccess) CapkidiEmerald else CapkidiCoralError,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Latency: ${testFeedback.latencyMs} ms",
                                style = MaterialTheme.typography.labelMedium,
                                color = CapkidiTextSecondary
                            )
                        }
                    }
                }
            }
        }
    }
}
