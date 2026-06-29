package dev.sathwiky.zeruel.feature.learner

/** Thresholds that gate when the learner proposes a suggestion. */
data class LearnerConfig(
    val failureThreshold: Int = 2,
    val promotionThreshold: Int = 3,
    val patternThreshold: Int = 3,
)
