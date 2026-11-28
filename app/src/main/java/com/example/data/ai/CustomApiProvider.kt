package com.example.data.ai

import com.example.core.ai.AICategory
import com.example.core.ai.AIMessage
import com.example.core.ai.AIProvider
import com.example.core.ai.AIRequest
import com.example.core.ai.AIResult
import com.example.core.ai.AIStreamChunk
import com.example.core.ai.AuthType
import com.example.core.ai.ModelSlotConfig
import com.example.core.ai.ProviderType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/**
 * Custom OpenAI-compatible AI Provider implementation.
 * Supports arbitrary Base URLs, user-defined Model IDs, and configurable [AuthType]
 * (e.g. `Bearer Token` or `X-API-Key Header`).
 */
class CustomApiProvider(
    private val transport: OpenAiCompatibleTransport = OpenAiCompatibleTransport()
) : AIProvider {

    override val providerType: ProviderType = ProviderType.CUSTOM_API

    override suspend fun execute(
        request: AIRequest,
        slotConfig: ModelSlotConfig,
        apiKey: String,
        authType: AuthType,
        timeoutMs: Long
    ): AIResult {
        val targetBaseUrl = slotConfig.baseUrl.ifBlank { ProviderType.CUSTOM_API.defaultBaseUrl }
        return transport.postChatCompletion(
            providerType = ProviderType.CUSTOM_API,
            baseUrl = targetBaseUrl,
            apiKey = apiKey,
            modelId = slotConfig.modelId,
            request = request,
            authType = authType,
            timeoutMs = timeoutMs
        )
    }

    override fun stream(
        request: AIRequest,
        slotConfig: ModelSlotConfig,
        apiKey: String,
        authType: AuthType,
        timeoutMs: Long
    ): Flow<AIStreamChunk> = flow {
        emit(
            AIStreamChunk.Thinking(
                slotPriority = slotConfig.priority,
                provider = ProviderType.CUSTOM_API,
                modelId = slotConfig.modelId
            )
        )
        when (val result = execute(request, slotConfig, apiKey, authType, timeoutMs)) {
            is AIResult.Success -> {
                emit(
                    AIStreamChunk.Delta(
                        textChunk = result.response.text,
                        accumulatedText = result.response.text,
                        provider = ProviderType.CUSTOM_API,
                        modelId = result.response.model
                    )
                )
                emit(AIStreamChunk.Completed(result.response))
            }
            is AIResult.Failure -> {
                emit(AIStreamChunk.Failed(result.error, result.response))
            }
        }
    }

    override suspend fun testConnection(
        baseUrl: String,
        apiKey: String,
        modelId: String,
        authType: AuthType,
        timeoutMs: Long
    ): AIResult {
        val probeRequest = AIRequest(
            category = AICategory.TEXT,
            messages = listOf(AIMessage(role = "user", content = "Ping. Reply with OK.")),
            maxTokens = 24,
            temperature = 0.2
        )
        return transport.postChatCompletion(
            providerType = ProviderType.CUSTOM_API,
            baseUrl = baseUrl.ifBlank { ProviderType.CUSTOM_API.defaultBaseUrl },
            apiKey = apiKey,
            modelId = modelId,
            request = probeRequest,
            authType = authType,
            timeoutMs = timeoutMs
        )
    }
}
