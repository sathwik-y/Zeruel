package dev.sathwiky.zeruel.feature.assistant

import dev.sathwiky.zeruel.core.model.TriggerType

/** The end-to-end assistant loop, behind an interface so UI/tests don't depend on the orchestrator. */
interface AssistantEngine {
    /**
     * Handle one input. [confirmed] is set when the user has explicitly approved a previously-gated
     * action (trust level ASK_EVERY_TIME); it lets the same request run on the second pass.
     */
    suspend fun handle(
        input: String,
        trigger: TriggerType = TriggerType.TEXT,
        confirmed: Boolean = false,
    ): AssistantReply
}
