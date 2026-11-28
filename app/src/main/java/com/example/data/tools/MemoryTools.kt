package com.example.data.tools

import com.example.core.memory.MemoryEngine
import com.example.core.memory.MemoryExtractor
import com.example.core.memory.MemorySearch
import com.example.core.memory.MemoryType
import com.example.core.tools.CapkidiPermission
import com.example.core.tools.CapkidiTool
import com.example.core.tools.ToolErrorType
import com.example.core.tools.ToolParameterSpec
import com.example.core.tools.ToolResult

/**
 * Active Step 6 `MEMORY_SAVE` tool.
 * Respects Memory ON/OFF setting: if OFF, refuses to save and returns `ToolErrorType.MEMORY_DISABLED`.
 */
class MemorySaveTool(
    private val memoryEngine: MemoryEngine,
    private val memoryExtractor: MemoryExtractor
) : CapkidiTool {
    override val name: String = "MEMORY_SAVE"
    override val description: String =
        "Menyimpan preferensi user, fakta penting, konteks, atau task ke Local Memory di perangkat (Room Database)."
    override val requiredPermissions: Set<CapkidiPermission> = emptySet()
    override val parameters: List<ToolParameterSpec> = listOf(
        ToolParameterSpec("content", "string", required = false, description = "Pernyataan yang ingin disimpan"),
        ToolParameterSpec("type", "string", required = false, description = "Tipe memory (USER_PREFERENCE, USER_FACT, IMPORTANT_CONTEXT, TASK)"),
        ToolParameterSpec("key", "string", required = false, description = "Kunci identifikasi memory"),
        ToolParameterSpec("value", "string", required = false, description = "Nilai memory")
    )

    override suspend fun execute(arguments: Map<String, Any?>): ToolResult {
        if (!memoryEngine.memoryEnabled.value) {
            return ToolResult(
                success = false,
                toolName = name,
                userMessage = "Fitur Memory sedang OFF. Memory baru tidak disimpan.",
                error = ToolErrorType.MEMORY_DISABLED
            )
        }

        val rawContent = arguments["content"]?.toString()?.trim().orEmpty()
        val explicitKey = arguments["key"]?.toString()?.trim().orEmpty()
        val explicitValue = arguments["value"]?.toString()?.trim().orEmpty()
        val explicitTypeStr = arguments["type"]?.toString()?.trim().orEmpty()

        val candidate = if (rawContent.isNotEmpty()) {
            memoryExtractor.extractCandidate("Simpan bahwa $rawContent")
        } else {
            null
        }

        val resolvedType = MemoryType.entries.firstOrNull {
            it.name.equals(explicitTypeStr, ignoreCase = true)
        } ?: candidate?.type ?: if (rawContent.contains("suka", ignoreCase = true)) {
            MemoryType.USER_PREFERENCE
        } else {
            MemoryType.USER_FACT
        }

        val resolvedKey = explicitKey.ifEmpty {
            candidate?.key ?: "mem_${rawContent.lowercase().replace(Regex("[^a-z0-9]+"), "_").take(20)}"
        }
        val resolvedValue = explicitValue.ifEmpty {
            candidate?.value ?: rawContent
        }

        val outcome = memoryEngine.save(
            type = resolvedType,
            key = resolvedKey,
            value = resolvedValue,
            importance = candidate?.importance ?: 8,
            source = "memory_save_tool",
            expiresAt = candidate?.expiresAt
        )

        return if (outcome.success && outcome.item != null) {
            val saved = outcome.item
            ToolResult(
                success = true,
                toolName = name,
                data = mapOf(
                    "id" to saved.id,
                    "type" to saved.type.name,
                    "key" to saved.key,
                    "value" to saved.value
                ),
                userMessage = outcome.userMessage
            )
        } else {
            ToolResult(
                success = false,
                toolName = name,
                userMessage = outcome.userMessage,
                error = outcome.errorType ?: ToolErrorType.DATABASE_ERROR
            )
        }
    }
}

/**
 * Active Step 6 `MEMORY_QUERY` tool backed by [MemorySearch].
 */
class MemoryQueryTool(
    private val memorySearch: MemorySearch
) : CapkidiTool {
    override val name: String = "MEMORY_QUERY"
    override val description: String =
        "Mencari dan mengambil informasi yang diingat Capkidi tentang user dari Local Memory."
    override val requiredPermissions: Set<CapkidiPermission> = emptySet()
    override val parameters: List<ToolParameterSpec> = listOf(
        ToolParameterSpec("query", "string", required = false, description = "Kata kunci pencarian memory")
    )

    override suspend fun execute(arguments: Map<String, Any?>): ToolResult {
        val query = arguments["query"]?.toString()?.trim().orEmpty()
        val outcome = memorySearch.search(query = query)

        return if (outcome.success) {
            ToolResult(
                success = true,
                toolName = name,
                data = mapOf(
                    "count" to outcome.items.size,
                    "memories" to outcome.items.map {
                        mapOf(
                            "id" to it.id,
                            "type" to it.type.name,
                            "key" to it.key,
                            "value" to it.value
                        )
                    }
                ),
                userMessage = outcome.userMessage
            )
        } else {
            ToolResult(
                success = false,
                toolName = name,
                data = mapOf("count" to 0),
                userMessage = outcome.userMessage,
                error = outcome.errorType ?: ToolErrorType.MEMORY_NOT_FOUND
            )
        }
    }
}

/**
 * Active Step 6 `MEMORY_UPDATE` tool.
 */
class MemoryUpdateTool(
    private val memoryEngine: MemoryEngine
) : CapkidiTool {
    override val name: String = "MEMORY_UPDATE"
    override val description: String =
        "Memperbarui item memory yang sudah ada di Local Memory."
    override val requiredPermissions: Set<CapkidiPermission> = emptySet()
    override val parameters: List<ToolParameterSpec> = listOf(
        ToolParameterSpec("id", "string", required = false, description = "ID memory"),
        ToolParameterSpec("key", "string", required = true, description = "Key memory yang ingin diperbarui"),
        ToolParameterSpec("value", "string", required = true, description = "Nilai baru memory"),
        ToolParameterSpec("type", "string", required = false, description = "Tipe memory opsional")
    )

    override suspend fun execute(arguments: Map<String, Any?>): ToolResult {
        val id = arguments["id"]?.toString()?.trim().orEmpty()
        val key = arguments["key"]?.toString()?.trim().orEmpty()
        val value = arguments["value"]?.toString()?.trim().orEmpty()
        val typeStr = arguments["type"]?.toString()?.trim().orEmpty()
        val resolvedType = MemoryType.entries.firstOrNull { it.name.equals(typeStr, ignoreCase = true) }

        val outcome = memoryEngine.update(
            id = id.ifEmpty { key },
            newKey = key,
            newValue = value,
            newType = resolvedType
        )
        return if (outcome.success) {
            ToolResult(
                success = true,
                toolName = name,
                data = mapOf(
                    "key" to key,
                    "value" to value
                ),
                userMessage = outcome.userMessage
            )
        } else {
            ToolResult(
                success = false,
                toolName = name,
                userMessage = outcome.userMessage,
                error = outcome.errorType ?: ToolErrorType.DATABASE_ERROR
            )
        }
    }
}
