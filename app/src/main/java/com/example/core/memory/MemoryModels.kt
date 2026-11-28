package com.example.core.memory

import java.util.UUID

/**
 * Supported Local Memory types in CAPKIDI (STEP 6).
 */
enum class MemoryType(val displayName: String) {
    USER_PREFERENCE("User Preference"),
    USER_FACT("User Fact"),
    IMPORTANT_CONTEXT("Important Context"),
    TASK("Task"),
    CONVERSATION_SUMMARY("Conversation Summary")
}

/**
 * Core on-device memory model stored in Room Database (STEP 6).
 *
 * Privacy guarantee:
 * - Strictly local on device (never uploaded as a database to any cloud/VPS).
 * - Never stores passwords, API keys, authentication tokens, or sensitive credentials.
 */
data class MemoryItem(
    val id: String = "mem_${UUID.randomUUID().toString().take(8)}",
    val type: MemoryType,
    val key: String,
    val value: String,
    val importance: Int = 5, // 1..10 scale
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val source: String = "user_conversation",
    val expiresAt: Long? = null
) {
    fun isExpired(nowMs: Long = System.currentTimeMillis()): Boolean {
        return expiresAt != null && expiresAt <= nowMs
    }
}

/**
 * Structured summary of a multi-turn conversation produced by [ConversationSummarizer]
 * using `AICategory.SUMMARY` and stored locally.
 */
data class ConversationSummary(
    val id: String = "sum_${UUID.randomUUID().toString().take(8)}",
    val topic: String,
    val importantDecisions: String,
    val unresolvedTasks: String,
    val relevantContext: String,
    val turnCount: Int = 1,
    val createdAt: Long = System.currentTimeMillis()
) {
    fun toFormattedSummaryText(): String {
        return buildString {
            append("Topik: $topic")
            if (importantDecisions.isNotBlank()) append(" | Keputusan: $importantDecisions")
            if (unresolvedTasks.isNotBlank()) append(" | Task: $unresolvedTasks")
            if (relevantContext.isNotBlank()) append(" | Konteks: $relevantContext")
        }
    }
}

/**
 * Single conversation turn buffered for context building & periodic summarization.
 */
data class ConversationTurn(
    val userInput: String,
    val assistantResponse: String,
    val timestampMs: Long = System.currentTimeMillis()
)
