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
 * Primary AI Provider implementation for OpenRouter (`https://openrouter.ai/api/v1` default,
 * configurable by the user in Settings).
 *
 * No API key, model ID, or base URL is hardcoded into request execution.
 */
class OpenRouterProvider(
    private val transport: OpenAiCompatibleTransport = OpenAiCompatibleTransport()
) : AIProvider {

    override val providerType: ProviderType = ProviderType.OPENROUTER

    private val openRouterHeaders = mapOf(
        "HTTP-Referer" to "https://capkidi.assistant.android",
        "X-Title" to "CAPKIDI AI Companion"
    )

    override suspend fun execute(
        request: AIRequest,
        slotConfig: ModelSlotConfig,
        apiKey: String,
        authType: AuthType,
        timeoutMs: Long
    ): AIResult {
        val targetBaseUrl = slotConfig.baseUrl.ifBlank { ProviderType.OPENROUTER.defaultBaseUrl }
        return transport.postChatCompletion(
            providerType = ProviderType.OPENROUTER,
            baseUrl = targetBaseUrl,
            apiKey = apiKey,
            modelId = slotConfig.modelId,
            request = request,
            authType = AuthType.BEARER_TOKEN,
            extraHeaders = openRouterHeaders,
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
                provider = ProviderType.OPENROUTER,
                modelId = slotConfig.modelId
            )
        )
        when (val result = execute(request, slotConfig, apiKey, authType, timeoutMs)) {
            is AIResult.Success -> {
                emit(
                    AIStreamChunk.Delta(
                        textChunk = result.response.text,
                        accumulatedText = result.response.text,
                        provider = ProviderType.OPENROUTER,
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
            providerType = ProviderType.OPENROUTER,
            baseUrl = baseUrl.ifBlank { ProviderType.OPENROUTER.defaultBaseUrl },
            apiKey = apiKey,
            modelId = modelId,
            request = probeRequest,
            authType = AuthType.BEARER_TOKEN,
            extraHeaders = openRouterHeaders,
            timeoutMs = timeoutMs
        )
    }
}
