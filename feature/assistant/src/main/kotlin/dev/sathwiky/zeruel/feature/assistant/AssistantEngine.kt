package dev.sathwiky.zeruel.feature.assistant

import dev.sathwiky.zeruel.core.model.TriggerType

/** The end-to-end assistant loop, behind an interface so UI/tests don't depend on the orchestrator. */
interface AssistantEngine {
    suspend fun handle(input: String, trigger: TriggerType = TriggerType.TEXT): AssistantReply
}
