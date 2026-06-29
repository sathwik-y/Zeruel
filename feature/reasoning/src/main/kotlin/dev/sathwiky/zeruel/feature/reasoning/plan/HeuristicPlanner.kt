package dev.sathwiky.zeruel.feature.reasoning.plan

import dev.sathwiky.zeruel.core.model.ActionStep
import dev.sathwiky.zeruel.core.model.Plan
import dev.sathwiky.zeruel.feature.reasoning.catalog.SkillInfo

/**
 * Deterministic, strictly-local fallback planner. Matches the user's text against skill display
 * names / keywords and the first action of the matched skill. Intentionally conservative: returns
 * null rather than guess, so the [dev.sathwiky.zeruel.feature.reasoning.Planner] can ask a clarifying
 * question.
 */
object HeuristicPlanner {
    fun plan(text: String, catalog: List<SkillInfo>): Plan? {
        val lower = text.lowercase()
        val skill = catalog.firstOrNull { s ->
            lower.contains(s.skill.lowercase()) || lower.contains(s.displayName.lowercase())
        } ?: return null
        val action = skill.actions.firstOrNull() ?: return null
        val params = extractParams(lower, text, action.params)
        return Plan(intent = text, steps = listOf(ActionStep(skill.skill, action.name, params)))
    }

    private fun extractParams(lower: String, original: String, names: List<String>): Map<String, String> {
        val out = mutableMapOf<String, String>()
        if ("to" in names) {
            Regex("(?:message|tell|text)\\s+(\\w+)").find(lower)?.groupValues?.getOrNull(1)
                ?.let { out["to"] = it.replaceFirstChar(Char::uppercase) }
        }
        if ("text" in names) {
            Regex("that\\s+(.+)$").find(original)?.groupValues?.getOrNull(1)?.let { out["text"] = it.trim() }
        }
        return out
    }
}
