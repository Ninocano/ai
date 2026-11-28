package com.example.feature.tools_test

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.orchestrator.MasterOrchestrator
import com.example.core.orchestrator.OrchestratorExecutionReport
import com.example.core.tools.CapkidiTool
import com.example.core.tools.SafeToolLogEntry
import com.example.core.tools.SafeToolLogger
import com.example.core.tools.ToolRegistry
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ToolsTestUiState(
    val naturalCommandInput: String = "Bangunin gua jam 6",
    val isExecuting: Boolean = false,
    val lastReport: OrchestratorExecutionReport? = null,
    val registeredTools: List<CapkidiTool> = emptyList(),
    // Editable arguments for individual tool test cards
    val alarmHour: String = "6",
    val alarmMinute: String = "0",
    val alarmLabel: String = "Alarm Capkidi",
    val timerDuration: String = "10",
    val timerUnit: String = "minutes",
    val openAppTarget: String = "Chrome",
    val reminderTitle: String = "Rapat Tim Capkidi",
    val reminderMinutes: String = "15",
    val safeToolLogs: List<SafeToolLogEntry> = emptyList()
)

class ToolsTestViewModel(
    private val masterOrchestrator: MasterOrchestrator,
    toolRegistry: ToolRegistry
) : ViewModel() {

    private val _localState = MutableStateFlow(
        ToolsTestUiState(registeredTools = toolRegistry.getAllTools())
    )

    val uiState: StateFlow<ToolsTestUiState> = combine(
        _localState,
        SafeToolLogger.recentLogs
    ) { local, logs ->
        local.copy(safeToolLogs = logs)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = _localState.value
    )

    fun updateNaturalCommand(input: String) {
        _localState.value = _localState.value.copy(naturalCommandInput = input)
    }

    fun updateAlarmArgs(hour: String, minute: String, label: String) {
        _localState.value = _localState.value.copy(
            alarmHour = hour,
            alarmMinute = minute,
            alarmLabel = label
        )
    }

    fun updateTimerArgs(duration: String, unit: String) {
        _localState.value = _localState.value.copy(
            timerDuration = duration,
            timerUnit = unit
        )
    }

    fun updateOpenAppTarget(target: String) {
        _localState.value = _localState.value.copy(openAppTarget = target)
    }

    fun updateReminderArgs(title: String, minutes: String) {
        _localState.value = _localState.value.copy(
            reminderTitle = title,
            reminderMinutes = minutes
        )
    }

    /**
     * Runs a natural language command through [MasterOrchestrator].
     */
    fun runNaturalCommand(commandOverride: String? = null) {
        val command = (commandOverride ?: _localState.value.naturalCommandInput).trim()
        if (commandOverride != null) {
            _localState.value = _localState.value.copy(naturalCommandInput = command)
        }
        viewModelScope.launch {
            _localState.value = _localState.value.copy(isExecuting = true)
            val report = masterOrchestrator.processUserInput(command)
            _localState.value = _localState.value.copy(
                isExecuting = false,
                lastReport = report
            )
        }
    }

    /**
     * Executes a specific tool from the TOOLS TEST list with its configured arguments.
     */
    fun testIndividualTool(toolName: String) {
        val current = _localState.value
        val args: Map<String, Any?> = when (toolName) {
            "CREATE_ALARM" -> mapOf(
                "hour" to (current.alarmHour.toIntOrNull() ?: 6),
                "minute" to (current.alarmMinute.toIntOrNull() ?: 0),
                "label" to current.alarmLabel.ifBlank { "Alarm Capkidi" }
            )
            "CREATE_TIMER" -> mapOf(
                "duration" to (current.timerDuration.toIntOrNull() ?: 10),
                "unit" to current.timerUnit.ifBlank { "minutes" },
                "label" to "Timer Capkidi"
            )
            "CREATE_REMINDER" -> mapOf(
                "title" to current.reminderTitle.ifBlank { "Pengingat Capkidi" },
                "minutesFromNow" to (current.reminderMinutes.toIntOrNull() ?: 15)
            )
            "OPEN_APP" -> mapOf(
                "appName" to current.openAppTarget.ifBlank { "Chrome" }
            )
            "WEB_SEARCH" -> mapOf("query" to "CAPKIDI Android Assistant")
            "GET_WEATHER" -> mapOf("location" to "Jakarta")
            "ANALYZE_IMAGE" -> mapOf("prompt" to "Jelaskan isi gambar ini")
            else -> emptyMap()
        }

        viewModelScope.launch {
            _localState.value = _localState.value.copy(isExecuting = true)
            val report = masterOrchestrator.executeToolDirectly(
                toolName = toolName,
                arguments = args
            )
            _localState.value = _localState.value.copy(
                isExecuting = false,
                lastReport = report
            )
        }
    }

    companion object {
        val FINAL_TEST_PRESETS: List<Pair<String, String>> = listOf(
            "TEST 1: Waktu" to "Jam berapa sekarang?",
            "TEST 2: Alarm" to "Bangunin gua jam 6",
            "TEST 3: Timer" to "Timer 10 menit",
            "TEST 4: Senter ON" to "Nyalakan senter",
            "TEST 5: Senter OFF" to "Matikan senter",
            "TEST 6: Pause Musik" to "Pause musik",
            "TEST 7: Buka Chrome" to "Buka Chrome"
        )
    }

    class Factory(
        private val masterOrchestrator: MasterOrchestrator,
        private val toolRegistry: ToolRegistry
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ToolsTestViewModel(masterOrchestrator, toolRegistry) as T
        }
    }
}
