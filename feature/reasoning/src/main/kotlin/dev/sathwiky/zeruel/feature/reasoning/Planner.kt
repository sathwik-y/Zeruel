package dev.sathwiky.zeruel.feature.reasoning

import dev.sathwiky.zeruel.core.model.Plan
import dev.sathwiky.zeruel.feature.reasoning.catalog.SkillInfo
import dev.sathwiky.zeruel.feature.reasoning.llm.LlmEngine
import dev.sathwiky.zeruel.feature.reasoning.llm.LlmResult
import dev.sathwiky.zeruel.feature.reasoning.plan.HeuristicPlanner
import dev.sathwiky.zeruel.feature.reasoning.plan.PlanParseResult
import dev.sathwiky.zeruel.feature.reasoning.plan.PlanParser
import dev.sathwiky.zeruel.feature.reasoning.prompt.PromptBuilder
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject

sealed interface PlanOutcome {
    data class Planned(val plan: Plan, val source: String) : PlanOutcome
    data class NeedsClarification(val question: String) : PlanOutcome
}

/** Orchestrates on-device planning: neural model first, deterministic heuristic fallback, then ask. */
class Planner @Inject constructor(private val engine: LlmEngine) {

    suspend fun plan(
        userRequest: String,
        catalog: List<SkillInfo>,
        memorySnippets: List<String>,
    ): PlanOutcome {
        // The on-device model gets a hard time budget: a slow or hung load/generation must degrade
        // to the deterministic heuristic, never hang the assistant.
        val llmPlan = withTimeoutOrNull(LLM_BUDGET_MS) { llmPlan(userRequest, catalog, memorySnippets) }
        if (llmPlan != null) return llmPlan
        HeuristicPlanner.plan(userRequest, catalog)?.let {
            return PlanOutcome.Planned(it, "heuristic")
        }
        return PlanOutcome.NeedsClarification(
            "I couldn't work out the details. Tell me the app, the person, and the message — " +
                "for example: \"whatsapp Bhargav that I'm on my way\".",
        )
    }

    private suspend fun llmPlan(
        userRequest: String,
        catalog: List<SkillInfo>,
        memorySnippets: List<String>,
    ): PlanOutcome.Planned? {
        if (!engine.isAvailable()) return null
        val prompt = PromptBuilder.build(userRequest, catalog, memorySnippets)
        return when (val result = engine.generate(prompt)) {
            is LlmResult.Text ->
                when (val parsed = PlanParser.parse(result.text, catalog)) {
                    is PlanParseResult.Parsed -> PlanOutcome.Planned(parsed.plan, engine.name)
                    is PlanParseResult.Invalid -> null
                }
            is LlmResult.Unavailable -> null
        }
    }

    private companion object {
        /** First call may include the one-off model load, so this is generous but finite. */
        const val LLM_BUDGET_MS = 20_000L
    }
}
