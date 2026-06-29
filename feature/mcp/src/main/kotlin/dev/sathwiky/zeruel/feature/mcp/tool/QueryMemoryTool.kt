package dev.sathwiky.zeruel.feature.mcp.tool

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

/** MCP tool: semantic + keyword search over Zeruel's on-device memory. */
class QueryMemoryTool(private val port: MemoryQueryPort) : McpTool {
    override val name = "query_memory"
    override val description = "Search the user's on-device personal memory (SMS, etc.) by meaning and keywords."
    override val inputSchema: JsonObject = buildJsonObject {
        put("type", "object")
        putJsonObject("properties") {
            putJsonObject("query") { put("type", "string") }
            putJsonObject("limit") { put("type", "integer") }
        }
        putJsonArray("required") { add("query") }
    }

    override suspend fun call(arguments: JsonObject): McpContent {
        val query = arguments["query"]?.jsonPrimitive?.content
            ?: return McpContent("Missing required argument: query", isError = true)
        val limit = arguments["limit"]?.jsonPrimitive?.let { runCatching { it.int }.getOrNull() } ?: 5
        val hits = port.query(query, limit)
        if (hits.isEmpty()) return McpContent("No memory matched \"$query\".")
        val text = hits.joinToString("\n") {
            "[${it.source}] ${it.subject}: ${it.content} (score ${"%.2f".format(it.score)})"
        }
        return McpContent(text)
    }
}
