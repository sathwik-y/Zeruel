package dev.sathwiky.zeruel.feature.mcp

import com.google.common.truth.Truth.assertThat
import dev.sathwiky.zeruel.feature.mcp.tool.ActivitySummary
import dev.sathwiky.zeruel.feature.mcp.tool.ExecuteSkillTool
import dev.sathwiky.zeruel.feature.mcp.tool.ListSkillsTool
import dev.sathwiky.zeruel.feature.mcp.tool.MemoryHit
import dev.sathwiky.zeruel.feature.mcp.tool.QueryMemoryTool
import dev.sathwiky.zeruel.feature.mcp.tool.ReadScreenTool
import dev.sathwiky.zeruel.feature.mcp.tool.RecentActivityTool
import dev.sathwiky.zeruel.feature.mcp.tool.SkillSummary
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Test

class ToolsTest {
    @Test fun `query_memory passes query and renders hits`() = runTest {
        val port = FakeMemoryQueryPort(listOf(MemoryHit("SMS", "Amma", "order dosa", 0.9)))
        val tool = QueryMemoryTool(port)
        assertThat(tool.name).isEqualTo("query_memory")
        val out = tool.call(buildJsonObject { put("query", "dinner") })
        assertThat(out.isError).isFalse()
        assertThat(port.lastQuery).isEqualTo("dinner")
        assertThat(out.text).contains("order dosa")
    }

    @Test fun `query_memory without query is an error`() = runTest {
        val tool = QueryMemoryTool(FakeMemoryQueryPort(emptyList()))
        val out = tool.call(buildJsonObject { })
        assertThat(out.isError).isTrue()
    }

    @Test fun `list_skills renders skills`() = runTest {
        val tool = ListSkillsTool(FakeSkillCatalogPort(listOf(SkillSummary("whatsapp", "WhatsApp", listOf("send_message")))))
        val out = tool.call(buildJsonObject { })
        assertThat(out.text).contains("WhatsApp")
        assertThat(out.text).contains("send_message")
    }

    @Test fun `recent_activity respects limit`() = runTest {
        val items = (1..5).map { ActivitySummary("t$it", "intent$it", "COMPLETED") }
        val tool = RecentActivityTool(FakeActivityPort(items))
        val out = tool.call(buildJsonObject { put("limit", JsonPrimitive(2)) })
        assertThat(out.text).contains("intent1")
        assertThat(out.text).doesNotContain("intent3")
    }

    @Test fun `read_screen returns the snapshot`() = runTest {
        val tool = ReadScreenTool(FakeScreenReaderPort("Home screen: 3 buttons"))
        assertThat(tool.call(buildJsonObject { }).text).contains("Home screen")
    }

    @Test fun `execute_skill forwards skill action and params`() = runTest {
        val port = FakeSkillExecutionPort()
        val tool = ExecuteSkillTool(port)
        val out = tool.call(
            buildJsonObject {
                put("skill", "whatsapp")
                put("action", "send_message")
                put("contact", "Amma")
            },
        )
        assertThat(out.isError).isFalse()
        assertThat(port.lastCall?.first).isEqualTo("whatsapp")
        assertThat(port.lastCall?.second).isEqualTo("send_message")
        assertThat(port.lastCall?.third?.get("contact")).isEqualTo("Amma")
    }

    @Test fun `execute_skill without skill is an error`() = runTest {
        val tool = ExecuteSkillTool(FakeSkillExecutionPort())
        assertThat(tool.call(buildJsonObject { put("action", "x") }).isError).isTrue()
    }
}
