package dev.sathwiky.zeruel.feature.assistant.orchestrator

import dev.sathwiky.zeruel.core.data.repo.LedgerRepository
import dev.sathwiky.zeruel.core.model.ActionResult
import dev.sathwiky.zeruel.core.model.ActionStep
import dev.sathwiky.zeruel.core.model.ExecutionStep
import dev.sathwiky.zeruel.core.model.Outcome
import dev.sathwiky.zeruel.core.model.Plan
import dev.sathwiky.zeruel.core.model.Tier
import dev.sathwiky.zeruel.core.model.TriggerType
import dev.sathwiky.zeruel.core.model.trust.SkillTrustSource
import dev.sathwiky.zeruel.core.model.trust.TrustDecision
import dev.sathwiky.zeruel.core.model.trust.TrustGate
import dev.sathwiky.zeruel.feature.actions.driver.DriverRegistry
import dev.sathwiky.zeruel.feature.actions.ladder.ActionLadder
import dev.sathwiky.zeruel.feature.assistant.AssistantEngine
import dev.sathwiky.zeruel.feature.assistant.AssistantReply
import dev.sathwiky.zeruel.feature.reasoning.PlanOutcome
import dev.sathwiky.zeruel.feature.reasoning.Planner
import dev.sathwiky.zeruel.feature.reasoning.catalog.ActionInfo
import dev.sathwiky.zeruel.feature.reasoning.catalog.SkillInfo

/** Ties planning → trust gate → action ladder → trust ledger → reply. Composition-root of the assistant. */
class ZeruelOrchestrator(
    private val planner: Planner,
    private val registry: DriverRegistry,
    private val actionLadder: ActionLadder,
    private val ledger: LedgerRepository,
    private val trustSource: SkillTrustSource,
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

            is PlanOutcome.Planned -> gateAndRun(outcome.plan, outcome.source, trigger, confirmed = false)
        }
    }

    override suspend fun confirm(plan: Plan, trigger: TriggerType): AssistantReply =
        // Run the EXACT plan the user reviewed — no re-planning, so what executes is what was shown.
        gateAndRun(plan, source = "confirmed", trigger = trigger, confirmed = true)

    private suspend fun gateAndRun(
        plan: Plan,
        source: String?,
        trigger: TriggerType,
        confirmed: Boolean,
    ): AssistantReply {
        val steps = plan.steps
        // Consult the trust ladder for every step BEFORE touching the device.
        val decisions = steps.map { step ->
            step to TrustGate.evaluate(trustSource.trustLevel(step.skill), trigger, confirmed)
        }
        decisions.firstOrNull { it.second == TrustDecision.DENY }?.let { (step, _) ->
            return gated(
                plan, source, trigger, steps, status = "DENIED",
                message = "I can't run ${step.skill}.${step.action} remotely — " +
                    "raise its trust level to AUTO_REMOTE first.",
                pendingPlan = null,
            )
        }
        if (decisions.any { it.second == TrustDecision.NEEDS_CONFIRMATION }) {
            val what = steps.joinToString(", ") { "${it.skill}.${it.action}" }
            return gated(
                plan, source, trigger, steps, status = "AWAITING_CONFIRMATION",
                message = "About to: $what. Confirm to run.",
                pendingPlan = plan,
            )
        }

        // All steps allowed → execute.
        val results = steps.map { step -> step to actionLadder.execute(step) }
        val execSteps = results.map { (step, r) -> toExecutionStep(step, r) }
        val finalOutcome = deriveOutcome(results.map { it.second })
        ledger.append(
            trigger = trigger,
            triggerSource = "assistant",
            intent = plan.intent,
            steps = execSteps,
            outcome = finalOutcome,
            interactionId = null,
        )
        return AssistantReply(summarize(finalOutcome, results.map { it.second }), finalOutcome, source)
    }

    /** Ledger a gated (un-executed) attempt and reply, without touching the device. */
    private suspend fun gated(
        plan: Plan,
        source: String?,
        trigger: TriggerType,
        steps: List<ActionStep>,
        status: String,
        message: String,
        pendingPlan: Plan?,
    ): AssistantReply {
        val execSteps = steps.map { ExecutionStep(it.skill, it.action, Tier.ACCESSIBILITY, status, 0L) }
        ledger.append(
            trigger = trigger,
            triggerSource = "assistant",
            intent = plan.intent,
            steps = execSteps,
            outcome = Outcome.REQUIRES_MANUAL,
            interactionId = null,
        )
        return AssistantReply(message, Outcome.REQUIRES_MANUAL, source, pendingPlan)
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
