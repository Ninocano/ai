package com.example.feature.ai_test

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.ai.AICategory
import com.example.core.ai.AIMessage
import com.example.core.ai.AIRequest
import com.example.core.ai.AIResult
import com.example.core.ai.AIStreamChunk
import com.example.core.ai.SafeAILogEntry
import com.example.core.ai.SafeAILogger
import com.example.core.ai.SlotAttemptRecord
import com.example.data.repository.AIRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class AITestStatus(val label: String) {
    IDLE("IDLE"),
    THINKING("Thinking..."),
    STREAMING("STREAMING"),
    SUCCESS("SUCCESS"),
    FAILED("ERROR"),
    CANCELLED("CANCELLED")
}

data class AITestUiState(
    val promptInput: String = "Hello Capkidi",
    val selectedCategory: AICategory = AICategory.TEXT,
    val temperature: Double = 0.7,
    val maxTokens: Int = 512,
    val useStreaming: Boolean = false,
    val status: AITestStatus = AITestStatus.IDLE,
    val providerDisplay: String = "-",
    val usedSlotDisplay: String = "-",
    val modelDisplay: String = "-",
    val responseText: String = "",
    val latencyMs: Long = 0L,
    val errorText: String? = null,
    val attempts: List<SlotAttemptRecord> = emptyList(),
    val safeLogs: List<SafeAILogEntry> = emptyList()
)

class AITestViewModel(
    private val aiRepository: AIRepository
) : ViewModel() {

    private val _localState = MutableStateFlow(AITestUiState())
    private var activeJob: Job? = null

    val uiState: StateFlow<AITestUiState> = combine(
        _localState,
        SafeAILogger.recentLogs
    ) { local, logs ->
        local.copy(safeLogs = logs)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AITestUiState()
    )

    fun updatePrompt(newPrompt: String) {
        _localState.value = _localState.value.copy(promptInput = newPrompt)
    }

    fun selectCategory(category: AICategory) {
        _localState.value = _localState.value.copy(selectedCategory = category)
    }

    fun updateTemperature(temp: Double) {
        _localState.value = _localState.value.copy(temperature = temp)
    }

    fun updateMaxTokens(tokens: Int) {
        _localState.value = _localState.value.copy(maxTokens = tokens.coerceIn(16, 4096))
    }

    fun toggleStreaming(enabled: Boolean) {
        _localState.value = _localState.value.copy(useStreaming = enabled)
    }

    fun cancelRunningRequest() {
        activeJob?.cancel()
        activeJob = null
        _localState.value = _localState.value.copy(
            status = AITestStatus.CANCELLED,
            errorText = "Permintaan AI dibatalkan oleh pengguna."
        )
    }

    fun runTest() {
        val current = _localState.value
        val prompt = current.promptInput.trim()
        if (prompt.isEmpty()) {
            _localState.value = current.copy(
                status = AITestStatus.FAILED,
                errorText = "Masukkan pesan input terlebih dahulu."
            )
            return
        }

        activeJob?.cancel()
        val request = AIRequest(
            category = current.selectedCategory,
            messages = listOf(AIMessage(role = "user", content = prompt)),
            systemPrompt = "You are CAPKIDI, a helpful and concise personal AI assistant on Android.",
            temperature = current.temperature,
            maxTokens = current.maxTokens,
            stream = current.useStreaming
        )

        activeJob = viewModelScope.launch {
            _localState.value = _localState.value.copy(
                status = AITestStatus.THINKING,
                providerDisplay = "-",
                usedSlotDisplay = "-",
                modelDisplay = "-",
                responseText = "",
                latencyMs = 0L,
                errorText = null,
                attempts = emptyList()
            )

            try {
                if (current.useStreaming) {
                    aiRepository.streamRequest(request).collect { chunk ->
                        when (chunk) {
                            is AIStreamChunk.Thinking -> {
                                _localState.value = _localState.value.copy(
                                    status = AITestStatus.THINKING,
                                    providerDisplay = chunk.provider.displayName,
                                    usedSlotDisplay = chunk.slotPriority.displayName,
                                    modelDisplay = chunk.modelId.ifBlank { "-" }
                                )
                            }
                            is AIStreamChunk.Delta -> {
                                _localState.value = _localState.value.copy(
                                    status = AITestStatus.STREAMING,
                                    providerDisplay = chunk.provider.displayName,
                                    modelDisplay = chunk.modelId,
                                    responseText = chunk.accumulatedText
                                )
                            }
                            is AIStreamChunk.Completed -> {
                                val resp = chunk.response
                                _localState.value = _localState.value.copy(
                                    status = AITestStatus.SUCCESS,
                                    providerDisplay = resp.provider?.displayName ?: "-",
                                    usedSlotDisplay = resp.usedSlot?.displayName ?: "Primary",
                                    modelDisplay = resp.model.ifBlank { "-" },
                                    responseText = resp.text,
                                    latencyMs = resp.latencyMs,
                                    errorText = null,
                                    attempts = resp.attempts
                                )
                            }
                            is AIStreamChunk.Failed -> {
                                val resp = chunk.response
                                _localState.value = _localState.value.copy(
                                    status = AITestStatus.FAILED,
                                    providerDisplay = resp.provider?.displayName ?: "-",
                                    usedSlotDisplay = resp.usedSlot?.displayName ?: "-",
                                    modelDisplay = resp.model.ifBlank { "-" },
                                    responseText = "",
                                    latencyMs = resp.latencyMs,
                                    errorText = chunk.error.userMessage,
                                    attempts = resp.attempts
                                )
                            }
                        }
                    }
                } else {
                    when (val result = aiRepository.executeRequest(request)) {
                        is AIResult.Success -> {
                            val resp = result.response
                            _localState.value = _localState.value.copy(
                                status = AITestStatus.SUCCESS,
                                providerDisplay = resp.provider?.displayName ?: "-",
                                usedSlotDisplay = resp.usedSlot?.displayName ?: "Primary",
                                modelDisplay = resp.model.ifBlank { "-" },
                                responseText = resp.text,
                                latencyMs = resp.latencyMs,
                                errorText = null,
                                attempts = resp.attempts
                            )
                        }
                        is AIResult.Failure -> {
                            val resp = result.response
                            _localState.value = _localState.value.copy(
                                status = AITestStatus.FAILED,
                                providerDisplay = resp.provider?.displayName ?: "-",
                                usedSlotDisplay = resp.usedSlot?.displayName ?: "-",
                                modelDisplay = resp.model.ifBlank { "-" },
                                responseText = "",
                                latencyMs = resp.latencyMs,
                                errorText = result.error.userMessage,
                                attempts = resp.attempts
                            )
                        }
                    }
                }
            } catch (_: CancellationException) {
                _localState.value = _localState.value.copy(
                    status = AITestStatus.CANCELLED,
                    errorText = "Permintaan AI dibatalkan."
                )
            }
        }
    }

    class Factory(
        private val aiRepository: AIRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return AITestViewModel(aiRepository) as T
        }
    }
}
