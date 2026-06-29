package dev.sathwiky.zeruel.feature.mcp

import dev.sathwiky.zeruel.feature.mcp.tool.ActivityPort
import dev.sathwiky.zeruel.feature.mcp.tool.ActivitySummary
import dev.sathwiky.zeruel.feature.mcp.tool.ExecutionSummary
import dev.sathwiky.zeruel.feature.mcp.tool.MemoryHit
import dev.sathwiky.zeruel.feature.mcp.tool.MemoryQueryPort
import dev.sathwiky.zeruel.feature.mcp.tool.McpAuditPort
import dev.sathwiky.zeruel.feature.mcp.tool.ScreenReaderPort
import dev.sathwiky.zeruel.feature.mcp.tool.SkillCatalogPort
import dev.sathwiky.zeruel.feature.mcp.tool.SkillExecutionPort
import dev.sathwiky.zeruel.feature.mcp.tool.SkillSummary
import dev.sathwiky.zeruel.core.data.dao.McpClientDao
import dev.sathwiky.zeruel.core.data.entity.McpClientEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

class FakeMcpClientDao(seed: List<McpClientEntity> = emptyList()) : McpClientDao {
    val rows = seed.associateBy { it.id }.toMutableMap()
    override suspend fun upsert(entity: McpClientEntity) { rows[entity.id] = entity }
    override fun stream(): Flow<List<McpClientEntity>> = flowOf(rows.values.toList())
    override suspend fun byKeyHash(hash: String): McpClientEntity? =
        rows.values.firstOrNull { it.apiKeyHash == hash }
    override suspend fun touch(id: String, ts: Long) {
        rows[id]?.let { rows[id] = it.copy(lastUsedAt = ts) }
    }
    override suspend fun delete(id: String) { rows.remove(id) }
}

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
