package dev.sathwiky.zeruel.app.mcp

import dev.sathwiky.zeruel.core.data.repo.LedgerRepository
import dev.sathwiky.zeruel.core.model.ActionResult
import dev.sathwiky.zeruel.core.model.ActionStep
import dev.sathwiky.zeruel.core.model.ExecutionStep
import dev.sathwiky.zeruel.core.model.Outcome
import dev.sathwiky.zeruel.core.model.Tier
import dev.sathwiky.zeruel.core.model.TriggerType
import dev.sathwiky.zeruel.core.model.trust.SkillTrustSource
import dev.sathwiky.zeruel.core.model.trust.TrustDecision
import dev.sathwiky.zeruel.core.model.trust.TrustGate
import dev.sathwiky.zeruel.feature.actions.driver.DriverRegistry
import dev.sathwiky.zeruel.feature.actions.ladder.ActionLadder
import dev.sathwiky.zeruel.feature.actions.service.ZeruelAccessibilityService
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

class SkillCatalogAdapter @Inject constructor(
    private val registry: DriverRegistry,
) : SkillCatalogPort {
    // Derived from the live driver registry so MCP list_skills never diverges from what can execute.
    override suspend fun skills(): List<SkillSummary> =
        registry.all().map { d -> SkillSummary(d.skill, d.displayName, d.supportedActions.map { it.name }) }
}

class ActivityAdapter @Inject constructor(
    private val ledger: LedgerRepository,
) : ActivityPort {
    override suspend fun recent(limit: Int): List<ActivitySummary> =
        ledger.stream().first().take(limit)
            .map { ActivitySummary(it.timestampIso, it.intent, it.outcome.name) }
}

class ScreenReaderAdapter @Inject constructor() : ScreenReaderPort {
    override suspend fun readScreen(): String =
        ZeruelAccessibilityService.instance?.snapshotText()
            ?: "Screen reading requires the Zeruel accessibility service to be enabled in Settings."
}

/** Maps an action-ladder result onto an MCP execution summary + ledger fields. */
private data class ExecOutcome(val api: String, val outcome: Outcome, val detail: String, val ledger: String)

private fun ActionResult.toExecOutcome(): ExecOutcome = when (this) {
    is ActionResult.Success -> ExecOutcome("completed", Outcome.COMPLETED, detail ?: "Done.", "SUCCESS")
    is ActionResult.Degraded -> ExecOutcome("completed", Outcome.COMPLETED, note, "DEGRADED")
    is ActionResult.Failure -> ExecOutcome("failed", Outcome.FAILED, error, "FAILED")
    is ActionResult.RequiresManual -> ExecOutcome("requires_manual", Outcome.REQUIRES_MANUAL, reason, "REQUIRES_MANUAL")
}

class ExecuteSkillAdapter @Inject constructor(
    private val actionLadder: ActionLadder,
    private val trustSource: SkillTrustSource,
    private val ledger: LedgerRepository,
) : SkillExecutionPort {
    override suspend fun execute(skill: String, action: String, params: Map<String, String>): ExecutionSummary {
        // Remote (MCP) execution is only allowed when the skill is trusted to AUTO_REMOTE.
        if (TrustGate.evaluate(trustSource.trustLevel(skill), TriggerType.MCP, confirmed = false)
            != TrustDecision.ALLOW
        ) {
            ledger.append(
                trigger = TriggerType.MCP,
                triggerSource = "mcp",
                intent = "$skill.$action",
                steps = listOf(ExecutionStep(skill, action, Tier.ACCESSIBILITY, "DENIED (needs AUTO_REMOTE)", 0L)),
                outcome = Outcome.REQUIRES_MANUAL,
                interactionId = null,
            )
            return ExecutionSummary(
                "requires_manual",
                "Remote execution of $skill.$action needs trust level AUTO_REMOTE (set it in Settings).",
            )
        }

        val result = actionLadder.execute(ActionStep(skill, action, params))
        val mapped = result.toExecOutcome()
        ledger.append(
            trigger = TriggerType.MCP,
            triggerSource = "mcp",
            intent = "$skill.$action",
            steps = listOf(ExecutionStep(skill, action, result.tier, mapped.ledger, result.durationMs)),
            outcome = mapped.outcome,
            interactionId = null,
        )
        return ExecutionSummary(mapped.api, mapped.detail)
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
