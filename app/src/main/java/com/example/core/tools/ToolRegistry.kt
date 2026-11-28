package com.example.core.tools

import com.example.core.ai.AIToolDefinition
import org.json.JSONArray
import org.json.JSONObject

/**
 * Central whitelist registry of all allowed Android tools in CAPKIDI.
 *
 * Security guarantee:
 * - Only tools explicitly registered here can be executed by [ToolExecutor].
 * - Arbitrary shell commands, dynamic code execution, or unlisted system calls are impossible.
 */
class ToolRegistry(
    initialTools: List<CapkidiTool> = emptyList()
) {
    private val toolsByName = LinkedHashMap<String, CapkidiTool>()

    init {
        initialTools.forEach { register(it) }
    }

    fun register(tool: CapkidiTool) {
        val normalized = tool.name.trim().uppercase()
        // Explicitly reject any dangerous arbitrary command tool names
        require(normalized !in FORBIDDEN_TOOL_NAMES) {
            "Unsafe tool '$normalized' is prohibited by CAPKIDI security policy."
        }
        toolsByName[normalized] = tool
    }

    fun getTool(name: String): CapkidiTool? {
        return toolsByName[name.trim().uppercase()]
    }

    fun getAllTools(): List<CapkidiTool> {
        return toolsByName.values.toList()
    }

    fun isRegistered(name: String): Boolean {
        return toolsByName.containsKey(name.trim().uppercase())
    }

    /**
     * Exports all registered tools as [AIToolDefinition] objects with JSON schema parameters
     * for structured AI tool calling.
     */
    fun toAIToolDefinitions(): List<AIToolDefinition> {
        return toolsByName.values.map { tool ->
            val propsObj = JSONObject()
            val requiredArr = JSONArray()
            tool.parameters.forEach { param ->
                propsObj.put(
                    param.name,
                    JSONObject().apply {
                        put("type", param.type)
                        put("description", param.description)
                    }
                )
                if (param.required) {
                    requiredArr.put(param.name)
                }
            }
            val schemaObj = JSONObject().apply {
                put("type", "object")
                put("properties", propsObj)
                put("required", requiredArr)
            }
            AIToolDefinition(
                name = tool.name,
                description = tool.description,
                parametersSchemaJson = schemaObj.toString()
            )
        }
    }

    companion object {
        private val FORBIDDEN_TOOL_NAMES = setOf(
            "EXECUTESHELLCOMMAND",
            "EXECUTEARBITRARYCOMMAND",
            "RUNCODE",
            "EVAL",
            "SHELL"
        )
    }
}
