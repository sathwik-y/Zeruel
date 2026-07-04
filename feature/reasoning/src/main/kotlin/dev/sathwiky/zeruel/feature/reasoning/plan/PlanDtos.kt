package dev.sathwiky.zeruel.feature.reasoning.plan

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonPrimitive

/**
 * Wire shape the on-device model emits for one step. Params are [JsonPrimitive] rather than
 * [String] because a small model routinely emits numbers/booleans unquoted; the parser stringifies
 * them via [JsonPrimitive.content].
 */
@Serializable
data class StepDto(
    val skill: String,
    val action: String,
    val params: Map<String, JsonPrimitive> = emptyMap(),
)

/** Wire shape the on-device model emits for a whole plan. */
@Serializable
data class PlanDto(val intent: String = "", val steps: List<StepDto> = emptyList())
