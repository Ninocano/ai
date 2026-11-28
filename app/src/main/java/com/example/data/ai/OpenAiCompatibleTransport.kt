package com.example.data.ai

import com.example.core.ai.AIError
import com.example.core.ai.AIMessage
import com.example.core.ai.AIRequest
import com.example.core.ai.AIResponse
import com.example.core.ai.AIResult
import com.example.core.ai.AIUsage
import com.example.core.ai.AuthType
import com.example.core.ai.ProviderType
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

/**
 * Shared coroutine-aware HTTP transport for OpenAI-compatible and OpenRouter endpoints.
 *
 * Features:
 * - Always runs off the Main Thread via OkHttp asynchronous enqueue + `suspendCancellableCoroutine`.
 * - Cancels the in-flight HTTP call immediately if the caller coroutine is cancelled.
 * - Maps HTTP status codes and network exceptions to human-friendly [AIError] subtypes.
 * - Never includes API keys or Authorization headers in error messages or logs.
 */
class OpenAiCompatibleTransport(
    private val baseClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()
) {
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun postChatCompletion(
        providerType: ProviderType,
        baseUrl: String,
        apiKey: String,
        modelId: String,
        request: AIRequest,
        authType: AuthType = AuthType.BEARER_TOKEN,
        extraHeaders: Map<String, String> = emptyMap(),
        timeoutMs: Long = 25_000L
    ): AIResult {
        val cleanBaseUrl = baseUrl.trim().trimEnd('/')
        if (!cleanBaseUrl.startsWith("http://") && !cleanBaseUrl.startsWith("https://")) {
            val err = AIError.InvalidRequestError(
                userMessage = "Base URL tidak valid. Gunakan format https://..."
            )
            return AIResult.Failure(
                error = err,
                response = emptyFailureResponse(providerType, modelId, err)
            )
        }

        val cleanKey = apiKey.trim()
        if (cleanKey.isEmpty()) {
            val err = AIError.AuthenticationError(
                userMessage = "API key tidak valid atau belum diisi.",
                providerName = providerType.displayName
            )
            return AIResult.Failure(
                error = err,
                response = emptyFailureResponse(providerType, modelId, err)
            )
        }

        val cleanModel = modelId.trim()
        if (cleanModel.isEmpty()) {
            val err = AIError.InvalidRequestError(
                userMessage = "Model ID belum diisi."
            )
            return AIResult.Failure(
                error = err,
                response = emptyFailureResponse(providerType, modelId, err)
            )
        }

        val endpointUrl = if (cleanBaseUrl.endsWith("/chat/completions")) {
            cleanBaseUrl
        } else {
            "$cleanBaseUrl/chat/completions"
        }

        val payloadJson = buildChatPayload(cleanModel, request)
        val requestBuilder = Request.Builder()
            .url(endpointUrl)
            .post(payloadJson.toString().toRequestBody(jsonMediaType))
            .header("Accept", "application/json")

        when (authType) {
            AuthType.BEARER_TOKEN ->
                requestBuilder.header("Authorization", "Bearer $cleanKey")
            AuthType.X_API_KEY ->
                requestBuilder.header("x-api-key", cleanKey)
        }

        extraHeaders.forEach { (k, v) ->
            requestBuilder.header(k, v)
        }

        val configuredClient = baseClient.newBuilder()
            .callTimeout(timeoutMs, TimeUnit.MILLISECONDS)
            .readTimeout(timeoutMs, TimeUnit.MILLISECONDS)
            .build()

        val startMs = System.currentTimeMillis()
        val call = configuredClient.newCall(requestBuilder.build())

        return executeCallCancellable(
            call = call,
            providerType = providerType,
            modelId = cleanModel,
            startMs = startMs,
            timeoutMs = timeoutMs
        )
    }

    private fun buildChatPayload(modelId: String, request: AIRequest): JSONObject {
        val root = JSONObject()
        root.put("model", modelId)
        root.put("temperature", request.temperature)
        root.put("max_tokens", request.maxTokens)

        val messagesArray = JSONArray()
        if (!request.systemPrompt.isNullOrBlank()) {
            messagesArray.put(
                JSONObject().apply {
                    put("role", "system")
                    put("content", request.systemPrompt)
                }
            )
        }
        val imageBytes = request.image
        for ((index, msg) in request.messages.withIndex()) {
            val isLastUserMessageWithImage = imageBytes != null &&
                imageBytes.isNotEmpty() &&
                msg.role == "user" &&
                index == request.messages.lastIndex

            if (isLastUserMessageWithImage && imageBytes != null) {
                val base64Jpeg = android.util.Base64.encodeToString(
                    imageBytes,
                    android.util.Base64.NO_WRAP
                )
                val contentArray = JSONArray().apply {
                    put(
                        JSONObject().apply {
                            put("type", "text")
                            put("text", msg.content.ifBlank { "Jelaskan gambar ini." })
                        }
                    )
                    put(
                        JSONObject().apply {
                            put("type", "image_url")
                            put(
                                "image_url",
                                JSONObject().apply {
                                    put("url", "data:image/jpeg;base64,$base64Jpeg")
                                }
                            )
                        }
                    )
                }
                messagesArray.put(
                    JSONObject().apply {
                        put("role", msg.role)
                        put("content", contentArray)
                    }
                )
            } else {
                messagesArray.put(
                    JSONObject().apply {
                        put("role", msg.role)
                        put("content", msg.content)
                    }
                )
            }
        }
        root.put("messages", messagesArray)
        return root
    }

    private suspend fun executeCallCancellable(
        call: Call,
        providerType: ProviderType,
        modelId: String,
        startMs: Long,
        timeoutMs: Long
    ): AIResult = suspendCancellableCoroutine { continuation ->
        continuation.invokeOnCancellation {
            try {
                call.cancel()
            } catch (_: Exception) {
            }
        }

        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (!continuation.isActive) return
                val elapsed = System.currentTimeMillis() - startMs
                val aiError = when (e) {
                    is SocketTimeoutException -> AIError.TimeoutError(
                        userMessage = "Permintaan ke ${providerType.displayName} melebihi batas waktu (timeout).",
                        timeoutMs = timeoutMs
                    )
                    is UnknownHostException -> AIError.NetworkError(
                        userMessage = "Tidak dapat terhubung ke server ${providerType.displayName}. Periksa koneksi internet atau Base URL."
                    )
                    else -> {
                        if (e.message?.contains("timeout", ignoreCase = true) == true ||
                            e.message?.contains("timed out", ignoreCase = true) == true
                        ) {
                            AIError.TimeoutError(
                                userMessage = "Permintaan ke ${providerType.displayName} melebihi batas waktu (timeout).",
                                timeoutMs = timeoutMs
                            )
                        } else {
                            AIError.NetworkError(
                                userMessage = "Koneksi jaringan gagal saat menghubungi ${providerType.displayName}."
                            )
                        }
                    }
                }
                continuation.resume(
                    AIResult.Failure(
                        error = aiError,
                        response = emptyFailureResponse(providerType, modelId, aiError, elapsed)
                    )
                )
            }

            override fun onResponse(call: Call, response: Response) {
                if (!continuation.isActive) {
                    response.close()
                    return
                }
                val elapsed = System.currentTimeMillis() - startMs
                val statusCode = response.code
                val rawBody = try {
                    response.body?.string().orEmpty()
                } catch (_: Exception) {
                    ""
                } finally {
                    response.close()
                }

                if (!response.isSuccessful) {
                    val mappedError = mapHttpError(statusCode, rawBody, providerType)
                    continuation.resume(
                        AIResult.Failure(
                            error = mappedError,
                            response = emptyFailureResponse(
                                providerType = providerType,
                                modelId = modelId,
                                error = mappedError,
                                latencyMs = elapsed,
                                rawResponse = sanitizeRawBody(rawBody)
                            )
                        )
                    )
                    return
                }

                val parsed = parseCompletionResponse(
                    rawBody = rawBody,
                    providerType = providerType,
                    fallbackModelId = modelId,
                    latencyMs = elapsed
                )
                continuation.resume(parsed)
            }
        })
    }

    internal fun mapHttpError(
        statusCode: Int,
        rawBody: String,
        providerType: ProviderType
    ): AIError {
        val serverMsg = extractServerErrorMessage(rawBody)
        return when (statusCode) {
            401, 403 -> AIError.AuthenticationError(
                userMessage = "API key tidak valid.",
                providerName = providerType.displayName
            )
            429 -> AIError.RateLimitError(
                userMessage = "Batas permintaan (rate limit) ${providerType.displayName} tercapai. Coba lagi nanti."
            )
            408, 504 -> AIError.TimeoutError(
                userMessage = "Server ${providerType.displayName} melebihi batas waktu respons."
            )
            400, 404, 422 -> {
                val detail = if (serverMsg.isNotBlank()) " ($serverMsg)" else ""
                AIError.InvalidRequestError(
                    userMessage = "Permintaan atau Model ID tidak valid pada ${providerType.displayName}$detail.",
                    statusCode = statusCode
                )
            }
            in 500..599 -> AIError.ProviderError(
                userMessage = "Server ${providerType.displayName} sedang mengalami gangguan (HTTP $statusCode).",
                statusCode = statusCode
            )
            else -> AIError.ProviderError(
                userMessage = "Gagal memproses permintaan di ${providerType.displayName} (HTTP $statusCode).",
                statusCode = statusCode
            )
        }
    }

    internal fun parseCompletionResponse(
        rawBody: String,
        providerType: ProviderType,
        fallbackModelId: String,
        latencyMs: Long
    ): AIResult {
        if (rawBody.isBlank()) {
            val err = AIError.ParseError("Respons dari ${providerType.displayName} kosong.")
            return AIResult.Failure(
                error = err,
                response = emptyFailureResponse(providerType, fallbackModelId, err, latencyMs)
            )
        }

        return try {
            val json = JSONObject(rawBody)

            // Check if server returned a 200 OK body with an embedded "error" object (can happen on OpenRouter)
            val embeddedError = json.optJSONObject("error")
            if (embeddedError != null) {
                val code = embeddedError.optInt("code", 400)
                val mapped = mapHttpError(code, rawBody, providerType)
                return AIResult.Failure(
                    error = mapped,
                    response = emptyFailureResponse(
                        providerType = providerType,
                        modelId = fallbackModelId,
                        error = mapped,
                        latencyMs = latencyMs,
                        rawResponse = sanitizeRawBody(rawBody)
                    )
                )
            }

            val choices = json.optJSONArray("choices")
            if (choices == null || choices.length() == 0) {
                val err = AIError.ParseError(
                    "Format respons ${providerType.displayName} tidak memiliki 'choices'."
                )
                return AIResult.Failure(
                    error = err,
                    response = emptyFailureResponse(
                        providerType = providerType,
                        modelId = fallbackModelId,
                        error = err,
                        latencyMs = latencyMs,
                        rawResponse = sanitizeRawBody(rawBody)
                    )
                )
            }

            val firstChoice = choices.optJSONObject(0)
            val messageObj = firstChoice?.optJSONObject("message")
            val contentText = when {
                messageObj != null -> messageObj.optString("content", "")
                firstChoice != null -> firstChoice.optString("text", "")
                else -> ""
            }.trim()

            if (contentText.isEmpty()) {
                val err = AIError.ParseError(
                    "Respons teks dari ${providerType.displayName} kosong."
                )
                return AIResult.Failure(
                    error = err,
                    response = emptyFailureResponse(
                        providerType = providerType,
                        modelId = fallbackModelId,
                        error = err,
                        latencyMs = latencyMs,
                        rawResponse = sanitizeRawBody(rawBody)
                    )
                )
            }

            val actualModel = json.optString("model", fallbackModelId).ifBlank { fallbackModelId }
            val usageObj = json.optJSONObject("usage")
            val usage = if (usageObj != null) {
                AIUsage(
                    promptTokens = usageObj.optInt("prompt_tokens", 0),
                    completionTokens = usageObj.optInt("completion_tokens", 0),
                    totalTokens = usageObj.optInt("total_tokens", 0)
                )
            } else {
                null
            }

            val aiResponse = AIResponse(
                success = true,
                text = contentText,
                provider = providerType,
                model = actualModel,
                usage = usage,
                error = null,
                rawResponse = sanitizeRawBody(rawBody),
                latencyMs = latencyMs
            )
            AIResult.Success(aiResponse)
        } catch (_: Exception) {
            val err = AIError.ParseError(
                "Gagal membaca struktur JSON dari ${providerType.displayName}."
            )
            AIResult.Failure(
                error = err,
                response = emptyFailureResponse(
                    providerType = providerType,
                    modelId = fallbackModelId,
                    error = err,
                    latencyMs = latencyMs,
                    rawResponse = sanitizeRawBody(rawBody)
                )
            )
        }
    }

    private fun extractServerErrorMessage(rawBody: String): String {
        return try {
            val json = JSONObject(rawBody)
            val errObj = json.optJSONObject("error")
            val msg = errObj?.optString("message") ?: json.optString("message", "")
            // Redact anything that looks like a key
            msg.replace(Regex("sk-[A-Za-z0-9_-]+"), "[REDACTED]")
                .take(120)
        } catch (_: Exception) {
            ""
        }
    }

    private fun sanitizeRawBody(raw: String): String {
        return raw.replace(Regex("sk-[A-Za-z0-9_-]+"), "[REDACTED]")
            .take(1500)
    }

    private fun emptyFailureResponse(
        providerType: ProviderType,
        modelId: String,
        error: AIError,
        latencyMs: Long = 0L,
        rawResponse: String? = null
    ): AIResponse = AIResponse(
        success = false,
        text = "",
        provider = providerType,
        model = modelId,
        error = error,
        rawResponse = rawResponse,
        latencyMs = latencyMs
    )
}
