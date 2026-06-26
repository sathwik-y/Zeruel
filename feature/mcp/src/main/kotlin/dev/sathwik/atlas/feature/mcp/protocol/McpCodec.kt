package dev.sathwik.atlas.feature.mcp.protocol

import dev.sathwik.atlas.core.common.AtlasJson
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.JsonElement

/** JSON-RPC (de)serialization helpers built on the shared AtlasJson instance. */
object McpCodec {
    fun decodeRequest(json: String): JsonRpcRequest =
        AtlasJson.decodeFromString(JsonRpcRequest.serializer(), json)

    fun encodeResponse(response: JsonRpcResponse): String =
        AtlasJson.encodeToString(response)

    fun success(id: JsonElement?, result: JsonElement): JsonRpcResponse =
        JsonRpcResponse(id = id, result = result)

    fun failure(id: JsonElement?, code: Int, message: String): JsonRpcResponse =
        JsonRpcResponse(id = id, error = JsonRpcError(code, message))
}
