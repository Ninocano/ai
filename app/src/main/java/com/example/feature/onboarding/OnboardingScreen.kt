package com.example.feature.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.ai.AICategory
import com.example.core.model.OrbState
import com.example.core.ui.CapkidiOrb
import com.example.ui.theme.CapkidiBackground
import com.example.ui.theme.CapkidiCyan
import com.example.ui.theme.CapkidiEmerald
import com.example.ui.theme.CapkidiIndigo
import com.example.ui.theme.CapkidiSurface
import com.example.ui.theme.CapkidiSurfaceBorder
import com.example.ui.theme.CapkidiSurfaceElevated
import com.example.ui.theme.CapkidiTextMuted
import com.example.ui.theme.CapkidiTextPrimary
import com.example.ui.theme.CapkidiTextSecondary

private data class OnboardingStepSpec(
    val stepNumber: Int,
    val title: String,
    val subtitle: String,
    val highlights: List<String>,
    val actionLabel: String? = null
)

private val ONBOARDING_STEPS = listOf(
    OnboardingStepSpec(
        stepNumber = 1,
        title = "1. Welcome to Capkidi",
        subtitle = "Personal AI Assistant & Floating Companion untuk Android dengan kontrol penuh dan privasi lokal.",
        highlights = listOf(
            "Interaksi multi-modal: Suara, Teks, Kamera Vision, dan Floating Orb.",
            "100% Tanpa VPS: Seluruh Memory dan enkripsi API Key tersimpan lokal di perangkat Anda.",
            "Anda dapat melewati (Skip) panduan ini kapan saja."
        )
    ),
    OnboardingStepSpec(
        stepNumber = 2,
        title = "2. What Capkidi Can Do",
        subtitle = "Master Orchestrator menghubungkan AI dengan aksi nyata di perangkat Android Anda.",
        highlights = listOf(
            "Android Tools: Pasang alarm, timer, buka aplikasi, senter, baterai, dan sistem.",
            "Notification & Media: Rangkum notifikasi penting (read-only) & kontrol musik aktif.",
            "Vision, Real-Time & Memory: Analisis kamera, berita/cuaca terkini, dan ingatan preferensi lokal."
        )
    ),
    OnboardingStepSpec(
        stepNumber = 3,
        title = "3. Configure AI Provider",
        subtitle = "Mendukung OpenRouter, Google Gemini, dan Custom OpenAI-Compatible API.",
        highlights = listOf(
            "OpenRouter menyediakan akses ke ratusan model (Claude, Gemini, GPT, DeepSeek, Perplexity).",
            "Semua koneksi wajib menggunakan HTTPS dengan timeout terproteksi."
        ),
        actionLabel = "Open Providers Configuration"
    ),
    OnboardingStepSpec(
        stepNumber = 4,
        title = "4. Add API Key Securely",
        subtitle = "API Key Anda dienkripsi menggunakan Android Keystore (AES-GCM 256-bit).",
        highlights = listOf(
            "Tidak ada hard-coded API key di source code atau APK.",
            "API Key di-mask di layar dan dapat dihapus kapan saja melalui Settings."
        ),
        actionLabel = "Add API Key in Providers"
    ),
    OnboardingStepSpec(
        stepNumber = 5,
        title = "5. Select Primary, Fallback & Backup Models",
        subtitle = "Setiap kategori tugas AI memiliki rantai failover otomatis (Primary → Fallback → Backup).",
        highlights = listOf(
            "10 Kategori: Text, Reasoning, Tool, Vision, Notification, Research, Summary, Memory, STT, TTS.",
            "Jika model Primary gagal atau rate-limit, Capkidi otomatis beralih ke Fallback/Backup."
        ),
        actionLabel = "Configure AI Models"
    ),
    OnboardingStepSpec(
        stepNumber = 6,
        title = "6. Configure Voice & Wake Word",
        subtitle = "Atur suara asisten, kecepatan bicara, dan wake word lokal \"Hey Cap\".",
        highlights = listOf(
            "Mendukung Android SpeechRecognizer & TextToSpeech bawaan serta Cloud STT/TTS.",
            "Wake word hanya berjalan saat diizinkan dan memiliki tombol kill-switch privasi."
        ),
        actionLabel = "Open Voice Settings"
    ),
    OnboardingStepSpec(
        stepNumber = 7,
        title = "7. Permission Setup",
        subtitle = "Capkidi menerapkan prinsip Least-Privilege: izin hanya diminta saat fitur digunakan.",
        highlights = listOf(
            "Microphone (Suara), Camera (Vision), Notification Access (Read-only), Overlay (Floating Orb).",
            "Anda dapat meninjau atau mencabut izin kapan saja di menu Settings."
        ),
        actionLabel = "Review Permissions in Settings"
    ),
    OnboardingStepSpec(
        stepNumber = 8,
        title = "8. Finish & Launch Capkidi",
        subtitle = "Capkidi siap menjadi asisten personal cerdas Anda.",
        highlights = listOf(
            "Ketuk Orb di layar utama untuk mulai berbicara atau ketik perintah langsung.",
            "Semua fitur Real-Time, Local Memory, Vision, Media, dan Tools telah aktif."
        )
    )
)

@Composable
fun OnboardingScreen(
    onFinishOnboarding: () -> Unit,
    onOpenProviders: () -> Unit = {},
    onOpenAIModels: (AICategory) -> Unit = {},
    onOpenSettings: () -> Unit = {}
) {
    BackHandler(onBack = onFinishOnboarding)

    var currentIndex by remember { mutableIntStateOf(0) }
    val currentStep = ONBOARDING_STEPS[currentIndex]

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = CapkidiBackground,
        contentWindowInsets = WindowInsets.safeDrawing
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 24.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top bar with step counter + Skip button
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "STEP ${currentStep.stepNumber} OF ${ONBOARDING_STEPS.size}",
                    style = MaterialTheme.typography.labelLarge,
                    color = CapkidiCyan,
                    fontWeight = FontWeight.Bold
                )
                TextButton(
                    onClick = onFinishOnboarding,
                    modifier = Modifier.testTag("onboarding_skip_button")
                ) {
                    Text(
                        text = "SKIP",
                        style = MaterialTheme.typography.labelLarge,
                        color = CapkidiTextSecondary,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            LinearProgressIndicator(
                progress = { (currentIndex + 1).toFloat() / ONBOARDING_STEPS.size.toFloat() },
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp)
                    .height(6.dp),
                color = CapkidiCyan,
                trackColor = CapkidiSurfaceBorder
            )

            // Center Orb & Step Content Card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                CapkidiOrb(
                    state = when (currentIndex % 4) {
                        0 -> OrbState.IDLE
                        1 -> OrbState.THINKING
                        2 -> OrbState.EXECUTING
                        else -> OrbState.SPEAKING
                    },
                    size = 136.dp
                )

                Spacer(modifier = Modifier.height(18.dp))

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    color = CapkidiSurfaceElevated,
                    border = BorderStroke(1.dp, CapkidiCyan.copy(alpha = 0.4f))
                ) {
                    Column(modifier = Modifier.padding(22.dp)) {
                        Text(
                            text = currentStep.title,
                            style = MaterialTheme.typography.headlineSmall,
                            color = CapkidiTextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = currentStep.subtitle,
                            style = MaterialTheme.typography.bodyLarge,
                            color = CapkidiTextSecondary
                        )
                        Spacer(modifier = Modifier.height(16.dp))

                        currentStep.highlights.forEach { bullet ->
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                shape = RoundedCornerShape(14.dp),
                                color = CapkidiSurface,
                                border = BorderStroke(1.dp, CapkidiSurfaceBorder)
                            ) {
                                Text(
                                    text = "• $bullet",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = CapkidiTextPrimary,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }

                        currentStep.actionLabel?.let { actionLabel ->
                            Spacer(modifier = Modifier.height(14.dp))
                            OutlinedButton(
                                onClick = {
                                    when (currentStep.stepNumber) {
                                        3, 4 -> onOpenProviders()
                                        5 -> onOpenAIModels(AICategory.TEXT)
                                        else -> onOpenSettings()
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("onboarding_step_action_button"),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, CapkidiCyan)
                            ) {
                                Text(
                                    text = actionLabel,
                                    color = CapkidiCyan,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            // Bottom Navigation Buttons (Previous / Next / Finish)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (currentIndex > 0) {
                    OutlinedButton(
                        onClick = { currentIndex-- },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("onboarding_prev_button"),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, CapkidiSurfaceBorder)
                    ) {
                        Text("PREVIOUS", color = CapkidiTextPrimary)
                    }
                }

                Button(
                    onClick = {
                        if (currentIndex < ONBOARDING_STEPS.lastIndex) {
                            currentIndex++
                        } else {
                            onFinishOnboarding()
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("onboarding_next_or_finish_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (currentIndex == ONBOARDING_STEPS.lastIndex) {
                            CapkidiEmerald
                        } else {
                            CapkidiCyan
                        },
                        contentColor = Color(0xFF04131D)
                    )
                ) {
                    Text(
                        text = if (currentIndex == ONBOARDING_STEPS.lastIndex) {
                            "FINISH & START CAPKIDI"
                        } else {
                            "NEXT STEP"
                        },
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
