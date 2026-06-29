package dev.sathwiky.zeruel.core.model

/** One executable step: which skill, which action, with string parameters. */
data class ActionStep(
    val skill: String,
    val action: String,
    val params: Map<String, String>,
)

/** The planner's structured output for one user intent. */
data class Plan(
    val intent: String,
    val steps: List<ActionStep>,
) {
    val isMultiStep: Boolean get() = steps.size > 1
}
