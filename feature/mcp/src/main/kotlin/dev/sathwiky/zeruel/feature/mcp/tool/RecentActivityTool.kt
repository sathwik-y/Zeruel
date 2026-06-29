package dev.sathwiky.zeruel.feature.mcp.tool

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject

/** MCP tool: recent ledgered interactions. */
class RecentActivityTool(private val port: ActivityPort) : McpTool {
    override val name = "recent_activity"
    override val description = "Show Zeruel's most recent actions from the tamper-evident trust ledger."
    override val inputSchema: JsonObject = buildJsonObject {
        put("type", "object")
        putJsonObject("properties") {
            putJsonObject("limit") { put("type", "integer") }
        }
    }

    override suspend fun call(arguments: JsonObject): McpContent {
        val limit = arguments["limit"]?.jsonPrimitive?.let { runCatching { it.int }.getOrNull() } ?: 10
        val items = port.recent(limit)
        if (items.isEmpty()) return McpContent("No recent activity.")
        return McpContent(items.joinToString("\n") { "${it.timestampIso} — ${it.intent} [${it.outcome}]" })
    }
}
