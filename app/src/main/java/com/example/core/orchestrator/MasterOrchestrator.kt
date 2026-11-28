package com.example.core.orchestrator

import com.example.core.ai.AICategory
import com.example.core.ai.AIEngine
import com.example.core.ai.AIMessage
import com.example.core.ai.AIRequest
import com.example.core.ai.AIResult
import com.example.core.memory.ContextBuilder
import com.example.core.memory.ConversationSummarizer
import com.example.core.memory.MemoryExtractor
import com.example.core.memory.MemoryItem
import com.example.core.memory.MemoryRetriever
import com.example.core.realtime.WebSourceCitation
import com.example.core.tools.ToolCall
import com.example.core.tools.ToolExecutor
import com.example.core.tools.ToolRegistry
import com.example.core.tools.ToolResult
import java.util.UUID

/**
 * Central decision-making brain of CAPKIDI (STEPS 3–7).
 *
 * Full Integrated Flow:
 * User Input
 *   ↓
 * MasterOrchestrator
 *   ↓
 * DirectCommandRouter + RealTimeDetector (fast path for unambiguous commands & real-time queries)
 *   ↓
 * MemoryRetriever / ContextBuilder (retrieves top relevant memories without dumping full DB)
 *   ↓ (if complex / ambiguous)
 * AIEngine Decision Model (structured JSON tool call or context-aware chat reply)
 *   ↓
 * ToolCall -> ToolRegistry -> PermissionManager -> ToolExecutor -> Android / Real-Time / Memory Tool
 *   ↓
 * ToolResult
 *   ↓
 * ResponseGenerator
 *   ↓
 * MemoryExtractor + ConversationSummarizer (persists important user facts/preferences locally if Memory is ON)
 *   ↓
 * OrchestratorExecutionReport
 */
class MasterOrchestrator(
    private val toolRegistry: ToolRegistry,
    private val toolExecutor: ToolExecutor,
    private val aiEngine: AIEngine? = null,
    private val directCommandRouter: DirectCommandRouter = DirectCommandRouter(),
    private val responseGenerator: ResponseGenerator = ResponseGenerator(),
    private val memoryRetriever: MemoryRetriever? = null,
    private val memoryExtractor: MemoryExtractor? = null,
    private val contextBuilder: ContextBuilder? = null,
    private val conversationSummarizer: ConversationSummarizer? = null
) {
    @Volatile
    var webAccessEnabled: Boolean = true

    @Volatile
    var newsSearchEnabled: Boolean = true

    @Volatile
    var weatherEnabled: Boolean = true

    @Volatile
    var researchEnabled: Boolean = true

    fun clearConversationHistory() {
        conversationSummarizer?.clearRecentTurns()
    }

    /**
     * Processes natural language [userInput] end-to-end.
     */
    suspend fun processUserInput(userInput: String): OrchestratorExecutionReport {
        val startMs = System.currentTimeMillis()
        val trimmedInput = userInput.trim()

        if (trimmedInput.isEmpty()) {
            return OrchestratorExecutionReport(
                userInput = userInput,
                intentCategory = UserIntentCategory.CHAT,
                routedViaDirectCommand = true,
                routerSource = "DirectCommandRouter",
                finalResponse = "Silakan masukkan perintah atau pertanyaan untuk CAPKIDI.",
                totalLatencyMs = 0L
            )
        }

        // 1. Retrieve relevant local memories for context (if available and enabled)
        val relevantMemories: List<MemoryItem> = memoryRetriever
            ?.retrieveRelevantMemories(currentQuery = trimmedInput, maxItems = 4)
            .orEmpty()

        // 2. Try fast Direct Command Routing first
        val directDecision = directCommandRouter.tryRouteDirectCommand(trimmedInput)
        val decision: IntentRoutingDecision = directDecision
            ?: resolveWithAIDecisionModel(trimmedInput, relevantMemories)

        // 3. If decision contains a ToolCall, execute it through ToolExecutor
        val toolCall = decision.toolCall
        if (toolCall != null) {
            val effectiveToolCall = enrichToolCallWithMemoryIfNeeded(toolCall)
            val toolResult = toolExecutor.execute(
                toolCall = effectiveToolCall,
                incomingIntentLabel = decision.intentCategory.name
            )
            val finalReply = responseGenerator.generateFromToolResult(toolResult)
            val extractedCitations = extractCitationsFromToolResult(toolResult)

            // 4. If this was NOT already a MEMORY_SAVE/MEMORY_UPDATE tool call, let MemoryExtractor inspect the turn
            val autoExtractedMemory = if (
                effectiveToolCall.toolName !in setOf("MEMORY_SAVE", "MEMORY_UPDATE", "MEMORY_QUERY")
            ) {
                memoryExtractor?.extractAndSaveIfImportant(trimmedInput, finalReply)
            } else {
                null
            }

            conversationSummarizer?.recordTurnAndSummarizeIfNeeded(trimmedInput, finalReply)
            val totalElapsed = System.currentTimeMillis() - startMs

            return OrchestratorExecutionReport(
                userInput = trimmedInput,
                intentCategory = decision.intentCategory,
                routedViaDirectCommand = decision.isDirectCommand,
                routerSource = decision.routerSource,
                toolCall = effectiveToolCall,
                toolResult = toolResult,
                finalResponse = finalReply,
                aiProviderUsed = decision.aiProviderUsed ?: toolResult.data["aiProvider"]?.toString(),
                aiModelUsed = decision.aiModelUsed ?: toolResult.data["aiModel"]?.toString(),
                totalLatencyMs = totalElapsed,
                sources = extractedCitations,
                memoriesUsed = relevantMemories,
                extractedMemory = autoExtractedMemory
            )
        }

        // 5. Conversational / Static Knowledge turn: check if user stated an important personal fact
        // (e.g., "Gue tinggal di Jakarta.") and persist it via MemoryExtractor if Memory is ON
        val autoExtracted = memoryExtractor?.extractAndSaveIfImportant(
            userInput = trimmedInput,
            assistantResponse = decision.directChatReply.orEmpty()
        )

        val finalChatResponse = when {
            decision.directChatReply != null -> decision.directChatReply
            autoExtracted != null ->
                "Siap, informasi penting tersebut sudah gue catat di Memory lokal (${autoExtracted.key} = ${autoExtracted.value})."
            else ->
                "Perintah belum dikenali sebagai tool langsung. Konfigurasikan AI Model di Settings untuk penalaran bebas."
        }

        conversationSummarizer?.recordTurnAndSummarizeIfNeeded(trimmedInput, finalChatResponse)
        val totalElapsed = System.currentTimeMillis() - startMs

        return OrchestratorExecutionReport(
            userInput = trimmedInput,
            intentCategory = decision.intentCategory,
            routedViaDirectCommand = decision.isDirectCommand,
            routerSource = decision.routerSource,
            toolCall = null,
            toolResult = null,
            finalResponse = finalChatResponse,
            aiProviderUsed = decision.aiProviderUsed,
            aiModelUsed = decision.aiModelUsed,
            totalLatencyMs = totalElapsed,
            memoriesUsed = relevantMemories,
            extractedMemory = autoExtracted
        )
    }

    /**
     * Executes a specific tool directly by name and arguments (used by diagnostic/test consoles).
     */
    suspend fun executeToolDirectly(
        toolName: String,
        arguments: Map<String, Any?> = emptyMap()
    ): OrchestratorExecutionReport {
        val startMs = System.currentTimeMillis()
        val call = ToolCall(
            id = "manual_${UUID.randomUUID().toString().take(8)}",
            toolName = toolName,
            arguments = arguments
        )
        val effectiveCall = enrichToolCallWithMemoryIfNeeded(call)
        val result: ToolResult = toolExecutor.execute(
            toolCall = effectiveCall,
            incomingIntentLabel = "TOOLS_TEST_DIRECT"
        )
        val responseText = responseGenerator.generateFromToolResult(result)
        val citations = extractCitationsFromToolResult(result)
        val elapsed = System.currentTimeMillis() - startMs

        return OrchestratorExecutionReport(
            userInput = "DIRECT_TOOL: $toolName",
            intentCategory = UserIntentCategory.ACTION,
            routedViaDirectCommand = true,
            routerSource = "ManualToolTest",
            toolCall = effectiveCall,
            toolResult = result,
            finalResponse = responseText,
            totalLatencyMs = elapsed,
            sources = citations
        )
    }

    private suspend fun enrichToolCallWithMemoryIfNeeded(toolCall: ToolCall): ToolCall {
        if (toolCall.toolName == "GET_WEATHER") {
            val currentLoc = toolCall.arguments["location"]?.toString()?.trim().orEmpty()
            if (currentLoc.isEmpty()) {
                val savedCity = memoryRetriever?.findUserLocation()
                if (!savedCity.isNullOrBlank()) {
                    return toolCall.copy(
                        arguments = toolCall.arguments + ("location" to savedCity)
                    )
                }
            }
        }
        return toolCall
    }

    private fun extractCitationsFromToolResult(result: ToolResult): List<WebSourceCitation> {
        val rawSources = result.data["sources"] as? List<*> ?: return emptyList()
        return rawSources.mapNotNull { item ->
            val map = item as? Map<*, *> ?: return@mapNotNull null
            val title = map["title"]?.toString()?.trim().orEmpty()
            val url = map["url"]?.toString()?.trim().orEmpty()
            val publishedAt = map["publishedAt"]?.toString()?.trim()?.takeIf { it.isNotEmpty() }
            if (title.isNotEmpty() && (url.startsWith("http://") || url.startsWith("https://"))) {
                WebSourceCitation(
                    title = title,
                    url = url,
                    publishedAt = publishedAt
                )
            } else {
                null
            }
        }
    }

    private suspend fun resolveWithAIDecisionModel(
        userInput: String,
        relevantMemories: List<MemoryItem>
    ): IntentRoutingDecision {
        val fallbackCategory = directCommandRouter.classifyHighLevelCategory(userInput)

        // If user states a clear personal fact like "Gue tinggal di Jakarta" without an active LLM,
        // let MemoryExtractor handle it gracefully without failing
        val candidate = memoryExtractor?.extractCandidate(userInput)
        if (candidate != null && aiEngine == null) {
            return IntentRoutingDecision(
                intentCategory = UserIntentCategory.MEMORY_SAVE,
                isDirectCommand = true,
                toolCall = null,
                directChatReply = null,
                routerSource = "LocalMemoryExtractor"
            )
        }

        val engine = aiEngine ?: return IntentRoutingDecision(
            intentCategory = fallbackCategory,
            isDirectCommand = false,
            toolCall = null,
            directChatReply = "AI Engine belum dikonfigurasi. Gunakan perintah langsung (seperti 'Bangunin gua jam 6', 'Timer 10 menit', 'Nyalakan senter', 'Cuaca Jakarta', 'Berita AI terbaru') atau atur API key di Settings.",
            routerSource = "OfflineFallback"
        )

        val baseSystemPrompt = AIToolDecisionParser.buildDecisionSystemPrompt(toolRegistry)
        val builtContext = contextBuilder?.buildContext(
            userInput = userInput,
            baseSystemPrompt = baseSystemPrompt
        )
        val effectiveSystemPrompt = builtContext?.systemPromptWithContext ?: buildString {
            append(baseSystemPrompt)
            if (relevantMemories.isNotEmpty()) {
                append("\n\nKonteks Memory User:\n")
                relevantMemories.forEach { m -> append("- ${m.key}: ${m.value}\n") }
            }
        }
        val effectiveMessages = builtContext?.messages ?: listOf(AIMessage(role = "user", content = userInput))
        val toolDefs = toolRegistry.toAIToolDefinitions()

        val toolCategoryRequest = AIRequest(
            category = AICategory.TOOL,
            messages = effectiveMessages,
            systemPrompt = effectiveSystemPrompt,
            temperature = 0.1,
            maxTokens = 350,
            tools = toolDefs,
            structuredOutput = true
        )

        var aiResult = engine.execute(toolCategoryRequest)
        if (aiResult is AIResult.Failure) {
            val textFallbackRequest = toolCategoryRequest.copy(
                category = AICategory.TEXT,
                tools = emptyList(),
                structuredOutput = false
            )
            aiResult = engine.execute(textFallbackRequest)
        }

        return when (aiResult) {
            is AIResult.Success -> {
                AIToolDecisionParser.parseDecisionResponse(
                    rawAiText = aiResult.response.text,
                    fallbackCategory = fallbackCategory,
                    providerName = aiResult.response.provider?.displayName,
                    modelName = aiResult.response.model
                )
            }
            is AIResult.Failure -> {
                if (candidate != null) {
                    IntentRoutingDecision(
                        intentCategory = UserIntentCategory.MEMORY_SAVE,
                        isDirectCommand = true,
                        toolCall = null,
                        directChatReply = null,
                        routerSource = "LocalMemoryExtractor"
                    )
                } else {
                    IntentRoutingDecision(
                        intentCategory = fallbackCategory,
                        isDirectCommand = false,
                        toolCall = null,
                        directChatReply = "Perintah ini memerlukan AI Decision Model, namun koneksi AI belum aktif (${aiResult.error.userMessage}).",
                        routerSource = "AIEngine (Fallback Notice)"
                    )
                }
            }
        }
    }
}
