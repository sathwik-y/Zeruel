package dev.sathwiky.zeruel.core.model

/** Outcome of executing a single [ActionStep] via the action ladder. */
sealed interface ActionResult {
    val tier: Tier
    val durationMs: Long

    data class Success(
        override val tier: Tier,
        override val durationMs: Long,
        val detail: String? = null,
    ) : ActionResult

    data class Failure(
        override val tier: Tier,
        override val durationMs: Long,
        val error: String,
    ) : ActionResult

    data class Degraded(
        override val tier: Tier,
        override val durationMs: Long,
        val note: String,
    ) : ActionResult

    data class RequiresManual(
        override val tier: Tier,
        override val durationMs: Long,
        val reason: String,
    ) : ActionResult
}
