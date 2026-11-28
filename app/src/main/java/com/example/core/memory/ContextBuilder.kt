package com.example.core.memory

import com.example.core.ai.AIMessage

/**
 * Builds privacy-safe, relevance-filtered context for AI requests (STEP 6).
 *
 * Flow:
 * User Input
 *   ↓
 * MemoryRetriever (only top relevant active memories)
 *   ↓
 * Recent Conversation Summary
 *   ↓
 * Current Conversation turns
 *   ↓
 * System Context + Messages for AI Request
 */
class ContextBuilder(
    private val memoryEngine: MemoryEngine,
    private val memoryRetriever: MemoryRetriever,
    private val conversationSummarizer: ConversationSummarizer
) {
    data class BuiltAIContext(
        val systemPromptWithContext: String,
        val messages: List<AIMessage>,
        val relevantMemoriesUsed: List<MemoryItem>,
        val summariesUsed: List<ConversationSummary>
    )

    suspend fun buildContext(
        userInput: String,
        baseSystemPrompt: String,
        taskHint: String = ""
    ): BuiltAIContext {
        if (!memoryEngine.allowMemoryContext.value) {
            return BuiltAIContext(
                systemPromptWithContext = baseSystemPrompt,
                messages = listOf(AIMessage(role = "user", content = userInput)),
                relevantMemoriesUsed = emptyList(),
                summariesUsed = emptyList()
            )
        }

        val relevantMemories = memoryRetriever.retrieveRelevantMemories(
            currentQuery = userInput,
            taskHint = taskHint,
            maxItems = 5
        )
        val recentSummaries = memoryEngine.getRecentConversationSummaries(limit = 1)
        val recentTurns = conversationSummarizer.getRecentTurns(limit = 3)

        val enrichedSystemPrompt = buildString {
            append(baseSystemPrompt.trim())
            if (relevantMemories.isNotEmpty()) {
                append("\n\n[KONTEKS MEMORY PENGGUNA YANG RELEVAN]:\n")
                relevantMemories.forEach { item ->
                    append("- (${item.type.displayName}) ${item.key}: ${item.value}\n")
                }
            }
            if (recentSummaries.isNotEmpty()) {
                append("\n[RINGKASAN PERCAKAPAN SEBELUMNYA]:\n")
                recentSummaries.forEach { sum ->
                    append("- ${sum.toFormattedSummaryText()}\n")
                }
            }
        }

        val messageList = mutableListOf<AIMessage>()
        recentTurns.forEach { turn ->
            messageList.add(AIMessage(role = "user", content = turn.userInput))
            messageList.add(AIMessage(role = "assistant", content = turn.assistantResponse))
        }
        messageList.add(AIMessage(role = "user", content = userInput))

        return BuiltAIContext(
            systemPromptWithContext = enrichedSystemPrompt,
            messages = messageList,
            relevantMemoriesUsed = relevantMemories,
            summariesUsed = recentSummaries
        )
    }
}
