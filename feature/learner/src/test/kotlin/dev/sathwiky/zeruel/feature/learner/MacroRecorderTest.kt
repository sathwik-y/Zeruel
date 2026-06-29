package dev.sathwiky.zeruel.feature.learner

import com.google.common.truth.Truth.assertThat
import dev.sathwiky.zeruel.core.model.ActionStep
import org.junit.Test

class MacroRecorderTest {
    private val step1 = ActionStep("whatsapp", "open", emptyMap())
    private val step2 = ActionStep("whatsapp", "send_message", mapOf("to" to "Amma"))

    @Test fun `records steps and compiles a macro`() {
        val recorder = MacroRecorder()
        recorder.start()
        recorder.record(step1)
        recorder.record(step2)
        val macro = recorder.stop("greet amma")
        assertThat(macro).isNotNull()
        assertThat(macro!!.name).isEqualTo("greet amma")
        assertThat(macro.plan.intent).isEqualTo("greet amma")
        assertThat(macro.plan.steps).containsExactly(step1, step2).inOrder()
        assertThat(recorder.isRecording).isFalse()
    }

    @Test fun `stop without any steps returns null`() {
        val recorder = MacroRecorder()
        recorder.start()
        assertThat(recorder.stop("empty")).isNull()
    }

    @Test fun `record while not recording is ignored`() {
        val recorder = MacroRecorder()
        recorder.record(step1)
        assertThat(recorder.stop("x")).isNull()
    }

    @Test fun `cancel discards the captured steps`() {
        val recorder = MacroRecorder()
        recorder.start()
        recorder.record(step1)
        recorder.cancel()
        recorder.start()
        recorder.record(step2)
        val macro = recorder.stop("only second")
        assertThat(macro!!.plan.steps).containsExactly(step2)
    }
}
