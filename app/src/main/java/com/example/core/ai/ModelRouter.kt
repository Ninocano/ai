package com.example.core.ai

/**
 * Outcome of validating a candidate [ModelSlotConfig] before sending a network request.
 */
sealed interface SlotSelectionDecision {
    data class Eligible(val slot: ModelSlotConfig) : SlotSelectionDecision
    data class Skipped(
        val slot: ModelSlotConfig,
        val reason: AIError
    ) : SlotSelectionDecision
}

/**
 * Responsible for selecting and ordering candidate models for an [AIRequest]:
 *
 * PRIMARY -> if failed -> FALLBACK -> if failed -> BACKUP -> if failed -> return error.
 *
 * Also verifies [ModelCapability] requirements before allowing a model to be invoked.
 */
class ModelRouter {

    /**
     * Evaluates PRIMARY, FALLBACK, and BACKUP slots in order for the request's category.
     */
    fun evaluateSlots(
        request: AIRequest,
        group: CategoryModelGroup
    ): List<SlotSelectionDecision> {
        val requiredCaps = request.requiredCapabilities()
        return group.orderedSlots().map { slot ->
            validateSlot(slot, requiredCaps)
        }
    }

    /**
     * Checks whether a single [ModelSlotConfig] is enabled, has a configured model ID,
     * and supports all required capabilities for the request.
     */
    fun validateSlot(
        slot: ModelSlotConfig,
        requiredCapabilities: Set<ModelCapability>
    ): SlotSelectionDecision {
        if (!slot.enabled) {
            return SlotSelectionDecision.Skipped(
                slot = slot,
                reason = AIError.InvalidRequestError(
                    userMessage = "Slot ${slot.priority.displayName} dinonaktifkan."
                )
            )
        }

        if (slot.modelId.isBlank()) {
            return SlotSelectionDecision.Skipped(
                slot = slot,
                reason = AIError.InvalidRequestError(
                    userMessage = "Model ID pada slot ${slot.priority.displayName} belum diisi."
                )
            )
        }

        if (slot.baseUrl.isBlank()) {
            return SlotSelectionDecision.Skipped(
                slot = slot,
                reason = AIError.InvalidRequestError(
                    userMessage = "Base URL pada slot ${slot.priority.displayName} belum diisi."
                )
            )
        }

        // Check both explicit slot capability metadata and heuristic compatibility
        val inferredCaps = CapabilityInspector.inferCapabilitiesFromModelId(
            modelId = slot.modelId,
            category = slot.category
        )
        val supportedCaps = slot.capabilities.intersect(inferredCaps)
        val missingCaps = requiredCapabilities - supportedCaps

        if (missingCaps.isNotEmpty()) {
            val message = when {
                ModelCapability.IMAGE_INPUT in missingCaps ->
                    "Model '${slot.modelId}' tidak mendukung image input untuk Vision."
                ModelCapability.AUDIO_INPUT in missingCaps ->
                    "Model '${slot.modelId}' tidak mendukung audio input untuk Speech To Text."
                ModelCapability.AUDIO_OUTPUT in missingCaps ->
                    "Model '${slot.modelId}' tidak mendukung audio output untuk Text To Speech."
                ModelCapability.TOOL_CALLING in missingCaps ->
                    "Model '${slot.modelId}' tidak mendukung tool calling."
                ModelCapability.STRUCTURED_OUTPUT in missingCaps ->
                    "Model '${slot.modelId}' tidak mendukung structured output."
                else ->
                    "Model '${slot.modelId}' tidak mendukung capability: ${
                        missingCaps.joinToString { it.displayName }
                    }."
            }
            return SlotSelectionDecision.Skipped(
                slot = slot,
                reason = AIError.UnsupportedCapabilityError(
                    userMessage = message,
                    missingCapabilities = missingCaps
                )
            )
        }

        return SlotSelectionDecision.Eligible(slot)
    }

    /**
     * Determines whether an error returned by a slot should trigger failover to the next
     * slot (PRIMARY -> FALLBACK -> BACKUP).
     *
     * Per specification, failover occurs on:
     * - network error
     * - timeout
     * - invalid API key / authentication error
     * - HTTP / provider error
     * - rate limit
     * - unsupported capability
     * - malformed response (parse error)
     */
    fun shouldFallback(error: AIError): Boolean = when (error) {
        is AIError.NetworkError,
        is AIError.TimeoutError,
        is AIError.AuthenticationError,
        is AIError.RateLimitError,
        is AIError.InvalidRequestError,
        is AIError.UnsupportedCapabilityError,
        is AIError.ProviderError,
        is AIError.ParseError,
        is AIError.UnknownError -> true
    }
}
