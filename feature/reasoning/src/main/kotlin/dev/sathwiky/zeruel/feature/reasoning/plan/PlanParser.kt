package dev.sathwiky.zeruel.feature.reasoning.plan

import dev.sathwiky.zeruel.core.common.ZeruelJson
import dev.sathwiky.zeruel.core.model.ActionStep
import dev.sathwiky.zeruel.core.model.Plan
import dev.sathwiky.zeruel.feature.reasoning.catalog.SkillInfo

sealed interface PlanParseResult {
    data class Parsed(val plan: Plan) : PlanParseResult
    data class Invalid(val reason: String) : PlanParseResult
}

/** Parses the model's JSON output into a [Plan], validating every step against the skill catalog. */
object PlanParser {
    fun parse(raw: String, catalog: List<SkillInfo>): PlanParseResult {
        val json = stripFences(raw)
        val dto = runCatching { ZeruelJson.decodeFromString(PlanDto.serializer(), json) }
            .getOrElse { return PlanParseResult.Invalid("malformed json: ${it.message}") }
        val actionsBySkill = catalog.associate { s -> s.skill.lowercase() to s.actions.map { it.name }.toSet() }
        val valid = dto.steps
            .filter { step -> actionsBySkill[step.skill.lowercase()]?.contains(step.action) == true }
            .map { ActionStep(it.skill.lowercase(), it.action, it.params) }
        if (valid.isEmpty()) return PlanParseResult.Invalid("no recognised steps")
        return PlanParseResult.Parsed(Plan(intent = dto.intent, steps = valid))
    }

    private fun stripFences(raw: String): String {
        val trimmed = raw.trim()
        if (!trimmed.startsWith("```")) return trimmed
        return trimmed.removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
    }
}
