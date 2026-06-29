package dev.sathwiky.zeruel.app.voice

import dev.sathwiky.zeruel.core.model.TriggerType
import dev.sathwiky.zeruel.feature.assistant.AssistantEngine
import kotlinx.coroutines.flow.Flow

/**
 * The voice coordinator: collects spoken transcripts from the voice pipeline, runs each through the
 * assistant as a VOICE-triggered request, and speaks the reply. Lives in :app so :feature:voice and
 * :feature:assistant stay decoupled (only :feature:assistant crosses to other features).
 */
class VoiceAssistantBridge(
    private val transcripts: Flow<String>,
    private val engine: AssistantEngine,
    private val speaker: Speaker,
) {
    suspend fun run() {
        transcripts.collect { transcript ->
            val text = transcript.trim()
            if (text.isEmpty()) return@collect
            val reply = runCatching { engine.handle(text, TriggerType.VOICE) }.getOrNull() ?: return@collect
            speaker.speak(reply.message)
        }
    }
}
