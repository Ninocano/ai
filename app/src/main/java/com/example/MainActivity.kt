package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.remember
import com.example.core.di.CapkidiRuntimeGraph
import com.example.core.navigation.CapkidiNavHost
import com.example.domain.usecase.ObserveSettingsUseCase
import com.example.ui.theme.CapkidiTheme

class MainActivity : ComponentActivity() {

    private lateinit var runtimeGraph: CapkidiRuntimeGraph

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        runtimeGraph = CapkidiRuntimeGraph.getInstance(applicationContext)

        setContent {
            CapkidiTheme {
                val observeSettingsUseCase = remember {
                    ObserveSettingsUseCase(runtimeGraph.settingsRepository)
                }
                CapkidiNavHost(
                    settingsRepository = runtimeGraph.settingsRepository,
                    observeSettingsUseCase = observeSettingsUseCase,
                    secureSecretStore = runtimeGraph.secureSecretStore,
                    aiRepository = runtimeGraph.aiRepository,
                    toolRegistry = runtimeGraph.toolRegistry,
                    permissionManager = runtimeGraph.permissionManager,
                    masterOrchestrator = runtimeGraph.masterOrchestrator,
                    voiceController = runtimeGraph.voiceController,
                    notificationManager = runtimeGraph.notificationManager,
                    visionController = runtimeGraph.visionController,
                    memoryEngine = runtimeGraph.memoryEngine,
                    memorySearch = runtimeGraph.memorySearch,
                    connectivityChecker = runtimeGraph.connectivityChecker,
                    floatingAssistantController = runtimeGraph.floatingAssistantController
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (::runtimeGraph.isInitialized) {
            runtimeGraph.floatingAssistantController.syncWithSavedSettingsOnResume()
        }
    }

    override fun onDestroy() {
        if (::runtimeGraph.isInitialized) {
            runtimeGraph.visionController.clearTemporaryData()
            // Note: Do NOT cancel or destroy VoiceController / AudioPlayer here because
            // CapkidiFloatingService continues running above other apps when MainActivity is closed.
        }
        super.onDestroy()
    }
}
