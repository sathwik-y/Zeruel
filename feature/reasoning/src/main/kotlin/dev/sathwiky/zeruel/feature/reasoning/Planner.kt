package dev.sathwiky.zeruel.feature.reasoning

import dev.sathwiky.zeruel.core.model.Plan
import dev.sathwiky.zeruel.feature.reasoning.catalog.SkillInfo
import dev.sathwiky.zeruel.feature.reasoning.llm.LlmEngine
import dev.sathwiky.zeruel.feature.reasoning.llm.LlmResult
import dev.sathwiky.zeruel.feature.reasoning.plan.HeuristicPlanner
import dev.sathwiky.zeruel.feature.reasoning.plan.PlanParseResult
import dev.sathwiky.zeruel.feature.reasoning.plan.PlanParser
import dev.sathwiky.zeruel.feature.reasoning.prompt.PromptBuilder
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
        if (engine.isAvailable()) {
            val prompt = PromptBuilder.build(userRequest, catalog, memorySnippets)
            when (val result = engine.generate(prompt)) {
                is LlmResult.Text ->
                    when (val parsed = PlanParser.parse(result.text, catalog)) {
                        is PlanParseResult.Parsed -> return PlanOutcome.Planned(parsed.plan, engine.name)
                        is PlanParseResult.Invalid -> Unit // fall through to heuristic
                    }
                is LlmResult.Unavailable -> Unit
            }
        }
        HeuristicPlanner.plan(userRequest, catalog)?.let {
            return PlanOutcome.Planned(it, "heuristic")
        }
        return PlanOutcome.NeedsClarification(
            "I'm not sure which app to use for that. Could you say which app and what to do?",
        )
    }
}
