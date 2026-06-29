package dev.sathwiky.zeruel.feature.voice

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test

class VoicePipelineTest {
    @Test fun `emits transcript after wake word`() = runTest {
        val pipeline = VoicePipeline(FakeHotword(fires = 1), FakeStt("reorder my dosa"))
        backgroundScope.launch { pipeline.run() }
        assertThat(pipeline.transcripts.first()).isEqualTo("reorder my dosa")
    }

    @Test fun `starts idle then listens for hotword`() = runTest {
        val pipeline = VoicePipeline(FakeHotword(fires = 0), FakeStt("x"))
        assertThat(pipeline.state.value).isEqualTo(VoiceState.IDLE)
        backgroundScope.launch { pipeline.run() }
        runCurrent()
        assertThat(pipeline.state.value).isEqualTo(VoiceState.LISTENING_FOR_HOTWORD)
    }

    @Test fun `blank transcripts are not emitted`() = runTest {
        val pipeline = VoicePipeline(FakeHotword(fires = 2), FakeStt(""))
        backgroundScope.launch { pipeline.run() }
        runCurrent()
        assertThat(pipeline.transcripts.replayCache).isEmpty()
    }
}
