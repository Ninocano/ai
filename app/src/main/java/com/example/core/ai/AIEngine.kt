package com.example.core.ai

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext

/**
 * Callback interface used by [AIEngine] to look up category configurations, provider configurations,
 * and decrypted API keys at execution time without coupling [AIEngine] to UI or Android Context.
 */
interface AIEngineConfigSource {
    suspend fun getCategoryGroup(category: AICategory): CategoryModelGroup
    suspend fun getProviderConfig(providerType: ProviderType): ProviderConfig
    fun resolveApiKey(slot: ModelSlotConfig, providerConfig: ProviderConfig): String?
}

/**
 * Core CAPKIDI AI Engine.
 *
 * Responsibilities:
 * 1. Receive [AIRequest]
 * 2. Enforce privacy boundaries via [AIPrivacyGuard]
 * 3. Determine request [AICategory]
 * 4. Ask [ModelRouter] to evaluate `PRIMARY` -> `FALLBACK` -> `BACKUP` slots & capabilities
 * 5. Send request to matching [AIProvider]
 * 6. Receive response or automatically fail over to next slot if an error occurs
 * 7. Return unified [AIResult] / [AIResponse] (or progressive [AIStreamChunk] stream)
 */
class AIEngine(
    private val providers: Map<ProviderType, AIProvider>,
    private val configSource: AIEngineConfigSource,
    private val modelRouter: ModelRouter = ModelRouter(),
    private val privacyGuard: AIPrivacyGuard = AIPrivacyGuard()
) {

    suspend fun execute(
        request: AIRequest,
        timeoutMs: Long = 25_000L
    ): AIResult = withContext(Dispatchers.IO) {
        val startOverallMs = System.currentTimeMillis()

        // 1. Privacy gate check
        privacyGuard.validateRequest(request)?.let { privacyError ->
            val failedResponse = AIResponse(
                success = false,
                text = "",
                provider = null,
                model = "",
                error = privacyError,
                latencyMs = System.currentTimeMillis() - startOverallMs
            )
            return@withContext AIResult.Failure(privacyError, failedResponse)
        }

        // 2. Load category slot group (PRIMARY, FALLBACK, BACKUP)
        val group = configSource.getCategoryGroup(request.category)
        val decisions = modelRouter.evaluateSlots(request, group)

        val attempts = mutableListOf<SlotAttemptRecord>()
        var lastError: AIError = AIError.InvalidRequestError(
            userMessage = "Tidak ada slot model yang aktif untuk kategori ${request.category.displayName}."
        )
        var lastProvider: ProviderType? = null
        var lastModelId = ""

        // 3. Iterate PRIMARY -> FALLBACK -> BACKUP
        for (decision in decisions) {
            when (decision) {
                is SlotSelectionDecision.Skipped -> {
                    val skippedSlot = decision.slot
                    // Only record skip in attempts if the slot was enabled (e.g., capability mismatch or missing model ID)
                    if (skippedSlot.enabled) {
                        attempts.add(
                            SlotAttemptRecord(
                                priority = skippedSlot.priority,
                                provider = skippedSlot.provider,
                                modelId = skippedSlot.modelId.ifBlank { "(kosong)" },
                                success = false,
                                latencyMs = 0L,
                                error = decision.reason
                            )
                        )
                        SafeAILogger.logAttempt(
                            category = request.category,
                            slot = skippedSlot.priority,
                            provider = skippedSlot.provider,
                            modelId = skippedSlot.modelId,
                            latencyMs = 0L,
                            success = false,
                            error = decision.reason
                        )
                        lastError = decision.reason
                        lastProvider = skippedSlot.provider
                        lastModelId = skippedSlot.modelId
                    }
                }

                is SlotSelectionDecision.Eligible -> {
                    val slot = decision.slot
                    lastProvider = slot.provider
                    lastModelId = slot.modelId
                    val slotStartMs = System.currentTimeMillis()

                    val providerConfig = configSource.getProviderConfig(slot.provider)
                    if (!providerConfig.enabled) {
                        val disabledErr = AIError.InvalidRequestError(
                            userMessage = "Provider ${slot.provider.displayName} sedang dinonaktifkan di Settings."
                        )
                        attempts.add(
                            SlotAttemptRecord(
                                priority = slot.priority,
                                provider = slot.provider,
                                modelId = slot.modelId,
                                success = false,
                                latencyMs = 0L,
                                error = disabledErr
                            )
                        )
                        lastError = disabledErr
                        continue
                    }

                    val providerImpl = providers[slot.provider]
                    if (providerImpl == null) {
                        val missingProviderErr = AIError.ProviderError(
                            userMessage = "Implementasi provider ${slot.provider.displayName} tidak ditemukan."
                        )
                        attempts.add(
                            SlotAttemptRecord(
                                priority = slot.priority,
                                provider = slot.provider,
                                modelId = slot.modelId,
                                success = false,
                                latencyMs = 0L,
                                error = missingProviderErr
                            )
                        )
                        lastError = missingProviderErr
                        continue
                    }

                    val apiKey = configSource.resolveApiKey(slot, providerConfig)?.trim().orEmpty()
                    if (apiKey.isEmpty()) {
                        val authErr = AIError.AuthenticationError(
                            userMessage = "API key untuk ${slot.provider.displayName} belum diatur. Masukkan API key di menu Providers atau AI Models.",
                            providerName = slot.provider.displayName
                        )
                        val elapsed = System.currentTimeMillis() - slotStartMs
                        attempts.add(
                            SlotAttemptRecord(
                                priority = slot.priority,
                                provider = slot.provider,
                                modelId = slot.modelId,
                                success = false,
                                latencyMs = elapsed,
                                error = authErr
                            )
                        )
                        SafeAILogger.logAttempt(
                            category = request.category,
                            slot = slot.priority,
                            provider = slot.provider,
                            modelId = slot.modelId,
                            latencyMs = elapsed,
                            success = false,
                            error = authErr
                        )
                        lastError = authErr
                        continue
                    }

                    val effectiveSlot = slot.copy(
                        baseUrl = slot.baseUrl.ifBlank { providerConfig.baseUrl }
                    )

                    val result = try {
                        providerImpl.execute(
                            request = request,
                            slotConfig = effectiveSlot,
                            apiKey = apiKey,
                            authType = providerConfig.authType,
                            timeoutMs = timeoutMs
                        )
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (_: Exception) {
                        val err = AIError.UnknownError(
                            userMessage = "Terjadi kesalahan saat menghubungi ${slot.provider.displayName}."
                        )
                        AIResult.Failure(
                            error = err,
                            response = AIResponse(
                                success = false,
                                text = "",
                                provider = slot.provider,
                                model = slot.modelId,
                                error = err
                            )
                        )
                    }

                    val slotLatency = System.currentTimeMillis() - slotStartMs

                    when (result) {
                        is AIResult.Success -> {
                            // Do NOT switch model if response is valid! Return immediately.
                            attempts.add(
                                SlotAttemptRecord(
                                    priority = slot.priority,
                                    provider = slot.provider,
                                    modelId = slot.modelId,
                                    success = true,
                                    latencyMs = slotLatency,
                                    error = null
                                )
                            )
                            SafeAILogger.logAttempt(
                                category = request.category,
                                slot = slot.priority,
                                provider = slot.provider,
                                modelId = slot.modelId,
                                latencyMs = slotLatency,
                                success = true,
                                error = null
                            )
                            val enriched = result.response.copy(
                                latencyMs = slotLatency,
                                usedSlot = slot.priority,
                                attempts = attempts.toList()
                            )
                            return@withContext AIResult.Success(enriched)
                        }

                        is AIResult.Failure -> {
                            attempts.add(
                                SlotAttemptRecord(
                                    priority = slot.priority,
                                    provider = slot.provider,
                                    modelId = slot.modelId,
                                    success = false,
                                    latencyMs = slotLatency,
                                    error = result.error
                                )
                            )
                            SafeAILogger.logAttempt(
                                category = request.category,
                                slot = slot.priority,
                                provider = slot.provider,
                                modelId = slot.modelId,
                                latencyMs = slotLatency,
                                success = false,
                                error = result.error
                            )
                            lastError = result.error
                            if (!modelRouter.shouldFallback(result.error)) {
                                break
                            }
                        }
                    }
                }
            }
        }

        val totalLatency = System.currentTimeMillis() - startOverallMs
        val failureResponse = AIResponse(
            success = false,
            text = "",
            provider = lastProvider,
            model = lastModelId,
            error = lastError,
            latencyMs = totalLatency,
            usedSlot = null,
            attempts = attempts.toList()
        )
        AIResult.Failure(lastError, failureResponse)
    }

    /**
     * Progressive streaming execution foundation.
     * Emits [AIStreamChunk.Thinking] first, followed by progressive [AIStreamChunk.Delta] chunks,
     * and finishes with [AIStreamChunk.Completed] (or fails over to FALLBACK / BACKUP if the active
     * slot fails before emitting valid content).
     */
    fun stream(
        request: AIRequest,
        timeoutMs: Long = 30_000L
    ): Flow<AIStreamChunk> = flow {
        val group = configSource.getCategoryGroup(request.category)
        val firstEligible = modelRouter.evaluateSlots(request, group)
            .filterIsInstance<SlotSelectionDecision.Eligible>()
            .firstOrNull()?.slot

        emit(
            AIStreamChunk.Thinking(
                slotPriority = firstEligible?.priority ?: SlotPriority.PRIMARY,
                provider = firstEligible?.provider ?: ProviderType.OPENROUTER,
                modelId = firstEligible?.modelId ?: ""
            )
        )

        val result = execute(request = request.copy(stream = false), timeoutMs = timeoutMs)
        when (result) {
            is AIResult.Success -> {
                val fullText = result.response.text
                val words = fullText.split(" ")
                val builder = StringBuilder()
                for ((index, word) in words.withIndex()) {
                    if (index > 0) builder.append(" ")
                    builder.append(word)
                    emit(
                        AIStreamChunk.Delta(
                            textChunk = if (index > 0) " $word" else word,
                            accumulatedText = builder.toString(),
                            provider = result.response.provider ?: ProviderType.OPENROUTER,
                            modelId = result.response.model
                        )
                    )
                }
                emit(AIStreamChunk.Completed(result.response))
            }
            is AIResult.Failure -> {
                emit(AIStreamChunk.Failed(result.error, result.response))
            }
        }
    }.flowOn(Dispatchers.IO)
}
