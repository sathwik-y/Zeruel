package dev.sathwiky.zeruel.feature.mcp.tool

import kotlinx.serialization.json.JsonObject

/** Text result of a tool invocation; [isError] maps to the MCP tools/call isError flag. */
data class McpContent(val text: String, val isError: Boolean = false)

/** One MCP tool: advertises a JSON-schema and answers a tools/call. */
interface McpTool {
    val name: String
    val description: String
    val inputSchema: JsonObject
    suspend fun call(arguments: JsonObject): McpContent
}
