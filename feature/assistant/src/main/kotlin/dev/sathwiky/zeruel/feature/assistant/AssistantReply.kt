package dev.sathwiky.zeruel.feature.assistant

import dev.sathwiky.zeruel.core.model.Outcome

/** The assistant's response to one input. */
data class AssistantReply(val message: String, val outcome: Outcome, val planSource: String? = null)
