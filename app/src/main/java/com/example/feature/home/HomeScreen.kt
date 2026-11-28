package com.example.feature.home

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.model.OrbState
import com.example.core.ui.CapkidiOrb
import com.example.service.floating.FloatingOverlayPermissionHelper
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
import com.example.ui.theme.CapkidiViolet

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onNavigateToSettings: () -> Unit,
    onNavigateToToolsTest: () -> Unit = {},
    onNavigateToVoiceTest: () -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val listState = rememberLazyListState()

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        viewModel.startVoiceMode()
    }

    val startVoiceWithPermissionCheck = {
        val hasMicPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (hasMicPerm) {
            viewModel.startVoiceMode()
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshOverlayPermission(
                    FloatingOverlayPermissionHelper.canDrawOverlays(context)
                )
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    // Auto-scroll to bottom when a new message arrives or thinking state changes
    LaunchedEffect(uiState.messages.size, uiState.orbState) {
        if (uiState.messages.isNotEmpty()) {
            listState.animateScrollToItem(uiState.messages.lastIndex)
        }
    }

    val ambientGlowColor by animateColorAsState(
        targetValue = when (uiState.orbState) {
            OrbState.IDLE -> CapkidiCyan.copy(alpha = 0.12f)
            OrbState.LISTENING -> Color(0xFF00F5D4).copy(alpha = 0.22f)
            OrbState.PROCESSING_STT -> CapkidiCyan.copy(alpha = 0.22f)
            OrbState.THINKING -> CapkidiViolet.copy(alpha = 0.20f)
            OrbState.EXECUTING -> CapkidiAmber.copy(alpha = 0.20f)
            OrbState.SPEAKING -> CapkidiIndigo.copy(alpha = 0.22f)
            OrbState.ERROR -> CapkidiCoralError.copy(alpha = 0.16f)
        },
        animationSpec = tween(600),
        label = "home_ambient_glow"
    )

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = CapkidiBackground,
        contentWindowInsets = WindowInsets.safeDrawing
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(ambientGlowColor, Color.Transparent),
                            center = Offset(size.width / 2f, size.height * 0.42f),
                            radius = size.minDimension * 0.85f
                        ),
                        radius = size.minDimension * 0.85f,
                        center = Offset(size.width / 2f, size.height * 0.42f)
                    )
                }
                .padding(innerPadding)
                .imePadding()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 620.dp)
                    .align(Alignment.Center)
            ) {
                // 1. TOP BAR: Minimal CAPKIDI ● Online + Settings icon
                HomeTopBar(
                    isOnline = uiState.isOnline,
                    orbState = uiState.orbState,
                    onSettingsClick = onNavigateToSettings
                )

                // 2. MIDDLE AREA: Voice Mode OR Empty Greeting OR Active Conversation
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    AnimatedContent(
                        targetState = when {
                            uiState.isVoiceModeActive -> HomeDisplayMode.VOICE
                            uiState.messages.isEmpty() -> HomeDisplayMode.EMPTY
                            else -> HomeDisplayMode.CONVERSATION
                        },
                        transitionSpec = {
                            fadeIn(animationSpec = tween(250)) togetherWith
                                fadeOut(animationSpec = tween(200))
                        },
                        label = "home_middle_mode"
                    ) { mode ->
                        when (mode) {
                            HomeDisplayMode.VOICE -> {
                                VoiceInteractionSection(
                                    orbState = uiState.orbState,
                                    statusError = uiState.voiceStatusMessage,
                                    onOrbClick = { viewModel.onVoiceModeOrbTapped() },
                                    onCloseVoiceMode = { viewModel.cancelVoiceMode() }
                                )
                            }

                            HomeDisplayMode.EMPTY -> {
                                EmptyCompanionGreetingSection(
                                    orbState = uiState.orbState,
                                    onOrbClick = { startVoiceWithPermissionCheck() },
                                    onOrbLongPress = { startVoiceWithPermissionCheck() }
                                )
                            }

                            HomeDisplayMode.CONVERSATION -> {
                                Column(
                                    modifier = Modifier.fillMaxSize(),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    // Subtle floating companion orb presence above the chat stream
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 4.dp, bottom = 6.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        CapkidiOrb(
                                            state = uiState.orbState,
                                            size = 64.dp,
                                            onClick = { startVoiceWithPermissionCheck() },
                                            onLongPress = { startVoiceWithPermissionCheck() }
                                        )
                                    }

                                    LazyColumn(
                                        state = listState,
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxWidth()
                                            .testTag("home_conversation_list"),
                                        contentPadding = PaddingValues(
                                            horizontal = 20.dp,
                                            vertical = 12.dp
                                        ),
                                        verticalArrangement = Arrangement.spacedBy(14.dp)
                                    ) {
                                        items(
                                            items = uiState.messages,
                                            key = { it.id }
                                        ) { message ->
                                            ConversationBubbleItem(message = message)
                                        }

                                        if (uiState.orbState == OrbState.THINKING ||
                                            uiState.orbState == OrbState.EXECUTING
                                        ) {
                                            item(key = "thinking_indicator") {
                                                ThinkingBubbleIndicator(orbState = uiState.orbState)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 3. BOTTOM INPUT BAR: [ + ]   Tulis sesuatu...   [ 🎙 ] / [ ➤ ]
                AnimatedVisibility(
                    visible = !uiState.isVoiceModeActive,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    HomeBottomInputBar(
                        inputText = uiState.inputText,
                        onInputTextChanged = viewModel::onInputTextChanged,
                        onPlusClick = { viewModel.openQuickActionSheet() },
                        onMicClick = {
                            keyboardController?.hide()
                            startVoiceWithPermissionCheck()
                        },
                        onSendClick = {
                            keyboardController?.hide()
                            viewModel.sendMessage()
                        }
                    )
                }
            }
        }
    }

    if (uiState.isQuickActionSheetOpen) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { viewModel.dismissQuickActionSheet() },
            sheetState = sheetState,
            containerColor = CapkidiSurfaceElevated,
            scrimColor = Color.Black.copy(alpha = 0.65f)
        ) {
            CompanionQuickPromptSheet(
                hasMessages = uiState.messages.isNotEmpty(),
                onSelectPrompt = { prompt ->
                    viewModel.sendMessage(prompt)
                },
                onClearConversation = {
                    viewModel.clearConversation()
                }
            )
        }
    }
}

private enum class HomeDisplayMode {
    EMPTY,
    CONVERSATION,
    VOICE
}

@Composable
private fun HomeTopBar(
    isOnline: Boolean,
    orbState: OrbState,
    onSettingsClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 22.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = CapkidiTextPrimary,
                modifier = Modifier.testTag("home_title_capkidi")
            )
            Spacer(modifier = Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .background(
                            color = when {
                                orbState == OrbState.ERROR -> CapkidiCoralError
                                isOnline -> CapkidiEmerald
                                else -> CapkidiTextMuted
                            },
                            shape = CircleShape
                        )
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (isOnline) "Online" else "Offline",
                    style = MaterialTheme.typography.labelMedium,
                    color = CapkidiTextSecondary,
                    modifier = Modifier.testTag("home_online_status_text")
                )
            }
        }

        IconButton(
            onClick = onSettingsClick,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .clip(CircleShape)
                .background(CapkidiSurfaceElevated.copy(alpha = 0.75f))
                .testTag("top_settings_icon_button")
        ) {
            Icon(
                imageVector = Icons.Outlined.Settings,
                contentDescription = stringResource(R.string.btn_settings),
                tint = CapkidiTextPrimary,
                modifier = Modifier.size(21.dp)
            )
        }
    }
}

@Composable
private fun EmptyCompanionGreetingSection(
    orbState: OrbState,
    onOrbClick: () -> Unit,
    onOrbLongPress: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        CapkidiOrb(
            state = orbState,
            size = 216.dp,
            onClick = onOrbClick,
            onLongPress = onOrbLongPress
        )

        Spacer(modifier = Modifier.height(26.dp))

        Text(
            text = "CAPKIDI",
            style = MaterialTheme.typography.labelLarge,
            color = CapkidiCyan,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = "Hey, gue Capkidi.",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.SemiBold,
            color = CapkidiTextPrimary,
            textAlign = TextAlign.Center,
            modifier = Modifier.testTag("home_greeting_primary")
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = "Ada yang bisa gue bantu?",
            style = MaterialTheme.typography.bodyLarge,
            color = CapkidiTextSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.testTag("home_greeting_secondary")
        )
    }
}

@Composable
private fun VoiceInteractionSection(
    orbState: OrbState,
    statusError: String?,
    onOrbClick: () -> Unit,
    onCloseVoiceMode: () -> Unit
) {
    val primaryLabel = when (orbState) {
        OrbState.LISTENING -> "Dengerin..."
        OrbState.PROCESSING_STT,
        OrbState.THINKING,
        OrbState.EXECUTING -> "Thinking..."
        OrbState.SPEAKING -> "Speaking..."
        OrbState.ERROR -> "Tidak Terdengar"
        OrbState.IDLE -> "Dengerin..."
    }

    val secondaryLabel = when (orbState) {
        OrbState.LISTENING -> "Listening to you • Ketuk orb jika selesai bicara"
        OrbState.PROCESSING_STT -> "Memproses suara..."
        OrbState.THINKING -> "Merumuskan jawaban..."
        OrbState.EXECUTING -> "Menjalankan perintah..."
        OrbState.SPEAKING -> "Capkidi sedang berbicara"
        OrbState.ERROR -> statusError ?: "Ketuk orb untuk mencoba lagi"
        OrbState.IDLE -> "Listening to you"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Spacer(modifier = Modifier.height(12.dp))

        Column(
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            CapkidiOrb(
                state = if (orbState == OrbState.IDLE) OrbState.LISTENING else orbState,
                size = 230.dp,
                onClick = onOrbClick,
                onLongPress = onOrbClick
            )

            Spacer(modifier = Modifier.height(28.dp))

            Text(
                text = primaryLabel,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (orbState == OrbState.ERROR) CapkidiCoralError else CapkidiTextPrimary,
                textAlign = TextAlign.Center,
                modifier = Modifier.testTag("voice_mode_primary_status")
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = secondaryLabel,
                style = MaterialTheme.typography.bodyLarge,
                color = CapkidiTextSecondary,
                textAlign = TextAlign.Center,
                modifier = Modifier.testTag("voice_mode_secondary_status")
            )
        }

        IconButton(
            onClick = onCloseVoiceMode,
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(CapkidiSurfaceElevated)
                .testTag("voice_mode_close_button")
        ) {
            Icon(
                imageVector = Icons.Outlined.Close,
                contentDescription = "Tutup Voice Mode",
                tint = CapkidiTextPrimary,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

@Composable
private fun ConversationBubbleItem(
    message: HomeChatMessage
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (message.isUser) Arrangement.End else Arrangement.Start
    ) {
        if (message.isUser) {
            Surface(
                modifier = Modifier.widthIn(max = 320.dp),
                shape = RoundedCornerShape(
                    topStart = 20.dp,
                    topEnd = 20.dp,
                    bottomStart = 20.dp,
                    bottomEnd = 6.dp
                ),
                color = CapkidiCyan.copy(alpha = 0.16f),
                border = BorderStroke(1.dp, CapkidiCyan.copy(alpha = 0.38f))
            ) {
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyLarge,
                    color = CapkidiTextPrimary,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                )
            }
        } else {
            Surface(
                modifier = Modifier.widthIn(max = 340.dp),
                shape = RoundedCornerShape(
                    topStart = 20.dp,
                    topEnd = 20.dp,
                    bottomStart = 6.dp,
                    bottomEnd = 20.dp
                ),
                color = CapkidiSurfaceElevated.copy(alpha = 0.92f),
                border = BorderStroke(1.dp, CapkidiSurfaceBorder)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .background(CapkidiCyan, CircleShape)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "CAPKIDI",
                            style = MaterialTheme.typography.labelMedium,
                            color = CapkidiCyan,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = message.text,
                        style = MaterialTheme.typography.bodyLarge,
                        color = CapkidiTextPrimary
                    )

                    if (message.sources.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Sumber: " + message.sources.take(2).joinToString(" • ") {
                                it.sourceName.ifBlank { it.title }
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = CapkidiTextMuted
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ThinkingBubbleIndicator(
    orbState: OrbState
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Start
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = CapkidiSurface.copy(alpha = 0.85f),
            border = BorderStroke(1.dp, CapkidiCyan.copy(alpha = 0.28f))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .background(CapkidiCyan, CircleShape)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (orbState == OrbState.EXECUTING) "Menjalankan perintah..." else "Thinking...",
                    style = MaterialTheme.typography.bodyMedium,
                    color = CapkidiTextSecondary
                )
            }
        }
    }
}

@Composable
private fun HomeBottomInputBar(
    inputText: String,
    onInputTextChanged: (String) -> Unit,
    onPlusClick: () -> Unit,
    onMicClick: () -> Unit,
    onSendClick: () -> Unit
) {
    val hasText = inputText.isNotBlank()

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        shape = RoundedCornerShape(28.dp),
        color = CapkidiSurfaceElevated.copy(alpha = 0.96f),
        border = BorderStroke(
            width = 1.dp,
            color = if (hasText) CapkidiCyan.copy(alpha = 0.45f) else CapkidiSurfaceBorder
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left: [ + ] Button
            IconButton(
                onClick = onPlusClick,
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(CapkidiSurface)
                    .testTag("home_plus_action_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Add,
                    contentDescription = "Menu Cepat",
                    tint = CapkidiTextSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            // Middle: "Tulis sesuatu..."
            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                if (inputText.isEmpty()) {
                    Text(
                        text = "Tulis sesuatu...",
                        style = MaterialTheme.typography.bodyLarge,
                        color = CapkidiTextMuted
                    )
                }
                BasicTextField(
                    value = inputText,
                    onValueChange = onInputTextChanged,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_chat_input"),
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        color = CapkidiTextPrimary
                    ),
                    cursorBrush = SolidColor(CapkidiCyan),
                    maxLines = 4,
                    keyboardOptions = KeyboardOptions(
                        imeAction = ImeAction.Send
                    ),
                    keyboardActions = KeyboardActions(
                        onSend = {
                            if (hasText) {
                                onSendClick()
                            }
                        }
                    )
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            // Right: [ 🎙 ] when empty, [ ➤ ] when typing
            if (hasText) {
                IconButton(
                    onClick = onSendClick,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(CapkidiCyan)
                        .testTag("home_send_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Kirim Pesan",
                        tint = Color(0xFF04131D),
                        modifier = Modifier.size(19.dp)
                    )
                }
            } else {
                IconButton(
                    onClick = onMicClick,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(CapkidiCyan.copy(alpha = 0.16f))
                        .testTag("home_mic_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Mic,
                        contentDescription = "Bicara dengan Capkidi",
                        tint = CapkidiCyan,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun CompanionQuickPromptSheet(
    hasMessages: Boolean,
    onSelectPrompt: (String) -> Unit,
    onClearConversation: () -> Unit
) {
    val suggestions = listOf(
        "Bangunin gua jam 6 pagi",
        "Cuaca Jakarta sekarang?",
        "Berita teknologi terbaru hari ini",
        "Rangkum notifikasi penting gue"
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 22.dp, vertical = 12.dp)
    ) {
        Text(
            text = "Saran Perintah Cepat",
            style = MaterialTheme.typography.titleMedium,
            color = CapkidiTextPrimary,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(modifier = Modifier.height(12.dp))

        suggestions.forEach { prompt ->
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 5.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { onSelectPrompt(prompt) },
                shape = RoundedCornerShape(16.dp),
                color = CapkidiSurface,
                border = BorderStroke(1.dp, CapkidiSurfaceBorder)
            ) {
                Text(
                    text = prompt,
                    style = MaterialTheme.typography.bodyLarge,
                    color = CapkidiTextPrimary,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
                )
            }
        }

        if (hasMessages) {
            Spacer(modifier = Modifier.height(10.dp))
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { onClearConversation() }
                    .testTag("clear_conversation_button"),
                shape = RoundedCornerShape(16.dp),
                color = CapkidiCoralError.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, CapkidiCoralError.copy(alpha = 0.35f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = null,
                        tint = CapkidiCoralError,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Bersihkan Percakapan",
                        style = MaterialTheme.typography.bodyLarge,
                        color = CapkidiCoralError,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))
    }
}
