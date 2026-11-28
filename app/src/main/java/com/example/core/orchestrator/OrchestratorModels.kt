package com.example.core.orchestrator

import com.example.core.memory.MemoryItem
import com.example.core.realtime.WebSourceCitation
import com.example.core.tools.ToolCall
import com.example.core.tools.ToolResult

/**
 * High-level intent categories recognized by [MasterOrchestrator] (STEPS 3–6).
 */
enum class UserIntentCategory(val displayName: String) {
    CHAT("Chat"),
    QUESTION("Question"),
    ACTION("Action"),
    SEARCH("Search"),
    NEWS("News"),
    WEATHER("Weather"),
    RESEARCH("Research"),
    VISION("Vision"),
    NOTIFICATION("Notification"),
    MEDIA("Media"),
    MEMORY("Memory"),
    MEMORY_QUERY("Memory Query"),
    MEMORY_SAVE("Memory Save"),
    MEMORY_UPDATE("Memory Update")
}

/**
 * Decision produced by either [DirectCommandRouter] or the AI Decision Model.
 */
data class IntentRoutingDecision(
    val intentCategory: UserIntentCategory,
    val isDirectCommand: Boolean,
    val toolCall: ToolCall? = null,
    val directChatReply: String? = null,
    val routerSource: String = "DirectCommandRouter",
    val aiProviderUsed: String? = null,
    val aiModelUsed: String? = null,
    val isRealTimeQuery: Boolean = false
)

/**
 * Complete end-to-end execution report produced by [MasterOrchestrator].
 */
data class OrchestratorExecutionReport(
    val userInput: String,
    val intentCategory: UserIntentCategory,
    val routedViaDirectCommand: Boolean,
    val routerSource: String,
    val toolCall: ToolCall? = null,
    val toolResult: ToolResult? = null,
    val finalResponse: String,
    val aiProviderUsed: String? = null,
    val aiModelUsed: String? = null,
    val totalLatencyMs: Long = 0L,
    val sources: List<WebSourceCitation> = emptyList(),
    val memoriesUsed: List<MemoryItem> = emptyList(),
    val extractedMemory: MemoryItem? = null
)
