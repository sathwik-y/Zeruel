package dev.sathwiky.zeruel.feature.mcp

import com.google.common.truth.Truth.assertThat
import dev.sathwiky.zeruel.feature.mcp.protocol.JSONRPC_METHOD_NOT_FOUND
import dev.sathwiky.zeruel.feature.mcp.protocol.JsonRpcRequest
import dev.sathwiky.zeruel.feature.mcp.server.McpDispatcher
import dev.sathwiky.zeruel.feature.mcp.tool.ListSkillsTool
import dev.sathwiky.zeruel.feature.mcp.tool.MemoryHit
import dev.sathwiky.zeruel.feature.mcp.tool.QueryMemoryTool
import dev.sathwiky.zeruel.feature.mcp.tool.SkillSummary
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import org.junit.Test

class McpDispatcherTest {
    private fun dispatcher(audit: RecordingAuditPort = RecordingAuditPort()) = McpDispatcher(
        tools = listOf(
            ListSkillsTool(FakeSkillCatalogPort(listOf(SkillSummary("whatsapp", "WhatsApp", listOf("send_message"))))),
            QueryMemoryTool(FakeMemoryQueryPort(listOf(MemoryHit("SMS", "x", "order dosa", 0.9)))),
        ),
        audit = audit,
    )

    @Test fun `initialize returns server info and capabilities`() = runTest {
        val resp = dispatcher().handle(JsonRpcRequest(id = JsonPrimitive(1), method = "initialize"), "claude")
        val result = resp.result?.jsonObject
        assertThat(result?.get("protocolVersion")).isNotNull()
        assertThat(result?.get("serverInfo")?.jsonObject?.get("name")).isEqualTo(JsonPrimitive("zeruel"))
        assertThat(result?.get("capabilities")?.jsonObject?.containsKey("tools")).isTrue()
    }

    @Test fun `tools-list advertises all tools`() = runTest {
        val resp = dispatcher().handle(JsonRpcRequest(id = JsonPrimitive(2), method = "tools/list"), "claude")
        val tools = resp.result?.jsonObject?.get("tools").toString()
        assertThat(tools).contains("list_skills")
        assertThat(tools).contains("query_memory")
    }

    @Test fun `tools-call invokes the named tool and ledgers it`() = runTest {
        val audit = RecordingAuditPort()
        val resp = dispatcher(audit).handle(
            JsonRpcRequest(
                id = JsonPrimitive(3),
                method = "tools/call",
                params = buildJsonObject {
                    put("name", "query_memory")
                    put("arguments", buildJsonObject { put("query", "dinner") })
                },
            ),
            "claude",
        )
        assertThat(resp.result?.jsonObject?.get("content").toString()).contains("order dosa")
        assertThat(audit.records).hasSize(1)
        assertThat(audit.records.first()).contains("query_memory")
    }

    @Test fun `unknown method is a method-not-found error`() = runTest {
        val resp = dispatcher().handle(JsonRpcRequest(id = JsonPrimitive(4), method = "no/such"), "claude")
        assertThat(resp.error?.code).isEqualTo(JSONRPC_METHOD_NOT_FOUND)
    }

    @Test fun `tools-call for an unknown tool sets isError content`() = runTest {
        val resp = dispatcher().handle(
            JsonRpcRequest(
                id = JsonPrimitive(5),
                method = "tools/call",
                params = buildJsonObject { put("name", "nope") },
            ),
            "claude",
        )
        assertThat(resp.result?.jsonObject?.get("isError")).isEqualTo(JsonPrimitive(true))
    }
}
