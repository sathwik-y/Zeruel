package dev.sathwiky.zeruel.feature.mcp

import com.google.common.truth.Truth.assertThat
import dev.sathwiky.zeruel.feature.mcp.protocol.McpCodec
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import org.junit.Test

class McpCodecTest {
    @Test fun `decodes a tools-call request`() {
        val req = McpCodec.decodeRequest(
            """{"jsonrpc":"2.0","id":7,"method":"tools/call","params":{"name":"list_skills"}}""",
        )
        assertThat(req.method).isEqualTo("tools/call")
        assertThat(req.id).isEqualTo(JsonPrimitive(7))
        assertThat(req.params?.get("name")).isEqualTo(JsonPrimitive("list_skills"))
    }

    @Test fun `encodes a success response carrying the id`() {
        val resp = McpCodec.success(JsonPrimitive(7), buildJsonObject { })
        val json = McpCodec.encodeResponse(resp)
        assertThat(json).contains("\"id\":7")
        assertThat(json).contains("\"result\"")
        assertThat(json).doesNotContain("\"error\"")
    }

    @Test fun `failure carries code and message`() {
        val resp = McpCodec.failure(JsonPrimitive(1), -32601, "Method not found")
        assertThat(resp.error?.code).isEqualTo(-32601)
        assertThat(resp.error?.message).isEqualTo("Method not found")
        assertThat(McpCodec.encodeResponse(resp)).doesNotContain("\"result\"")
    }
}
