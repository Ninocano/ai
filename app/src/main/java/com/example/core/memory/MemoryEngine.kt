package com.example.core.memory

import com.example.core.tools.ToolErrorType
import com.example.data.local.ConversationSummaryEntity
import com.example.data.local.MemoryDao
import com.example.data.local.MemoryEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map

data class MemoryOperationOutcome(
    val success: Boolean,
    val item: MemoryItem? = null,
    val items: List<MemoryItem> = emptyList(),
    val userMessage: String,
    val errorType: ToolErrorType? = null
)

/**
 * Core Local Memory Engine for CAPKIDI (STEP 6).
 *
 * Responsibilities:
 * - save
 * - retrieve
 * - update
 * - delete
 * - search
 * - summarize
 * - expire
 *
 * Security & Privacy Rules:
 * - If [isMemoryEnabled] is `false`, refuses to create/save new memories (`ToolErrorType.MEMORY_DISABLED`),
 *   while preserving existing memories until [clearAllMemories] is called.
 * - Rejects saving API keys, passwords, authentication tokens, or private credentials.
 * - Filters out expired memories automatically on read/search.
 */
class MemoryEngine(
    private val memoryDao: MemoryDao
) {
    private val _memoryEnabled = MutableStateFlow(true)
    val memoryEnabled: StateFlow<Boolean> = _memoryEnabled.asStateFlow()

    private val _allowMemoryContext = MutableStateFlow(true)
    val allowMemoryContext: StateFlow<Boolean> = _allowMemoryContext.asStateFlow()

    val allMemoriesFlow: Flow<List<MemoryItem>> = memoryDao.observeAllMemories()
        .map { list ->
            val now = System.currentTimeMillis()
            list.map { it.toDomain() }.filterNot { it.isExpired(now) }
        }

    fun observeActiveMemories(): Flow<List<MemoryItem>> = allMemoriesFlow

    fun observeRecentSummaries(limit: Int = 5): Flow<List<ConversationSummary>> =
        allMemoriesFlow.map { items ->
            items.filter { it.type == MemoryType.CONVERSATION_SUMMARY }
                .take(limit)
                .map { item ->
                    ConversationSummary(
                        id = item.id,
                        topic = item.key,
                        importantDecisions = "",
                        unresolvedTasks = "",
                        relevantContext = item.value,
                        turnCount = 1,
                        createdAt = item.updatedAt
                    )
                }
        }

    fun isMemoryEnabled(): Boolean = _memoryEnabled.value

    fun setMemoryEnabled(enabled: Boolean) {
        _memoryEnabled.value = enabled
    }

    fun setAllowMemoryContext(allowed: Boolean) {
        _allowMemoryContext.value = allowed
    }

    suspend fun save(
        type: MemoryType,
        key: String,
        value: String,
        importance: Int = 6,
        source: String = "user",
        expiresAt: Long? = null
    ): MemoryOperationOutcome {
        if (!_memoryEnabled.value) {
            return MemoryOperationOutcome(
                success = false,
                userMessage = "Fitur Memory sedang OFF. Memory baru tidak disimpan.",
                errorType = ToolErrorType.MEMORY_DISABLED
            )
        }

        val cleanKey = key.trim()
        val cleanValue = value.trim()
        if (cleanKey.isEmpty() || cleanValue.isEmpty()) {
            return MemoryOperationOutcome(
                success = false,
                userMessage = "Key atau isi memory tidak boleh kosong.",
                errorType = ToolErrorType.INVALID_ARGUMENT
            )
        }

        if (containsSensitiveCredentials("$cleanKey $cleanValue")) {
            return MemoryOperationOutcome(
                success = false,
                userMessage = "Demi keamanan, Capkidi tidak menyimpan password, API key, atau kredensial sensitif ke Memory.",
                errorType = ToolErrorType.INVALID_ARGUMENT
            )
        }

        return try {
            val now = System.currentTimeMillis()
            val existing = memoryDao.getMemoryByKey(cleanKey)?.toDomain()
            val item = if (existing != null) {
                existing.copy(
                    type = type,
                    key = cleanKey,
                    value = cleanValue,
                    importance = importance.coerceIn(1, 10),
                    updatedAt = now,
                    source = source,
                    expiresAt = expiresAt
                )
            } else {
                MemoryItem(
                    type = type,
                    key = cleanKey,
                    value = cleanValue,
                    importance = importance.coerceIn(1, 10),
                    createdAt = now,
                    updatedAt = now,
                    source = source,
                    expiresAt = expiresAt
                )
            }

            memoryDao.upsertMemory(MemoryEntity.fromDomain(item))
            MemoryOperationOutcome(
                success = true,
                item = item,
                items = listOf(item),
                userMessage = "Siap, sudah gue simpan ke Memory (${type.displayName}): ${item.value}"
            )
        } catch (e: Exception) {
            MemoryOperationOutcome(
                success = false,
                userMessage = "Gagal menyimpan memory ke database lokal: ${e.message ?: "kesalahan database"}",
                errorType = ToolErrorType.DATABASE_ERROR
            )
        }
    }

    suspend fun update(
        id: String,
        newKey: String,
        newValue: String,
        newType: MemoryType? = null,
        newImportance: Int? = null
    ): MemoryOperationOutcome {
        val cleanKey = newKey.trim()
        val cleanValue = newValue.trim()
        if (cleanKey.isEmpty() || cleanValue.isEmpty()) {
            return MemoryOperationOutcome(
                success = false,
                userMessage = "Key dan nilai memory tidak boleh kosong.",
                errorType = ToolErrorType.INVALID_ARGUMENT
            )
        }

        if (containsSensitiveCredentials("$cleanKey $cleanValue")) {
            return MemoryOperationOutcome(
                success = false,
                userMessage = "Demi keamanan, kredensial atau API key tidak boleh disimpan di Memory.",
                errorType = ToolErrorType.INVALID_ARGUMENT
            )
        }

        return try {
            val existingEntity = memoryDao.getMemoryById(id) ?: memoryDao.getMemoryByKey(cleanKey)
            if (existingEntity == null) {
                if (!_memoryEnabled.value) {
                    return MemoryOperationOutcome(
                        success = false,
                        userMessage = "Memory tidak ditemukan dan fitur Memory sedang OFF.",
                        errorType = ToolErrorType.MEMORY_DISABLED
                    )
                }
                return save(
                    type = newType ?: MemoryType.USER_FACT,
                    key = cleanKey,
                    value = cleanValue,
                    importance = newImportance ?: 6,
                    source = "manual_update"
                )
            }

            val existing = existingEntity.toDomain()
            val updated = existing.copy(
                type = newType ?: existing.type,
                key = cleanKey,
                value = cleanValue,
                importance = (newImportance ?: existing.importance).coerceIn(1, 10),
                updatedAt = System.currentTimeMillis()
            )
            memoryDao.upsertMemory(MemoryEntity.fromDomain(updated))
            MemoryOperationOutcome(
                success = true,
                item = updated,
                items = listOf(updated),
                userMessage = "Memory '${updated.key}' berhasil diperbarui menjadi: ${updated.value}"
            )
        } catch (e: Exception) {
            MemoryOperationOutcome(
                success = false,
                userMessage = "Gagal memperbarui memory: ${e.message ?: "kesalahan database"}",
                errorType = ToolErrorType.DATABASE_ERROR
            )
        }
    }

    suspend fun retrieveAllActive(nowMs: Long = System.currentTimeMillis()): List<MemoryItem> {
        return try {
            memoryDao.deleteExpiredMemories(nowMs)
            memoryDao.getAllMemories()
                .map { it.toDomain() }
                .filterNot { it.isExpired(nowMs) }
                .filterNot { containsSensitiveCredentials("${it.key} ${it.value}") }
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun retrieveByKey(key: String, nowMs: Long = System.currentTimeMillis()): MemoryItem? {
        return try {
            val item = memoryDao.getMemoryByKey(key.trim())?.toDomain() ?: return null
            if (item.isExpired(nowMs) || containsSensitiveCredentials("${item.key} ${item.value}")) {
                null
            } else {
                item
            }
        } catch (_: Exception) {
            null
        }
    }

    suspend fun delete(id: String): MemoryOperationOutcome {
        return try {
            memoryDao.deleteMemoryById(id)
            MemoryOperationOutcome(
                success = true,
                userMessage = "Memory berhasil dihapus."
            )
        } catch (e: Exception) {
            MemoryOperationOutcome(
                success = false,
                userMessage = "Gagal menghapus memory: ${e.message ?: "kesalahan database"}",
                errorType = ToolErrorType.DATABASE_ERROR
            )
        }
    }

    suspend fun expireOldMemories(nowMs: Long = System.currentTimeMillis()) {
        runCatching {
            memoryDao.deleteExpiredMemories(nowMs)
        }
    }

    suspend fun saveConversationSummary(summary: ConversationSummary): MemoryOperationOutcome {
        if (!_memoryEnabled.value) {
            return MemoryOperationOutcome(
                success = false,
                userMessage = "Memory sedang OFF; ringkasan percakapan tidak disimpan.",
                errorType = ToolErrorType.MEMORY_DISABLED
            )
        }
        return try {
            memoryDao.insertConversationSummary(ConversationSummaryEntity.fromDomain(summary))
            save(
                type = MemoryType.CONVERSATION_SUMMARY,
                key = "summary_${summary.topic.lowercase().replace(Regex("[^a-z0-9]+"), "_").take(24)}",
                value = summary.toFormattedSummaryText(),
                importance = 5,
                source = "conversation_summarizer"
            )
        } catch (e: Exception) {
            MemoryOperationOutcome(
                success = false,
                userMessage = "Gagal menyimpan ringkasan percakapan: ${e.message}",
                errorType = ToolErrorType.DATABASE_ERROR
            )
        }
    }

    suspend fun getRecentConversationSummaries(limit: Int = 2): List<ConversationSummary> {
        return try {
            memoryDao.getLatestConversationSummaries(limit).map { it.toDomain() }
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun clearAllMemories(): MemoryOperationOutcome {
        return try {
            memoryDao.clearAllMemories()
            memoryDao.clearAllConversationSummaries()
            MemoryOperationOutcome(
                success = true,
                userMessage = "Seluruh memory lokal telah dihapus."
            )
        } catch (e: Exception) {
            MemoryOperationOutcome(
                success = false,
                userMessage = "Gagal menghapus seluruh memory: ${e.message}",
                errorType = ToolErrorType.DATABASE_ERROR
            )
        }
    }

    companion object {
        private val SENSITIVE_PATTERNS = listOf(
            Regex("\\bsk-or-v1-[A-Za-z0-9_-]{8,}\\b", RegexOption.IGNORE_CASE),
            Regex("\\bsk-[A-Za-z0-9]{12,}\\b"),
            Regex("\\bAIza[0-9A-Za-z_-]{15,}\\b"),
            Regex("\\b(password|passwd|kata sandi|pin atm|cvv|api[_ -]?key|secret[_ -]?key|access[_ -]?token|bearer\\s+[A-Za-z0-9._-]+)\\b", RegexOption.IGNORE_CASE)
        )

        fun containsSensitiveCredentials(text: String): Boolean {
            return SENSITIVE_PATTERNS.any { it.containsMatchIn(text) }
        }
    }
}
