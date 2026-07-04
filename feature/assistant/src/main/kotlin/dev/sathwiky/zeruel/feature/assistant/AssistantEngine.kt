package dev.sathwiky.zeruel.feature.assistant

import dev.sathwiky.zeruel.core.model.Plan
import dev.sathwiky.zeruel.core.model.TriggerType

/** The end-to-end assistant loop, behind an interface so UI/tests don't depend on the orchestrator. */
interface AssistantEngine {
    /** Plan and (trust permitting) run one input. A gated action comes back with `pendingPlan` set. */
    suspend fun handle(input: String, trigger: TriggerType = TriggerType.TEXT): AssistantReply

    /**
     * Execute a plan the user has explicitly confirmed — the exact [pendingPlan] returned by a prior
     * [handle]. No re-planning happens, so what runs is precisely what the user reviewed.
     */
    suspend fun confirm(plan: Plan, trigger: TriggerType = TriggerType.TEXT): AssistantReply
}
