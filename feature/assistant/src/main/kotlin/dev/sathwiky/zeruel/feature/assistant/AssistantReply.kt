package dev.sathwiky.zeruel.feature.assistant

import dev.sathwiky.zeruel.core.model.Outcome
import dev.sathwiky.zeruel.core.model.Plan

/**
 * The assistant's response to one input. When the action needs the user's confirmation, [pendingPlan]
 * carries the exact plan that was shown — the caller passes it back to `AssistantEngine.confirm` so
 * the reviewed plan is what runs, never a fresh (possibly different) re-plan.
 */
data class AssistantReply(
    val message: String,
    val outcome: Outcome,
    val planSource: String? = null,
    val pendingPlan: Plan? = null,
)
