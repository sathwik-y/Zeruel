package dev.sathwiky.zeruel.feature.mcp.protocol

import dev.sathwiky.zeruel.core.common.ZeruelJson
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.JsonElement

/** JSON-RPC (de)serialization helpers built on the shared ZeruelJson instance. */
object McpCodec {
    fun decodeRequest(json: String): JsonRpcRequest =
        ZeruelJson.decodeFromString(JsonRpcRequest.serializer(), json)

    fun encodeResponse(response: JsonRpcResponse): String =
        ZeruelJson.encodeToString(response)

    fun success(id: JsonElement?, result: JsonElement): JsonRpcResponse =
        JsonRpcResponse(id = id, result = result)

    fun failure(id: JsonElement?, code: Int, message: String): JsonRpcResponse =
        JsonRpcResponse(id = id, error = JsonRpcError(code, message))
}
