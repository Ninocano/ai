package com.example.feature.settings.ai

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.NetworkCheck
import androidx.compose.material.icons.outlined.Save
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.example.core.ai.AuthType
import com.example.core.ai.ProviderConfig
import com.example.core.ai.ProviderType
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

/**
 * Dedicated Providers configuration screen (STEP 2).
 *
 * Configures:
 * 1. OpenRouter (Base URL + Android Keystore API Key + Test Connection)
 * 2. Gemini (Base URL + Android Keystore API Key + Test Connection)
 * 3. Custom API (Base URL + Android Keystore API Key + Authentication Type + Test Connection)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProvidersSettingsScreen(
    viewModel: AISettingsViewModel,
    onNavigateBack: () -> Unit
) {
    BackHandler(onBack = onNavigateBack)

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = CapkidiBackground,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Providers",
                            style = MaterialTheme.typography.headlineMedium,
                            color = CapkidiTextPrimary
                        )
                        Text(
                            text = "OpenRouter • Gemini • Custom API (Android Keystore)",
                            style = MaterialTheme.typography.bodyMedium,
                            color = CapkidiTextMuted
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("providers_back_button")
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
            AnimatedVisibility(visible = uiState.statusNotice != null) {
                uiState.statusNotice?.let { notice ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 620.dp)
                            .padding(horizontal = 20.dp, vertical = 6.dp)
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

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 620.dp),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                items(ProviderType.entries, key = { it.name }) { providerType ->
                    val config = uiState.snapshot.providers[providerType]
                        ?: ProviderConfig(providerType = providerType)
                    val maskedKey = uiState.getMaskedKeyForProvider(providerType)
                    val targetId = "provider_${providerType.name}"
                    val feedback = uiState.testFeedback?.takeIf { it.targetId == targetId }

                    ProviderConfigCard(
                        config = config,
                        maskedKey = maskedKey,
                        testFeedback = feedback,
                        onSaveConfig = { baseUrl, authType, enabled, testModelId ->
                            viewModel.updateProviderConfig(
                                providerType = providerType,
                                baseUrl = baseUrl,
                                authType = authType,
                                enabled = enabled,
                                defaultTestModelId = testModelId
                            )
                        },
                        onSaveApiKey = { rawKey ->
                            viewModel.saveProviderApiKey(providerType, rawKey)
                        },
                        onDeleteApiKey = {
                            viewModel.deleteProviderApiKey(providerType)
                        },
                        onTestConnection = { currentBaseUrl, currentAuth, probeModel ->
                            val effectiveConfig = config.copy(
                                baseUrl = currentBaseUrl.ifBlank { providerType.defaultBaseUrl },
                                authType = currentAuth
                            )
                            viewModel.testProviderConnection(effectiveConfig, probeModel)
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProviderConfigCard(
    config: ProviderConfig,
    maskedKey: String,
    testFeedback: ConnectionTestFeedback?,
    onSaveConfig: (baseUrl: String, authType: AuthType, enabled: Boolean, testModelId: String) -> Unit,
    onSaveApiKey: (String) -> Unit,
    onDeleteApiKey: () -> Unit,
    onTestConnection: (baseUrl: String, authType: AuthType, probeModelId: String) -> Unit
) {
    val providerTag = config.providerType.name.lowercase()
    var baseUrlInput by rememberSaveable(config.baseUrl) { mutableStateOf(config.baseUrl) }
    var authTypeInput by remember(config.authType) { mutableStateOf(config.authType) }
    var enabledInput by remember(config.enabled) { mutableStateOf(config.enabled) }
    var probeModelInput by rememberSaveable(config.defaultTestModelId) {
        mutableStateOf(config.defaultTestModelId)
    }
    var apiKeyInput by rememberSaveable { mutableStateOf("") }

    LaunchedEffect(config.baseUrl) {
        baseUrlInput = config.baseUrl
    }

    val hasStoredKey = maskedKey.isNotBlank()

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("provider_card_$providerTag"),
        shape = RoundedCornerShape(22.dp),
        color = CapkidiSurface,
        border = BorderStroke(1.dp, CapkidiSurfaceBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
        ) {
            // Header Row: Provider Name + Enabled Toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = config.providerType.displayName,
                        style = MaterialTheme.typography.titleLarge,
                        color = CapkidiTextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = when (config.providerType) {
                            ProviderType.OPENROUTER -> "Primary Multi-Model AI Gateway"
                            ProviderType.GEMINI -> "Google Gemini OpenAI-Compatible API"
                            ProviderType.CUSTOM_API -> "Custom OpenAI-Compatible Endpoint"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = CapkidiTextSecondary
                    )
                }

                Switch(
                    checked = enabledInput,
                    onCheckedChange = { checked ->
                        enabledInput = checked
                        onSaveConfig(baseUrlInput, authTypeInput, checked, probeModelInput)
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color(0xFF04131D),
                        checkedTrackColor = CapkidiCyan,
                        uncheckedThumbColor = CapkidiTextSecondary,
                        uncheckedTrackColor = CapkidiSurfaceElevated,
                        uncheckedBorderColor = CapkidiSurfaceBorder
                    ),
                    modifier = Modifier.testTag("provider_switch_$providerTag")
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Base URL Input
            OutlinedTextField(
                value = baseUrlInput,
                onValueChange = { baseUrlInput = it },
                label = { Text("Base URL") },
                placeholder = { Text(config.providerType.defaultBaseUrl) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("provider_base_url_$providerTag"),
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

            // Custom API Authentication Type Selector
            if (config.providerType == ProviderType.CUSTOM_API) {
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "Authentication Type",
                    style = MaterialTheme.typography.labelLarge,
                    color = CapkidiTextSecondary
                )
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AuthType.entries.forEach { authOption ->
                        val selected = authTypeInput == authOption
                        FilterChip(
                            selected = selected,
                            onClick = {
                                authTypeInput = authOption
                                onSaveConfig(baseUrlInput, authOption, enabledInput, probeModelInput)
                            },
                            label = { Text(authOption.displayName) },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = CapkidiSurfaceElevated,
                                labelColor = CapkidiTextSecondary,
                                selectedContainerColor = CapkidiCyan.copy(alpha = 0.2f),
                                selectedLabelColor = CapkidiCyan
                            )
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Masked API Key Status Banner
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = CapkidiSurfaceElevated,
                border = BorderStroke(
                    1.dp,
                    if (hasStoredKey) CapkidiEmerald.copy(alpha = 0.4f) else CapkidiSurfaceBorder
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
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
                            tint = if (hasStoredKey) CapkidiEmerald else CapkidiTextMuted,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Stored API Key (Keystore)",
                                style = MaterialTheme.typography.labelMedium,
                                color = CapkidiTextMuted
                            )
                            Text(
                                text = if (hasStoredKey) maskedKey else "Belum ada API key tersimpan",
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (hasStoredKey) CapkidiEmerald else CapkidiTextSecondary,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.testTag("provider_masked_key_$providerTag")
                            )
                        }
                    }

                    if (hasStoredKey) {
                        IconButton(
                            onClick = onDeleteApiKey,
                            modifier = Modifier.testTag("provider_delete_key_$providerTag")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = "Delete API Key",
                                tint = CapkidiCoralError
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // API Key Input Field (Save / Update API Key)
            OutlinedTextField(
                value = apiKeyInput,
                onValueChange = { apiKeyInput = it },
                label = {
                    Text(if (hasStoredKey) "Update API Key" else "Masukkan API Key")
                },
                placeholder = {
                    Text(
                        when (config.providerType) {
                            ProviderType.OPENROUTER -> "sk-or-v1-..."
                            ProviderType.GEMINI -> "AIzaSy..."
                            ProviderType.CUSTOM_API -> "sk-..."
                        }
                    )
                },
                visualTransformation = PasswordVisualTransformation(),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("provider_api_key_input_$providerTag"),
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

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = {
                        onSaveConfig(baseUrlInput, authTypeInput, enabledInput, probeModelInput)
                        if (apiKeyInput.isNotBlank()) {
                            onSaveApiKey(apiKeyInput)
                            apiKeyInput = ""
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("provider_save_key_button_$providerTag"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CapkidiCyan,
                        contentColor = Color(0xFF04131D)
                    )
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Save,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (hasStoredKey) "Update Key & URL" else "Save API Key",
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                if (hasStoredKey) {
                    OutlinedButton(
                        onClick = onDeleteApiKey,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, CapkidiCoralError.copy(alpha = 0.6f)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = CapkidiCoralError
                        )
                    ) {
                        Text(
                            text = "Delete Key",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Optional Test Model ID field + TEST CONNECTION Button
            OutlinedTextField(
                value = probeModelInput,
                onValueChange = { probeModelInput = it },
                label = { Text("Model ID untuk Test Connection") },
                placeholder = {
                    Text(
                        when (config.providerType) {
                            ProviderType.OPENROUTER -> "Contoh: openai/gpt-4o-mini atau google/gemini-2.0-flash-001"
                            ProviderType.GEMINI -> "Contoh: gemini-2.0-flash"
                            ProviderType.CUSTOM_API -> "Contoh: gpt-4o-mini"
                        }
                    )
                },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("provider_test_model_input_$providerTag"),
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

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedButton(
                onClick = {
                    if (apiKeyInput.isNotBlank()) {
                        onSaveApiKey(apiKeyInput)
                        apiKeyInput = ""
                    }
                    onSaveConfig(baseUrlInput, authTypeInput, enabledInput, probeModelInput)
                    onTestConnection(baseUrlInput, authTypeInput, probeModelInput)
                },
                enabled = testFeedback?.isRunning != true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("provider_test_connection_button_$providerTag"),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, CapkidiCyan.copy(alpha = 0.7f)),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = CapkidiCyan
                )
            ) {
                if (testFeedback?.isRunning == true) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        color = CapkidiCyan,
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

            // Connection Test Feedback Result Box
            if (testFeedback != null && !testFeedback.isRunning) {
                Spacer(modifier = Modifier.height(10.dp))
                val isSuccess = testFeedback.success == true
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("provider_test_result_$providerTag"),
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
