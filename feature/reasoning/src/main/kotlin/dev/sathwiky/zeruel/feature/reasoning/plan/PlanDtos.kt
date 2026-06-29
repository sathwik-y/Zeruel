package dev.sathwiky.zeruel.feature.reasoning.plan

import kotlinx.serialization.Serializable

/** Wire shape the on-device model emits for one step. */
@Serializable
data class StepDto(val skill: String, val action: String, val params: Map<String, String> = emptyMap())

/** Wire shape the on-device model emits for a whole plan. */
@Serializable
data class PlanDto(val intent: String = "", val steps: List<StepDto> = emptyList())
