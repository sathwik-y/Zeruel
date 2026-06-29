package dev.sathwiky.zeruel.feature.mcp.tool

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject

/** MCP tool: a textual snapshot of the current screen. */
class ReadScreenTool(private val port: ScreenReaderPort) : McpTool {
    override val name = "read_screen"
    override val description = "Read a textual description of what is currently on the device screen."
    override val inputSchema: JsonObject = buildJsonObject {
        put("type", "object")
        putJsonObject("properties") { }
    }

    override suspend fun call(arguments: JsonObject): McpContent = McpContent(port.readScreen())
}
