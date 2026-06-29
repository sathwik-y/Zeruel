package dev.sathwiky.zeruel.feature.assistant.orchestrator

import dev.sathwiky.zeruel.core.data.repo.LedgerRepository
import dev.sathwiky.zeruel.core.model.ActionResult
import dev.sathwiky.zeruel.core.model.ActionStep
import dev.sathwiky.zeruel.core.model.ExecutionStep
import dev.sathwiky.zeruel.core.model.Outcome
import dev.sathwiky.zeruel.core.model.TriggerType
import dev.sathwiky.zeruel.feature.actions.driver.DriverRegistry
import dev.sathwiky.zeruel.feature.actions.ladder.ActionLadder
import dev.sathwiky.zeruel.feature.assistant.AssistantEngine
import dev.sathwiky.zeruel.feature.assistant.AssistantReply
import dev.sathwiky.zeruel.feature.reasoning.PlanOutcome
import dev.sathwiky.zeruel.feature.reasoning.Planner
import dev.sathwiky.zeruel.feature.reasoning.catalog.ActionInfo
import dev.sathwiky.zeruel.feature.reasoning.catalog.SkillInfo

/** Ties planning → action ladder → trust ledger → reply. The composition-root of the assistant. */
class ZeruelOrchestrator(
    private val planner: Planner,
    private val registry: DriverRegistry,
    private val actionLadder: ActionLadder,
    private val ledger: LedgerRepository,
    private val memorySnippets: suspend (String) -> List<String> = { emptyList() },
) : AssistantEngine {

    override suspend fun handle(input: String, trigger: TriggerType): AssistantReply {
        val catalog = registry.all().map { d ->
            SkillInfo(d.skill, d.displayName, d.supportedActions.map { ActionInfo(it.name, it.params) })
        }
        val snippets = runCatching { memorySnippets(input) }.getOrDefault(emptyList())
        return when (val outcome = planner.plan(input, catalog, snippets)) {
            is PlanOutcome.NeedsClarification ->
                AssistantReply(outcome.question, Outcome.REQUIRES_MANUAL, null)

            is PlanOutcome.Planned -> {
                val results = outcome.plan.steps.map { step -> step to actionLadder.execute(step) }
                val steps = results.map { (step, r) -> toExecutionStep(step, r) }
                val finalOutcome = deriveOutcome(results.map { it.second })
                ledger.append(
                    trigger = trigger,
                    triggerSource = "assistant",
                    intent = outcome.plan.intent,
                    steps = steps,
                    outcome = finalOutcome,
                    interactionId = null,
                )
                AssistantReply(summarize(finalOutcome, results.map { it.second }), finalOutcome, outcome.source)
            }
        }
    }

    private fun toExecutionStep(step: ActionStep, r: ActionResult): ExecutionStep =
        ExecutionStep(step.skill, step.action, r.tier, statusOf(r), r.durationMs)

    private fun statusOf(r: ActionResult): String = when (r) {
        is ActionResult.Success -> "SUCCESS" + (r.detail?.let { ": $it" } ?: "")
        is ActionResult.Failure -> "FAILED: ${r.error}"
        is ActionResult.Degraded -> "DEGRADED: ${r.note}"
        is ActionResult.RequiresManual -> "REQUIRES_MANUAL: ${r.reason}"
    }

    private fun deriveOutcome(results: List<ActionResult>): Outcome = when {
        results.any { it is ActionResult.Failure } -> Outcome.FAILED
        results.any { it is ActionResult.RequiresManual } -> Outcome.REQUIRES_MANUAL
        else -> Outcome.COMPLETED
    }

    private fun summarize(outcome: Outcome, results: List<ActionResult>): String = when (outcome) {
        Outcome.COMPLETED -> "Done."
        Outcome.FAILED -> "I couldn't complete that: " +
            (results.filterIsInstance<ActionResult.Failure>().firstOrNull()?.error ?: "unknown error") + "."
        Outcome.REQUIRES_MANUAL -> "That needs your confirmation on the device."
        Outcome.CANCELLED -> "Cancelled."
    }
}
