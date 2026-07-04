package dev.sathwiky.zeruel.app.voice

import com.google.common.truth.Truth.assertThat
import dev.sathwiky.zeruel.core.model.Outcome
import dev.sathwiky.zeruel.core.model.TriggerType
import dev.sathwiky.zeruel.feature.assistant.AssistantEngine
import dev.sathwiky.zeruel.feature.assistant.AssistantReply
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Test

class VoiceAssistantBridgeTest {

    private class RecordingEngine : AssistantEngine {
        val triggers = mutableListOf<TriggerType>()
        override suspend fun handle(input: String, trigger: TriggerType): AssistantReply {
            triggers += trigger
            return AssistantReply("Done: $input", Outcome.COMPLETED)
        }
        override suspend fun confirm(plan: dev.sathwiky.zeruel.core.model.Plan, trigger: TriggerType): AssistantReply {
            triggers += trigger
            return AssistantReply("Confirmed", Outcome.COMPLETED)
        }
    }

    private class FakeSpeaker : Speaker {
        val spoken = mutableListOf<String>()
        override suspend fun speak(text: String) { spoken += text }
        override fun shutdown() {}
    }

    @Test fun `speaks the assistant reply for a transcript, triggered as VOICE`() = runTest {
        val transcripts = MutableSharedFlow<String>(extraBufferCapacity = 8)
        val engine = RecordingEngine()
        val speaker = FakeSpeaker()
        val job = launch { VoiceAssistantBridge(transcripts, engine, speaker).run() }
        testScheduler.runCurrent()

        transcripts.tryEmit("message Amma on whatsapp")
        testScheduler.advanceUntilIdle()

        assertThat(speaker.spoken).containsExactly("Done: message Amma on whatsapp")
        assertThat(engine.triggers).containsExactly(TriggerType.VOICE)
        job.cancel()
    }

    @Test fun `ignores blank transcripts`() = runTest {
        val transcripts = MutableSharedFlow<String>(extraBufferCapacity = 8)
        val engine = RecordingEngine()
        val speaker = FakeSpeaker()
        val job = launch { VoiceAssistantBridge(transcripts, engine, speaker).run() }
        testScheduler.runCurrent()

        transcripts.tryEmit("   ")
        testScheduler.advanceUntilIdle()

        assertThat(speaker.spoken).isEmpty()
        job.cancel()
    }
}
