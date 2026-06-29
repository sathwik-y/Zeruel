package dev.sathwiky.zeruel.core.model

import kotlinx.serialization.Serializable

/** A single user interaction with the assistant (the row in the `interactions` table). */
@Serializable
data class Interaction(
    val id: String,
    val timestampIso: String,
    val triggerType: TriggerType,
    val triggerSource: String,
    val rawInput: String,
    val intent: String,
    val planJson: String,
    val outcome: Outcome,
)
