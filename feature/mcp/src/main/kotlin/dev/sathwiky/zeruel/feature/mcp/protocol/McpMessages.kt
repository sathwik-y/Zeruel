package dev.sathwiky.zeruel.feature.mcp.protocol

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

/** A tool advertised by tools/list. */
@Serializable
data class McpToolDef(
    val name: String,
    val description: String,
    val inputSchema: JsonObject,
)

/** One content item in a tools/call result. */
@Serializable
data class McpContentItem(val type: String = "text", val text: String)

const val MCP_PROTOCOL_VERSION = "2024-11-05"
const val MCP_SERVER_NAME = "zeruel"
const val MCP_SERVER_VERSION = "0.1.0"

const val JSONRPC_METHOD_NOT_FOUND = -32601
const val JSONRPC_INVALID_PARAMS = -32602
const val JSONRPC_INTERNAL_ERROR = -32603
