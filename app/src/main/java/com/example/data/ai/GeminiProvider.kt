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
 * Gemini AI Provider implementation using Google's OpenAI-compatible REST endpoint
 * (`https://generativelanguage.googleapis.com/v1beta/openai` by default, user-configurable).
 */
class GeminiProvider(
    private val transport: OpenAiCompatibleTransport = OpenAiCompatibleTransport()
) : AIProvider {

    override val providerType: ProviderType = ProviderType.GEMINI

    override suspend fun execute(
        request: AIRequest,
        slotConfig: ModelSlotConfig,
        apiKey: String,
        authType: AuthType,
        timeoutMs: Long
    ): AIResult {
        val normalizedUrl = normalizeGeminiOpenAiBaseUrl(
            slotConfig.baseUrl.ifBlank { ProviderType.GEMINI.defaultBaseUrl }
        )
        return transport.postChatCompletion(
            providerType = ProviderType.GEMINI,
            baseUrl = normalizedUrl,
            apiKey = apiKey,
            modelId = slotConfig.modelId,
            request = request,
            authType = AuthType.BEARER_TOKEN,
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
                provider = ProviderType.GEMINI,
                modelId = slotConfig.modelId
            )
        )
        when (val result = execute(request, slotConfig, apiKey, authType, timeoutMs)) {
            is AIResult.Success -> {
                emit(
                    AIStreamChunk.Delta(
                        textChunk = result.response.text,
                        accumulatedText = result.response.text,
                        provider = ProviderType.GEMINI,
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
        val normalizedUrl = normalizeGeminiOpenAiBaseUrl(
            baseUrl.ifBlank { ProviderType.GEMINI.defaultBaseUrl }
        )
        val probeRequest = AIRequest(
            category = AICategory.TEXT,
            messages = listOf(AIMessage(role = "user", content = "Ping. Reply with OK.")),
            maxTokens = 24,
            temperature = 0.2
        )
        return transport.postChatCompletion(
            providerType = ProviderType.GEMINI,
            baseUrl = normalizedUrl,
            apiKey = apiKey,
            modelId = modelId,
            request = probeRequest,
            authType = AuthType.BEARER_TOKEN,
            timeoutMs = timeoutMs
        )
    }

    private fun normalizeGeminiOpenAiBaseUrl(rawUrl: String): String {
        val trimmed = rawUrl.trim().trimEnd('/')
        return if (trimmed.endsWith("/v1beta")) {
            "$trimmed/openai"
        } else {
            trimmed
        }
    }
}
