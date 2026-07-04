package dev.sathwiky.zeruel.app.voice

import dev.sathwiky.zeruel.core.model.Outcome
import dev.sathwiky.zeruel.core.model.Plan
import dev.sathwiky.zeruel.core.model.TriggerType
import dev.sathwiky.zeruel.feature.assistant.AssistantEngine
import dev.sathwiky.zeruel.feature.assistant.AssistantReply
import kotlinx.coroutines.flow.Flow

/**
 * The voice coordinator: collects spoken transcripts from the voice pipeline, runs each through the
 * assistant as a VOICE-triggered request, and speaks the reply. Lives in :app so :feature:voice and
 * :feature:assistant stay decoupled (only :feature:assistant crosses to other features).
 *
 * A trust-gated action replies "About to: …"; the bridge holds that plan so the user can say
 * "yes"/"confirm" (or "no"/"cancel") in the next utterance — otherwise a spoken command for a
 * default-trust skill could never be run hands-free.
 */
class VoiceAssistantBridge(
    private val transcripts: Flow<String>,
    private val engine: AssistantEngine,
    private val speaker: Speaker,
) {
    private var pendingPlan: Plan? = null

    suspend fun run() {
        transcripts.collect { transcript ->
            val text = transcript.trim()
            if (text.isEmpty()) return@collect
            val reply = handle(text) ?: return@collect
            pendingPlan = reply.pendingPlan
            speaker.speak(reply.message)
        }
    }

    private suspend fun handle(text: String) = runCatching {
        val pending = pendingPlan
        val word = text.lowercase().trimEnd('.', '!')
        when {
            pending != null && word in CONFIRM_WORDS -> engine.confirm(pending, TriggerType.VOICE)
            pending != null && word in CANCEL_WORDS -> {
                pendingPlan = null
                AssistantReply("Cancelled.", Outcome.CANCELLED)
            }
            else -> engine.handle(text, TriggerType.VOICE)
        }
    }.getOrNull()

    private companion object {
        val CONFIRM_WORDS = setOf("yes", "y", "confirm", "ok", "okay", "go", "sure")
        val CANCEL_WORDS = setOf("no", "n", "cancel", "stop", "nope")
    }
}
