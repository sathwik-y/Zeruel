package dev.sathwiky.zeruel.feature.mcp.tool

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

/**
 * MCP tool: execute a skill action. `skill` and `action` are required; all other string arguments
 * are forwarded as params. Execution still passes through Zeruel's trust ladder (may require user OK).
 */
class ExecuteSkillTool(private val port: SkillExecutionPort) : McpTool {
    override val name = "execute_skill"
    override val description = "Execute an app action via Zeruel (subject to the on-device trust ladder)."
    override val inputSchema: JsonObject = buildJsonObject {
        put("type", "object")
        putJsonObject("properties") {
            putJsonObject("skill") { put("type", "string") }
            putJsonObject("action") { put("type", "string") }
        }
        putJsonArray("required") {
            add("skill")
            add("action")
        }
    }

    override suspend fun call(arguments: JsonObject): McpContent {
        val skill = arguments["skill"]?.jsonPrimitive?.content
            ?: return McpContent("Missing required argument: skill", isError = true)
        val action = arguments["action"]?.jsonPrimitive?.content
            ?: return McpContent("Missing required argument: action", isError = true)
        val params = arguments
            .filterKeys { it != "skill" && it != "action" }
            .mapValues { it.value.jsonPrimitive.content }
        val result = port.execute(skill, action, params)
        val error = result.status.equals("failed", ignoreCase = true)
        return McpContent("${result.status}: ${result.detail}", isError = error)
    }
}
