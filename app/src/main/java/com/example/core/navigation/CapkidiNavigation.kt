package com.example.core.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.core.common.SecureSecretStore
import com.example.core.memory.MemoryEngine
import com.example.core.memory.MemorySearch
import com.example.core.notification.NotificationIntelligenceManager
import com.example.core.orchestrator.MasterOrchestrator
import com.example.core.realtime.AndroidNetworkConnectivityChecker
import com.example.core.tools.PermissionManager
import com.example.core.tools.ToolRegistry
import com.example.core.vision.VisionController
import com.example.core.voice.VoiceController
import com.example.data.repository.AIRepository
import com.example.domain.repository.SettingsRepository
import com.example.domain.usecase.ObserveSettingsUseCase
import com.example.feature.ai_test.AITestScreen
import com.example.feature.ai_test.AITestViewModel
import com.example.feature.home.HomeScreen
import com.example.feature.home.HomeViewModel
import com.example.feature.media_test.MediaTestScreen
import com.example.feature.memory.MemoryManagementScreen
import com.example.feature.onboarding.OnboardingScreen
import com.example.feature.realtime_test.RealTimeTestScreen
import com.example.feature.settings.DiagnosticsScreen
import com.example.feature.settings.ResetCapkidiScreen
import com.example.feature.settings.SettingsScreen
import com.example.feature.settings.SettingsViewModel
import com.example.feature.settings.ai.AIModelsSettingsScreen
import com.example.feature.settings.ai.AISettingsViewModel
import com.example.feature.settings.ai.ProvidersSettingsScreen
import com.example.feature.tools_test.ToolsTestScreen
import com.example.feature.tools_test.ToolsTestViewModel
import com.example.feature.vision_test.VisionTestScreen
import com.example.feature.voice_test.VoiceTestScreen
import com.example.feature.voice_test.VoiceTestViewModel
import com.example.service.floating.FloatingAssistantController
import kotlinx.coroutines.launch

object CapkidiRoutes {
    const val HOME = "home"
    const val SETTINGS = "settings"
    const val SETTINGS_AI_MODELS = "settings_ai_models"
    const val SETTINGS_PROVIDERS = "settings_providers"
    const val DIAGNOSTICS = "diagnostics"
    const val AI_TEST = "ai_test"
    const val TOOLS_TEST = "tools_test"
    const val VOICE_TEST = "voice_test"
    const val MEDIA_TEST = "media_test"
    const val VISION_TEST = "vision_test"
    const val REALTIME_TEST = "realtime_test"
    const val MEMORY_MANAGEMENT = "memory_management"
    const val ONBOARDING = "onboarding"
    const val RESET_CAPKIDI = "reset_capkidi"
}

@Composable
fun CapkidiNavHost(
    settingsRepository: SettingsRepository,
    observeSettingsUseCase: ObserveSettingsUseCase,
    secureSecretStore: SecureSecretStore,
    aiRepository: AIRepository,
    toolRegistry: ToolRegistry,
    permissionManager: PermissionManager,
    masterOrchestrator: MasterOrchestrator,
    voiceController: VoiceController,
    notificationManager: NotificationIntelligenceManager,
    visionController: VisionController,
    memoryEngine: MemoryEngine,
    memorySearch: MemorySearch,
    connectivityChecker: AndroidNetworkConnectivityChecker,
    floatingAssistantController: FloatingAssistantController? = null,
    navController: NavHostController = rememberNavController()
) {
    val aiSettingsViewModel: AISettingsViewModel = viewModel(
        factory = AISettingsViewModel.Factory(aiRepository = aiRepository)
    )

    val settingsViewModel: SettingsViewModel = viewModel(
        factory = SettingsViewModel.Factory(
            repository = settingsRepository,
            secureSecretStore = secureSecretStore,
            notificationManager = notificationManager,
            visionController = visionController,
            memoryEngine = memoryEngine,
            masterOrchestrator = masterOrchestrator
        )
    )

    val scope = rememberCoroutineScope()

    NavHost(
        navController = navController,
        startDestination = CapkidiRoutes.HOME
    ) {
        composable(route = CapkidiRoutes.HOME) {
            val homeViewModel: HomeViewModel = viewModel(
                factory = HomeViewModel.Factory(
                    observeSettingsUseCase = observeSettingsUseCase,
                    settingsRepository = settingsRepository,
                    masterOrchestrator = masterOrchestrator,
                    voiceController = voiceController
                )
            )
            HomeScreen(
                viewModel = homeViewModel,
                onNavigateToSettings = {
                    navController.navigate(CapkidiRoutes.SETTINGS) {
                        launchSingleTop = true
                    }
                },
                onNavigateToToolsTest = {
                    navController.navigate(CapkidiRoutes.TOOLS_TEST) {
                        launchSingleTop = true
                    }
                },
                onNavigateToVoiceTest = {
                    navController.navigate(CapkidiRoutes.VOICE_TEST) {
                        launchSingleTop = true
                    }
                }
            )
        }

        composable(route = CapkidiRoutes.SETTINGS) {
            SettingsScreen(
                viewModel = settingsViewModel,
                permissionManager = permissionManager,
                floatingAssistantController = floatingAssistantController,
                onNavigateBack = {
                    navController.popBackStack()
                },
                onNavigateToAIModels = { category ->
                    aiSettingsViewModel.selectCategory(category)
                    navController.navigate(CapkidiRoutes.SETTINGS_AI_MODELS) {
                        launchSingleTop = true
                    }
                },
                onNavigateToProviders = {
                    navController.navigate(CapkidiRoutes.SETTINGS_PROVIDERS) {
                        launchSingleTop = true
                    }
                },
                onNavigateToDiagnostics = {
                    navController.navigate(CapkidiRoutes.DIAGNOSTICS) {
                        launchSingleTop = true
                    }
                },
                onNavigateToAITest = {
                    navController.navigate(CapkidiRoutes.AI_TEST) {
                        launchSingleTop = true
                    }
                },
                onNavigateToToolsTest = {
                    navController.navigate(CapkidiRoutes.TOOLS_TEST) {
                        launchSingleTop = true
                    }
                },
                onNavigateToVoiceTest = {
                    navController.navigate(CapkidiRoutes.VOICE_TEST) {
                        launchSingleTop = true
                    }
                },
                onNavigateToMediaTest = {
                    navController.navigate(CapkidiRoutes.MEDIA_TEST) {
                        launchSingleTop = true
                    }
                },
                onNavigateToVisionTest = {
                    navController.navigate(CapkidiRoutes.VISION_TEST) {
                        launchSingleTop = true
                    }
                },
                onNavigateToRealTimeTest = {
                    navController.navigate(CapkidiRoutes.REALTIME_TEST) {
                        launchSingleTop = true
                    }
                },
                onNavigateToMemoryManagement = {
                    navController.navigate(CapkidiRoutes.MEMORY_MANAGEMENT) {
                        launchSingleTop = true
                    }
                },
                onNavigateToOnboarding = {
                    navController.navigate(CapkidiRoutes.ONBOARDING) {
                        launchSingleTop = true
                    }
                },
                onNavigateToResetCapkidi = {
                    navController.navigate(CapkidiRoutes.RESET_CAPKIDI) {
                        launchSingleTop = true
                    }
                }
            )
        }

        composable(route = CapkidiRoutes.DIAGNOSTICS) {
            DiagnosticsScreen(
                onNavigateBack = {
                    navController.popBackStack()
                },
                onNavigateToAITest = {
                    navController.navigate(CapkidiRoutes.AI_TEST) {
                        launchSingleTop = true
                    }
                },
                onNavigateToToolsTest = {
                    navController.navigate(CapkidiRoutes.TOOLS_TEST) {
                        launchSingleTop = true
                    }
                },
                onNavigateToVoiceTest = {
                    navController.navigate(CapkidiRoutes.VOICE_TEST) {
                        launchSingleTop = true
                    }
                },
                onNavigateToMediaTest = {
                    navController.navigate(CapkidiRoutes.MEDIA_TEST) {
                        launchSingleTop = true
                    }
                },
                onNavigateToVisionTest = {
                    navController.navigate(CapkidiRoutes.VISION_TEST) {
                        launchSingleTop = true
                    }
                },
                onNavigateToRealTimeTest = {
                    navController.navigate(CapkidiRoutes.REALTIME_TEST) {
                        launchSingleTop = true
                    }
                },
                onNavigateToMemoryTest = {
                    navController.navigate(CapkidiRoutes.MEMORY_MANAGEMENT) {
                        launchSingleTop = true
                    }
                }
            )
        }

        composable(route = CapkidiRoutes.SETTINGS_AI_MODELS) {
            AIModelsSettingsScreen(
                viewModel = aiSettingsViewModel,
                onNavigateBack = {
                    navController.popBackStack()
                }
            )
        }

        composable(route = CapkidiRoutes.SETTINGS_PROVIDERS) {
            ProvidersSettingsScreen(
                viewModel = aiSettingsViewModel,
                onNavigateBack = {
                    navController.popBackStack()
                }
            )
        }

        composable(route = CapkidiRoutes.AI_TEST) {
            val aiTestViewModel: AITestViewModel = viewModel(
                factory = AITestViewModel.Factory(aiRepository = aiRepository)
            )
            AITestScreen(
                viewModel = aiTestViewModel,
                onNavigateBack = {
                    navController.popBackStack()
                }
            )
        }

        composable(route = CapkidiRoutes.TOOLS_TEST) {
            val toolsTestViewModel: ToolsTestViewModel = viewModel(
                factory = ToolsTestViewModel.Factory(
                    masterOrchestrator = masterOrchestrator,
                    toolRegistry = toolRegistry
                )
            )
            ToolsTestScreen(
                viewModel = toolsTestViewModel,
                permissionManager = permissionManager,
                onNavigateBack = {
                    navController.popBackStack()
                }
            )
        }

        composable(route = CapkidiRoutes.VOICE_TEST) {
            val voiceTestViewModel: VoiceTestViewModel = viewModel(
                factory = VoiceTestViewModel.Factory(
                    voiceController = voiceController,
                    aiRepository = aiRepository,
                    settingsRepository = settingsRepository,
                    permissionManager = permissionManager
                )
            )
            VoiceTestScreen(
                viewModel = voiceTestViewModel,
                onNavigateBack = {
                    navController.popBackStack()
                },
                onNavigateToVoiceModels = { category ->
                    aiSettingsViewModel.selectCategory(category)
                    navController.navigate(CapkidiRoutes.SETTINGS_AI_MODELS) {
                        launchSingleTop = true
                    }
                }
            )
        }

        composable(route = CapkidiRoutes.MEDIA_TEST) {
            MediaTestScreen(
                masterOrchestrator = masterOrchestrator,
                notificationManager = notificationManager,
                settingsRepository = settingsRepository,
                permissionManager = permissionManager,
                onNavigateBack = {
                    navController.popBackStack()
                }
            )
        }

        composable(route = CapkidiRoutes.VISION_TEST) {
            VisionTestScreen(
                visionController = visionController,
                onNavigateBack = {
                    navController.popBackStack()
                },
                onNavigateToVisionModels = { category ->
                    aiSettingsViewModel.selectCategory(category)
                    navController.navigate(CapkidiRoutes.SETTINGS_AI_MODELS) {
                        launchSingleTop = true
                    }
                }
            )
        }

        composable(route = CapkidiRoutes.REALTIME_TEST) {
            RealTimeTestScreen(
                orchestrator = masterOrchestrator,
                connectivityChecker = connectivityChecker,
                onNavigateBack = {
                    navController.popBackStack()
                }
            )
        }

        composable(route = CapkidiRoutes.MEMORY_MANAGEMENT) {
            MemoryManagementScreen(
                memoryEngine = memoryEngine,
                memorySearch = memorySearch,
                onNavigateBack = {
                    navController.popBackStack()
                }
            )
        }

        composable(route = CapkidiRoutes.ONBOARDING) {
            OnboardingScreen(
                onFinishOnboarding = {
                    scope.launch {
                        settingsRepository.setOnboardingCompleted(true)
                    }
                    navController.popBackStack()
                },
                onOpenProviders = {
                    navController.navigate(CapkidiRoutes.SETTINGS_PROVIDERS) {
                        launchSingleTop = true
                    }
                },
                onOpenAIModels = { category ->
                    aiSettingsViewModel.selectCategory(category)
                    navController.navigate(CapkidiRoutes.SETTINGS_AI_MODELS) {
                        launchSingleTop = true
                    }
                },
                onOpenSettings = {
                    navController.navigate(CapkidiRoutes.SETTINGS) {
                        launchSingleTop = true
                    }
                }
            )
        }

        composable(route = CapkidiRoutes.RESET_CAPKIDI) {
            ResetCapkidiScreen(
                settingsViewModel = settingsViewModel,
                onNavigateBack = {
                    navController.popBackStack()
                }
            )
        }
    }
}
