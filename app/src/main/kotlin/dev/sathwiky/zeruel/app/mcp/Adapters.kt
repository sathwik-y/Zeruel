package dev.sathwiky.zeruel.app.mcp

import dev.sathwiky.zeruel.core.data.repo.LedgerRepository
import dev.sathwiky.zeruel.core.model.ExecutionStep
import dev.sathwiky.zeruel.core.model.Outcome
import dev.sathwiky.zeruel.core.model.Tier
import dev.sathwiky.zeruel.core.model.TriggerType
import dev.sathwiky.zeruel.feature.memory.search.MemorySearchEngine
import dev.sathwiky.zeruel.feature.memory.store.MemoryStore
import dev.sathwiky.zeruel.feature.mcp.tool.ActivityPort
import dev.sathwiky.zeruel.feature.mcp.tool.ActivitySummary
import dev.sathwiky.zeruel.feature.mcp.tool.ExecutionSummary
import dev.sathwiky.zeruel.feature.mcp.tool.McpAuditPort
import dev.sathwiky.zeruel.feature.mcp.tool.MemoryHit
import dev.sathwiky.zeruel.feature.mcp.tool.MemoryQueryPort
import dev.sathwiky.zeruel.feature.mcp.tool.ScreenReaderPort
import dev.sathwiky.zeruel.feature.mcp.tool.SkillCatalogPort
import dev.sathwiky.zeruel.feature.mcp.tool.SkillExecutionPort
import dev.sathwiky.zeruel.feature.mcp.tool.SkillSummary
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/** Adapters that wire MCP ports to the real feature subsystems. Live in :app (the integration layer). */

class MemoryQueryAdapter @Inject constructor(
    private val store: MemoryStore,
    private val engine: MemorySearchEngine,
) : MemoryQueryPort {
    override suspend fun query(text: String, topK: Int): List<MemoryHit> =
        engine.search(text, store.all(), topK)
            .map { MemoryHit(it.source.name, it.subject, it.content, it.score) }
}

class SkillCatalogAdapter @Inject constructor() : SkillCatalogPort {
    // V1: the built-in WhatsApp skill. Extend as DriverRegistry → SkillInfo derivation lands.
    override suspend fun skills(): List<SkillSummary> =
        listOf(SkillSummary("whatsapp", "WhatsApp", listOf("send_message")))
}

class ActivityAdapter @Inject constructor(
    private val ledger: LedgerRepository,
) : ActivityPort {
    override suspend fun recent(limit: Int): List<ActivitySummary> =
        ledger.stream().first().take(limit)
            .map { ActivitySummary(it.timestampIso, it.intent, it.outcome.name) }
}

class ScreenReaderAdapter @Inject constructor() : ScreenReaderPort {
    // Wired to AccessibilityController once a screen-snapshot API is exposed; safe default until then.
    override suspend fun readScreen(): String =
        "Screen reading requires the Zeruel accessibility service to be active."
}

class ExecuteSkillAdapter @Inject constructor(
    private val ledger: LedgerRepository,
) : SkillExecutionPort {
    override suspend fun execute(skill: String, action: String, params: Map<String, String>): ExecutionSummary {
        // The trust ladder gates real execution on-device; until wired, record intent and report manual.
        ledger.append(
            trigger = TriggerType.MCP,
            triggerSource = "mcp",
            intent = "$skill.$action",
            steps = listOf(ExecutionStep(skill, action, Tier.ACCESSIBILITY, "REQUIRES_MANUAL", 0L)),
            outcome = Outcome.REQUIRES_MANUAL,
            interactionId = null,
        )
        return ExecutionSummary("requires_manual", "Queued $skill.$action — confirm on device (trust ladder).")
    }
}

class McpAuditAdapter @Inject constructor(
    private val ledger: LedgerRepository,
) : McpAuditPort {
    override suspend fun recordToolCall(clientName: String, tool: String, argumentsJson: String, outcome: String) {
        ledger.append(
            trigger = TriggerType.MCP,
            triggerSource = clientName,
            intent = "mcp:$tool",
            steps = emptyList(),
            outcome = if (outcome == "COMPLETED") Outcome.COMPLETED else Outcome.FAILED,
            interactionId = null,
        )
    }
}
