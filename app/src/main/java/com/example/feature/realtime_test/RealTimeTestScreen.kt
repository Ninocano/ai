package com.example.feature.realtime_test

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
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.Newspaper
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.Search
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
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.orchestrator.MasterOrchestrator
import com.example.core.realtime.AndroidNetworkConnectivityChecker
import com.example.core.realtime.RealTimeDetector
import com.example.core.realtime.WebSourceCitation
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
fun RealTimeTestScreen(
    orchestrator: MasterOrchestrator,
    connectivityChecker: AndroidNetworkConnectivityChecker,
    onNavigateBack: () -> Unit
) {
    BackHandler(onBack = onNavigateBack)

    val scope = rememberCoroutineScope()
    val detector = remember { RealTimeDetector() }

    var queryInput by remember { mutableStateOf("Berita AI terbaru") }
    var isSimulatedOffline by remember {
        mutableStateOf(connectivityChecker.simulatedOnlineOverride == false)
    }
    var isRunning by remember { mutableStateOf(false) }

    var activeQuery by remember { mutableStateOf("-") }
    var activeProvider by remember { mutableStateOf("-") }
    var activeStatus by remember { mutableStateOf("IDLE • Ready for Real-Time Test") }
    var activeResultsText by remember { mutableStateOf("Pilih tombol WEB SEARCH, NEWS SEARCH, WEATHER, atau RESEARCH untuk menguji Real-Time Intelligence.") }
    var activeSources by remember { mutableStateOf<List<WebSourceCitation>>(emptyList()) }
    var activeLatencyMs by remember { mutableLongStateOf(0L) }
    var classificationBadge by remember { mutableStateOf("REAL_TIME_INFORMATION") }

    fun runRealTimeCommand(commandPrompt: String, label: String) {
        scope.launch {
            isRunning = true
            activeQuery = commandPrompt
            classificationBadge = detector.analyze(commandPrompt).needType.name
            activeStatus = "EXECUTING $label..."
            val start = System.currentTimeMillis()
            val report = orchestrator.processUserInput(commandPrompt)
            val elapsed = (System.currentTimeMillis() - start).coerceAtLeast(1L)

            activeLatencyMs = if (report.totalLatencyMs > 0L) report.totalLatencyMs else elapsed
            activeProvider = report.aiProviderUsed ?: report.toolResult?.data?.get("provider")?.toString() ?: "Real-Time Engine"
            activeResultsText = report.finalResponse
            activeSources = report.sources
            activeStatus = if (report.toolResult?.success == false) {
                "FAILED • ${report.toolResult.error?.name ?: "ERROR"}"
            } else {
                "SUCCESS • ${report.intentCategory.name}"
            }
            isRunning = false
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
                            text = "Real-Time Intelligence Test",
                            style = MaterialTheme.typography.headlineMedium,
                            color = CapkidiTextPrimary
                        )
                        Text(
                            text = "STEP 6 Web Search, News, Weather & Research Console",
                            style = MaterialTheme.typography.bodyMedium,
                            color = CapkidiTextMuted
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("realtime_test_back_button")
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
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // NETWORK CONNECTIVITY & OFFLINE SIMULATION TOGGLE
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = CapkidiSurfaceElevated,
                    border = BorderStroke(
                        1.dp,
                        if (isSimulatedOffline) CapkidiCoralError else CapkidiCyan.copy(alpha = 0.5f)
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isSimulatedOffline) {
                                    "INTERNET STATUS: OFFLINE (Simulated)"
                                } else {
                                    "INTERNET STATUS: ONLINE"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                color = if (isSimulatedOffline) CapkidiCoralError else CapkidiEmerald,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Toggle Offline mode to verify Step 6 TEST 7 (No fabricated data when offline)",
                                style = MaterialTheme.typography.bodyMedium,
                                color = CapkidiTextSecondary
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Switch(
                            checked = isSimulatedOffline,
                            onCheckedChange = { offline ->
                                isSimulatedOffline = offline
                                connectivityChecker.simulatedOnlineOverride = if (offline) false else null
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = CapkidiCoralError,
                                uncheckedThumbColor = Color(0xFF04131D),
                                uncheckedTrackColor = CapkidiEmerald
                            ),
                            modifier = Modifier.testTag("realtime_toggle_simulate_offline")
                        )
                    }
                }
            }

            // QUERY & ACTION BUTTONS CARD
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = CapkidiSurface,
                    border = BorderStroke(1.dp, CapkidiSurfaceBorder)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "REAL-TIME QUERY & ACTIONS",
                            style = MaterialTheme.typography.labelLarge,
                            color = CapkidiCyan
                        )
                        Spacer(modifier = Modifier.height(8.dp))

                        OutlinedTextField(
                            value = queryInput,
                            onValueChange = {
                                queryInput = it
                                classificationBadge = detector.analyze(it).needType.name
                            },
                            label = { Text("Query / Location / Research Topic") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("realtime_query_input"),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = CapkidiCyan,
                                unfocusedBorderColor = CapkidiSurfaceBorder,
                                focusedTextColor = CapkidiTextPrimary,
                                unfocusedTextColor = CapkidiTextPrimary
                            )
                        )

                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Detector Classification: $classificationBadge",
                            style = MaterialTheme.typography.labelMedium,
                            color = CapkidiCyan
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = {
                                    val q = queryInput.ifBlank { "Teknologi AI terbaru" }
                                    runRealTimeCommand("Cari di internet $q", "WEB SEARCH")
                                },
                                enabled = !isRunning,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("realtime_btn_web_search"),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = CapkidiCyan,
                                    contentColor = Color(0xFF04131D)
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Search,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("WEB SEARCH", fontWeight = FontWeight.Bold)
                            }

                            Button(
                                onClick = {
                                    val q = queryInput.ifBlank { "Berita AI terbaru" }
                                    val prompt = if (q.lowercase().contains("berita")) q else "Berita $q terbaru"
                                    runRealTimeCommand(prompt, "NEWS SEARCH")
                                },
                                enabled = !isRunning,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("realtime_btn_news_search"),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = CapkidiIndigo,
                                    contentColor = Color.White
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Newspaper,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("NEWS SEARCH", fontWeight = FontWeight.Bold)
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = {
                                    val loc = queryInput.ifBlank { "Jakarta" }
                                    val prompt = if (loc.lowercase().contains("cuaca")) loc else "Cuaca $loc sekarang?"
                                    runRealTimeCommand(prompt, "WEATHER")
                                },
                                enabled = !isRunning,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("realtime_btn_weather"),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = CapkidiEmerald,
                                    contentColor = Color(0xFF04131D)
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Cloud,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("WEATHER", fontWeight = FontWeight.Bold)
                            }

                            Button(
                                onClick = {
                                    val topic = queryInput.ifBlank { "teknologi AI terbaru" }
                                    val prompt = if (topic.lowercase().contains("cari informasi") || topic.lowercase().contains("riset")) {
                                        topic
                                    } else {
                                        "Cari informasi tentang $topic"
                                    }
                                    runRealTimeCommand(prompt, "RESEARCH")
                                },
                                enabled = !isRunning,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("realtime_btn_research"),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = CapkidiCyan,
                                    contentColor = Color(0xFF04131D)
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Science,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("RESEARCH", fontWeight = FontWeight.Bold)
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // Quick presets row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    queryInput = "Berita AI terbaru."
                                    runRealTimeCommand("Berita AI terbaru.", "NEWS SEARCH")
                                },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("Berita AI", style = MaterialTheme.typography.labelSmall, color = CapkidiCyan)
                            }
                            OutlinedButton(
                                onClick = {
                                    queryInput = "Cuaca Jakarta sekarang?"
                                    runRealTimeCommand("Cuaca Jakarta sekarang?", "WEATHER")
                                },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("Cuaca Jakarta", style = MaterialTheme.typography.labelSmall, color = CapkidiCyan)
                            }
                            OutlinedButton(
                                onClick = {
                                    queryInput = "Cari informasi tentang teknologi AI terbaru."
                                    runRealTimeCommand("Cari informasi tentang teknologi AI terbaru.", "RESEARCH")
                                },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("Riset AI", style = MaterialTheme.typography.labelSmall, color = CapkidiCyan)
                            }
                        }
                    }
                }
            }

            // TELEMETRY & RESULTS CARD
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = CapkidiSurfaceElevated,
                    border = BorderStroke(1.dp, CapkidiCyan.copy(alpha = 0.4f))
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Outlined.Public,
                                contentDescription = null,
                                tint = CapkidiCyan,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "REAL-TIME TELEMETRY & VERIFIED SOURCES",
                                style = MaterialTheme.typography.labelLarge,
                                color = CapkidiCyan
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        TelemetryRow(label = "Query", value = activeQuery)
                        TelemetryRow(label = "Provider", value = activeProvider)
                        TelemetryRow(label = "Latency", value = "${activeLatencyMs} ms")
                        TelemetryRow(
                            label = "Status",
                            value = activeStatus,
                            valueColor = if (activeStatus.startsWith("FAILED")) CapkidiCoralError else CapkidiEmerald
                        )

                        Spacer(modifier = Modifier.height(12.dp))
                        HorizontalDivider(color = CapkidiSurfaceBorder)
                        Spacer(modifier = Modifier.height(12.dp))

                        Text(
                            text = "Results / Summary:",
                            style = MaterialTheme.typography.labelLarge,
                            color = CapkidiCyan
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = activeResultsText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = CapkidiTextPrimary,
                            modifier = Modifier.testTag("realtime_results_text")
                        )

                        if (activeSources.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(14.dp))
                            HorizontalDivider(color = CapkidiSurfaceBorder)
                            Spacer(modifier = Modifier.height(12.dp))

                            Text(
                                text = "Verified Sources (${activeSources.size}):",
                                style = MaterialTheme.typography.labelLarge,
                                color = CapkidiCyan
                            )
                            Spacer(modifier = Modifier.height(8.dp))

                            activeSources.forEachIndexed { index, citation ->
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    color = CapkidiSurface,
                                    border = BorderStroke(1.dp, CapkidiSurfaceBorder)
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Text(
                                            text = "${index + 1}. ${citation.title}",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = CapkidiTextPrimary,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = citation.url,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = CapkidiCyan
                                        )
                                        if (!citation.publishedAt.isNullOrBlank()) {
                                            Text(
                                                text = "Published: ${citation.publishedAt}",
                                                style = MaterialTheme.typography.labelSmall,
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

            item {
                Spacer(modifier = Modifier.height(24.dp))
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
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween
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
            fontWeight = FontWeight.SemiBold
        )
    }
}
