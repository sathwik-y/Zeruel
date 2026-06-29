package dev.sathwiky.zeruel.feature.mcp.server

import dev.sathwiky.zeruel.core.common.ZeruelJson
import dev.sathwiky.zeruel.feature.mcp.protocol.JSONRPC_METHOD_NOT_FOUND
import dev.sathwiky.zeruel.feature.mcp.protocol.JsonRpcRequest
import dev.sathwiky.zeruel.feature.mcp.protocol.JsonRpcResponse
import dev.sathwiky.zeruel.feature.mcp.protocol.MCP_PROTOCOL_VERSION
import dev.sathwiky.zeruel.feature.mcp.protocol.MCP_SERVER_NAME
import dev.sathwiky.zeruel.feature.mcp.protocol.MCP_SERVER_VERSION
import dev.sathwiky.zeruel.feature.mcp.protocol.McpCodec
import dev.sathwiky.zeruel.feature.mcp.protocol.McpToolDef
import dev.sathwiky.zeruel.feature.mcp.tool.McpAuditPort
import dev.sathwiky.zeruel.feature.mcp.tool.McpContent
import dev.sathwiky.zeruel.feature.mcp.tool.McpTool
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

/** Routes JSON-RPC MCP methods to tools, advertises capabilities, and ledgers every tools/call. */
class McpDispatcher(
    private val tools: List<McpTool>,
    private val audit: McpAuditPort,
) {
    suspend fun handle(request: JsonRpcRequest, clientName: String): JsonRpcResponse = when (request.method) {
        "initialize" -> McpCodec.success(request.id, initializeResult())
        "ping" -> McpCodec.success(request.id, buildJsonObject { })
        "tools/list" -> McpCodec.success(request.id, toolsListResult())
        "tools/call" -> toolsCall(request, clientName)
        else -> McpCodec.failure(request.id, JSONRPC_METHOD_NOT_FOUND, "Method not found: ${request.method}")
    }

    private fun initializeResult(): JsonObject = buildJsonObject {
        put("protocolVersion", MCP_PROTOCOL_VERSION)
        putJsonObjectCompat("serverInfo") {
            put("name", MCP_SERVER_NAME)
            put("version", MCP_SERVER_VERSION)
        }
        putJsonObjectCompat("capabilities") {
            putJsonObjectCompat("tools") { }
        }
    }

    private fun toolsListResult(): JsonObject = buildJsonObject {
        put(
            "tools",
            buildJsonArray {
                tools.forEach { t ->
                    add(ZeruelJson.encodeToJsonElement(McpToolDef(t.name, t.description, t.inputSchema)))
                }
            },
        )
    }

    private suspend fun toolsCall(request: JsonRpcRequest, clientName: String): JsonRpcResponse {
        val params = request.params
        val toolName = params?.get("name")?.jsonPrimitive?.content
        val arguments = params?.get("arguments")?.jsonObject ?: buildJsonObject { }
        val tool = tools.firstOrNull { it.name == toolName }
        val content = if (tool == null) {
            McpContent("Unknown tool: $toolName", isError = true)
        } else {
            runCatching { tool.call(arguments) }
                .getOrElse { McpContent("Tool failed: ${it.message}", isError = true) }
        }
        audit.recordToolCall(
            clientName = clientName,
            tool = toolName ?: "(none)",
            argumentsJson = ZeruelJson.encodeToString(arguments),
            outcome = if (content.isError) "FAILED" else "COMPLETED",
        )
        return McpCodec.success(request.id, callResult(content))
    }

    private fun callResult(content: McpContent): JsonObject = buildJsonObject {
        put(
            "content",
            JsonArray(
                listOf(
                    buildJsonObject {
                        put("type", "text")
                        put("text", content.text)
                    },
                ),
            ),
        )
        put("isError", content.isError)
    }
}

/** Local helper so we don't depend on the `putJsonObject` extension's exact import path. */
private inline fun kotlinx.serialization.json.JsonObjectBuilder.putJsonObjectCompat(
    key: String,
    build: kotlinx.serialization.json.JsonObjectBuilder.() -> Unit,
) {
    put(key, buildJsonObject(build))
}
