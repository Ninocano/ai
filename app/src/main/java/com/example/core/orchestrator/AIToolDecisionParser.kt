package com.example.core.orchestrator

import com.example.core.tools.ToolCall
import com.example.core.tools.ToolRegistry
import org.json.JSONObject
import java.util.UUID

/**
 * Strict JSON Schema prompt builder and parser for AI Structured Tool Calling.
 *
 * Ensures that even if an OpenRouter or Custom API model does not use native vendor-specific
 * function-calling headers, it outputs a deterministic JSON object:
 * ```json
 * {
 *   "type": "tool_call",
 *   "intent": "ACTION",
 *   "tool": "CREATE_ALARM",
 *   "arguments": {
 *     "hour": 6,
 *     "minute": 0
 *   }
 * }
 * ```
 * or for pure conversation:
 * ```json
 * {
 *   "type": "chat",
 *   "intent": "CHAT",
 *   "reply": "Halo! Ada yang bisa Capkidi bantu?"
 * }
 * ```
 */
object AIToolDecisionParser {

    fun buildDecisionSystemPrompt(toolRegistry: ToolRegistry): String {
        val toolsCatalog = toolRegistry.getAllTools().joinToString("\n") { tool ->
            val paramsDesc = if (tool.parameters.isEmpty()) {
                "{}"
            } else {
                tool.parameters.joinToString(", ", prefix = "{", postfix = "}") { p ->
                    "\"${p.name}\": \"${p.type} (${if (p.required) "required" else "optional"} - ${p.description})\""
                }
            }
            "- ${tool.name}: ${tool.description} | arguments: $paramsDesc"
        }

        return """
            You are the Master Orchestrator of CAPKIDI, a personal Android AI assistant.
            Analyze the user's message and respond ONLY with a valid JSON object (no markdown fences, no extra prose).

            If the user wants to perform a device action or tool call, output:
            {
              "type": "tool_call",
              "intent": "ACTION",
              "tool": "<TOOL_NAME>",
              "arguments": { ... }
            }

            If the user is asking a general question or chatting without needing a device tool, output:
            {
              "type": "chat",
              "intent": "CHAT",
              "reply": "<Helpful Indonesian reply>"
            }

            Allowed intent values: CHAT, QUESTION, ACTION, SEARCH, VISION, NOTIFICATION, MEDIA, MEMORY.
            Registered tools:
            $toolsCatalog
        """.trimIndent()
    }

    /**
     * Parses the AI model's response text into an [IntentRoutingDecision].
     * Extracts the JSON object safely even if the model wrapped it in markdown ```json fences.
     */
    fun parseDecisionResponse(
        rawAiText: String,
        fallbackCategory: UserIntentCategory,
        providerName: String?,
        modelName: String?
    ): IntentRoutingDecision {
        val cleanedJson = extractJsonObjectString(rawAiText)
        if (cleanedJson != null) {
            try {
                val json = JSONObject(cleanedJson)
                val type = json.optString("type", "").lowercase()
                val intentStr = json.optString("intent", fallbackCategory.name).uppercase()
                val parsedIntent = UserIntentCategory.entries.firstOrNull { it.name == intentStr }
                    ?: fallbackCategory

                val toolName = json.optString("tool", "").trim().uppercase()
                if ((type == "tool_call" || toolName.isNotEmpty()) && toolName.isNotEmpty()) {
                    val argsObj = json.optJSONObject("arguments") ?: JSONObject()
                    val argsMap = mutableMapOf<String, Any?>()
                    val keys = argsObj.keys()
                    while (keys.hasNext()) {
                        val key = keys.next()
                        argsMap[key] = argsObj.opt(key)
                    }

                    return IntentRoutingDecision(
                        intentCategory = parsedIntent,
                        isDirectCommand = false,
                        toolCall = ToolCall(
                            id = "ai_${UUID.randomUUID().toString().take(8)}",
                            toolName = toolName,
                            arguments = argsMap
                        ),
                        routerSource = "AIEngine (Structured JSON Tool Call)",
                        aiProviderUsed = providerName,
                        aiModelUsed = modelName
                    )
                }

                val reply = json.optString("reply", "").ifBlank {
                    json.optString("response", rawAiText)
                }
                return IntentRoutingDecision(
                    intentCategory = parsedIntent,
                    isDirectCommand = false,
                    toolCall = null,
                    directChatReply = reply.trim(),
                    routerSource = "AIEngine (Structured JSON Chat)",
                    aiProviderUsed = providerName,
                    aiModelUsed = modelName
                )
            } catch (_: Exception) {
                // Fall through to plain chat fallback
            }
        }

        return IntentRoutingDecision(
            intentCategory = fallbackCategory,
            isDirectCommand = false,
            toolCall = null,
            directChatReply = rawAiText.trim(),
            routerSource = "AIEngine (Direct Reply)",
            aiProviderUsed = providerName,
            aiModelUsed = modelName
        )
    }

    private fun extractJsonObjectString(raw: String): String? {
        val start = raw.indexOf('{')
        val end = raw.lastIndexOf('}')
        if (start >= 0 && end > start) {
            return raw.substring(start, end + 1)
        }
        return null
    }
}
