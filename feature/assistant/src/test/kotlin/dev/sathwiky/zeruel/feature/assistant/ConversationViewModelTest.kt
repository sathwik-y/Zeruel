package dev.sathwiky.zeruel.feature.assistant

import com.google.common.truth.Truth.assertThat
import dev.sathwiky.zeruel.core.model.ActionStep
import dev.sathwiky.zeruel.core.model.Outcome
import dev.sathwiky.zeruel.core.model.Plan
import dev.sathwiky.zeruel.feature.assistant.ui.chat.ConversationViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test

class ConversationViewModelTest {
    @Before fun setUp() = Dispatchers.setMain(StandardTestDispatcher())
    @After fun tearDown() = Dispatchers.resetMain()

    private fun vm(engine: AssistantEngine, transcript: String = "") =
        ConversationViewModel(engine, FakeSpeechInput(transcript))

    @Test fun `send appends the user line then the assistant reply`() = runTest {
        val engine = FakeAssistantEngine(AssistantReply("Done.", Outcome.COMPLETED, "heuristic"))
        val vm = vm(engine)
        vm.send("order dosa")
        testScheduler.advanceUntilIdle()
        val msgs = vm.state.value.messages
        assertThat(msgs).hasSize(2)
        assertThat(msgs[0].fromUser).isTrue()
        assertThat(msgs[0].text).isEqualTo("order dosa")
        assertThat(msgs[1].fromUser).isFalse()
        assertThat(msgs[1].text).isEqualTo("Done.")
        assertThat(vm.state.value.isThinking).isFalse()
        assertThat(engine.lastInput).isEqualTo("order dosa")
    }

    @Test fun `blank input is ignored`() = runTest {
        val vm = vm(FakeAssistantEngine(AssistantReply("x", Outcome.COMPLETED)))
        vm.send("   ")
        testScheduler.advanceUntilIdle()
        assertThat(vm.state.value.messages).isEmpty()
    }

    @Test fun `listen transcribes then sends as a normal request`() = runTest {
        val engine = FakeAssistantEngine(AssistantReply("Done.", Outcome.COMPLETED))
        val vm = ConversationViewModel(engine, FakeSpeechInput("order dosa"))
        vm.listen()
        testScheduler.advanceUntilIdle()
        assertThat(vm.state.value.messages.map { it.text }).containsExactly("order dosa", "Done.").inOrder()
        assertThat(vm.state.value.isListening).isFalse()
        assertThat(engine.lastInput).isEqualTo("order dosa")
    }

    private val pendingPlan =
        Plan("send", listOf(ActionStep("whatsapp", "send_message", mapOf("to" to "Amma", "text" to "hi"))))

    @Test fun `gated action prompts then runs the confirmed plan`() = runTest {
        val engine = FakeAssistantEngine(
            firstReply = AssistantReply(
                "About to: whatsapp.send_message. Confirm to run.",
                Outcome.REQUIRES_MANUAL,
                pendingPlan = pendingPlan,
            ),
            confirmedReply = AssistantReply("Done.", Outcome.COMPLETED),
        )
        val vm = vm(engine)
        vm.send("message Amma on whatsapp")
        testScheduler.advanceUntilIdle()
        assertThat(vm.state.value.awaitingConfirmation).isTrue()
        assertThat(vm.state.value.messages.last().text).startsWith("About to")

        vm.confirmPending()
        testScheduler.advanceUntilIdle()
        assertThat(vm.state.value.awaitingConfirmation).isFalse()
        assertThat(vm.state.value.messages.last().text).isEqualTo("Done.")
        // The exact plan the user reviewed is what executes — not a re-plan.
        assertThat(engine.confirmCalled).isTrue()
        assertThat(engine.confirmedPlan).isEqualTo(pendingPlan)
    }

    @Test fun `typing yes while awaiting confirmation runs the plan`() = runTest {
        val engine = FakeAssistantEngine(
            firstReply = AssistantReply("About to: whatsapp.send_message. Confirm to run.", Outcome.REQUIRES_MANUAL, pendingPlan = pendingPlan),
            confirmedReply = AssistantReply("Done.", Outcome.COMPLETED),
        )
        val vm = vm(engine)
        vm.send("message Amma on whatsapp")
        testScheduler.advanceUntilIdle()
        vm.send("yes")
        testScheduler.advanceUntilIdle()
        assertThat(engine.confirmCalled).isTrue()
        assertThat(vm.state.value.messages.last().text).isEqualTo("Done.")
    }

    @Test fun `cancel clears the pending confirmation`() = runTest {
        val engine = FakeAssistantEngine(
            AssistantReply("About to: whatsapp.send_message. Confirm to run.", Outcome.REQUIRES_MANUAL, pendingPlan = pendingPlan),
        )
        val vm = vm(engine)
        vm.send("message Amma on whatsapp")
        testScheduler.advanceUntilIdle()
        vm.cancelPending()
        assertThat(vm.state.value.awaitingConfirmation).isFalse()
        assertThat(vm.state.value.messages.last().text).isEqualTo("Cancelled.")
    }
}
