package dev.sathwik.atlas.feature.assistant

import dev.sathwik.atlas.core.model.Outcome

/** The assistant's response to one input. */
data class AssistantReply(val message: String, val outcome: Outcome, val planSource: String? = null)
