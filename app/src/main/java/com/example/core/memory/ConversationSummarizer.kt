package com.example.core.memory

import com.example.core.ai.AICategory
import com.example.core.ai.AIEngine
import com.example.core.ai.AIMessage
import com.example.core.ai.AIRequest
import com.example.core.ai.AIResult

/**
 * Summarizes multi-turn conversations into a compact [ConversationSummary] stored in Room
 * so CAPKIDI does not retain unbounded raw conversation history (STEP 6).
 */
class ConversationSummarizer(
    private val memoryEngine: MemoryEngine,
    private val aiEngine: AIEngine? = null
) {
    private val recentTurns = mutableListOf<ConversationTurn>()

    companion object {
        const val AUTO_SUMMARY_TURN_THRESHOLD = 6
    }

    fun getRecentTurns(limit: Int = 4): List<ConversationTurn> {
        synchronized(recentTurns) {
            return recentTurns.takeLast(limit)
        }
    }

    fun clearRecentTurns() {
        synchronized(recentTurns) {
            recentTurns.clear()
        }
    }

    suspend fun recordTurnAndSummarizeIfNeeded(
        userInput: String,
        assistantResponse: String
    ): ConversationSummary? {
        if (userInput.isBlank() || assistantResponse.isBlank()) return null
        val snapshot: List<ConversationTurn>
        synchronized(recentTurns) {
            recentTurns.add(
                ConversationTurn(
                    userInput = userInput.trim(),
                    assistantResponse = assistantResponse.trim()
                )
            )
            if (recentTurns.size < AUTO_SUMMARY_TURN_THRESHOLD) {
                return null
            }
            snapshot = recentTurns.toList()
            recentTurns.clear()
        }
        return summarizeTurns(snapshot)
    }

    suspend fun summarizeTurns(turns: List<ConversationTurn>): ConversationSummary? {
        if (turns.isEmpty()) return null
        if (!memoryEngine.memoryEnabled.value) return null

        val firstTopic = turns.first().userInput.take(60)
        val transcript = turns.joinToString("\n") { turn ->
            "User: ${turn.userInput}\nCapkidi: ${turn.assistantResponse}"
        }

        val engine = aiEngine
        val summary = if (engine != null) {
            val prompt = """
                Ringkas percakapan berikut menjadi 4 bagian singkat dalam Bahasa Indonesia:
                1. Topik utama
                2. Keputusan penting
                3. Task yang belum selesai
                4. Konteks relevan
                
                Percakapan:
                $transcript
            """.trimIndent()
            val request = AIRequest(
                category = AICategory.SUMMARY,
                messages = listOf(AIMessage(role = "user", content = prompt)),
                temperature = 0.2,
                maxTokens = 220
            )
            when (val res = engine.execute(request)) {
                is AIResult.Success -> ConversationSummary(
                    topic = firstTopic,
                    importantDecisions = "Dirangkum oleh AI (${res.response.model})",
                    unresolvedTasks = "",
                    relevantContext = res.response.text.trim(),
                    turnCount = turns.size
                )
                is AIResult.Failure -> buildLocalFallbackSummary(turns, firstTopic)
            }
        } else {
            buildLocalFallbackSummary(turns, firstTopic)
        }

        memoryEngine.saveConversationSummary(summary)
        return summary
    }

    private fun buildLocalFallbackSummary(
        turns: List<ConversationTurn>,
        topic: String
    ): ConversationSummary {
        val lastTurn = turns.last()
        return ConversationSummary(
            topic = topic,
            importantDecisions = "Interaksi terdiri dari ${turns.size} giliran percakapan.",
            unresolvedTasks = "",
            relevantContext = "Pertanyaan terakhir: '${lastTurn.userInput.take(80)}' -> '${lastTurn.assistantResponse.take(100)}'",
            turnCount = turns.size
        )
    }
}
