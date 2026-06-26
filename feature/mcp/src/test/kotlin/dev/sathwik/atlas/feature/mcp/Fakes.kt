package dev.sathwik.atlas.feature.mcp

import dev.sathwik.atlas.feature.mcp.tool.ActivityPort
import dev.sathwik.atlas.feature.mcp.tool.ActivitySummary
import dev.sathwik.atlas.feature.mcp.tool.ExecutionSummary
import dev.sathwik.atlas.feature.mcp.tool.MemoryHit
import dev.sathwik.atlas.feature.mcp.tool.MemoryQueryPort
import dev.sathwik.atlas.feature.mcp.tool.McpAuditPort
import dev.sathwik.atlas.feature.mcp.tool.ScreenReaderPort
import dev.sathwik.atlas.feature.mcp.tool.SkillCatalogPort
import dev.sathwik.atlas.feature.mcp.tool.SkillExecutionPort
import dev.sathwik.atlas.feature.mcp.tool.SkillSummary

class FakeMemoryQueryPort(private val hits: List<MemoryHit>) : MemoryQueryPort {
    var lastQuery: String? = null
    override suspend fun query(text: String, topK: Int): List<MemoryHit> {
        lastQuery = text
        return hits.take(topK)
    }
}

class FakeSkillCatalogPort(private val skills: List<SkillSummary>) : SkillCatalogPort {
    override suspend fun skills(): List<SkillSummary> = skills
}

class FakeActivityPort(private val items: List<ActivitySummary>) : ActivityPort {
    override suspend fun recent(limit: Int): List<ActivitySummary> = items.take(limit)
}

class FakeScreenReaderPort(private val snapshot: String) : ScreenReaderPort {
    override suspend fun readScreen(): String = snapshot
}

class FakeSkillExecutionPort(
    private val result: ExecutionSummary = ExecutionSummary("ok", "done"),
) : SkillExecutionPort {
    var lastCall: Triple<String, String, Map<String, String>>? = null
    override suspend fun execute(skill: String, action: String, params: Map<String, String>): ExecutionSummary {
        lastCall = Triple(skill, action, params)
        return result
    }
}

class RecordingAuditPort : McpAuditPort {
    val records = mutableListOf<String>()
    override suspend fun recordToolCall(clientName: String, tool: String, argumentsJson: String, outcome: String) {
        records.add("$clientName:$tool:$outcome")
    }
}
