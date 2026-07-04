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
        val json = extractJsonObject(raw)
            ?: return PlanParseResult.Invalid("no json object in model output")
        val dto = runCatching { ZeruelJson.decodeFromString(PlanDto.serializer(), json) }
            .getOrElse { return PlanParseResult.Invalid("malformed json: ${it.message}") }
        if (dto.steps.isEmpty()) return PlanParseResult.Invalid("no steps")
        val actionsBySkill = catalog.associate { s ->
            s.skill.lowercase() to s.actions.associateBy { it.name.lowercase() }
        }
        // Reject the whole plan if ANY step is unrecognised: silently dropping hallucinated steps
        // would execute a plan the model never actually produced.
        val steps = dto.steps.map { step ->
            val action = actionsBySkill[step.skill.lowercase()]?.get(step.action.lowercase())
                ?: return PlanParseResult.Invalid("unknown step ${step.skill}.${step.action}")
            ActionStep(step.skill.lowercase(), action.name, step.params.mapValues { (_, v) -> v.content })
        }
        return PlanParseResult.Parsed(Plan(intent = dto.intent, steps = steps))
    }

    /**
     * Small models wrap their JSON in chatter and code fences. Take the first balanced `{...}`
     * object instead of trusting the whole response to be JSON.
     */
    private fun extractJsonObject(raw: String): String? {
        val start = raw.indexOf('{')
        if (start < 0) return null
        var depth = 0
        var inString = false
        var escaped = false
        for (i in start until raw.length) {
            val c = raw[i]
            when {
                escaped -> escaped = false
                inString && c == '\\' -> escaped = true
                c == '"' -> inString = !inString
                !inString && c == '{' -> depth++
                !inString && c == '}' -> {
                    depth--
                    if (depth == 0) return raw.substring(start, i + 1)
                }
            }
        }
        return null
    }
}
