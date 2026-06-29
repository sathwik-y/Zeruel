package dev.sathwiky.zeruel.feature.assistant

import com.google.common.truth.Truth.assertThat
import dev.sathwiky.zeruel.core.model.Outcome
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

    @Test fun `send appends the user line then the assistant reply`() = runTest {
        val engine = FakeAssistantEngine(AssistantReply("Done.", Outcome.COMPLETED, "heuristic"))
        val vm = ConversationViewModel(engine)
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
        val vm = ConversationViewModel(FakeAssistantEngine(AssistantReply("x", Outcome.COMPLETED)))
        vm.send("   ")
        testScheduler.advanceUntilIdle()
        assertThat(vm.state.value.messages).isEmpty()
    }

    @Test fun `gated action prompts then runs on confirm`() = runTest {
        val engine = FakeAssistantEngine(
            firstReply = AssistantReply("About to: whatsapp.send_message. Confirm to run.", Outcome.REQUIRES_MANUAL),
            confirmedReply = AssistantReply("Done.", Outcome.COMPLETED),
        )
        val vm = ConversationViewModel(engine)
        vm.send("message Amma on whatsapp")
        testScheduler.advanceUntilIdle()
        assertThat(vm.state.value.awaitingConfirmation).isTrue()
        assertThat(vm.state.value.messages.last().text).startsWith("About to")

        vm.confirmPending()
        testScheduler.advanceUntilIdle()
        assertThat(vm.state.value.awaitingConfirmation).isFalse()
        assertThat(vm.state.value.messages.last().text).isEqualTo("Done.")
        assertThat(engine.lastConfirmed).isTrue()
    }

    @Test fun `cancel clears the pending confirmation`() = runTest {
        val engine = FakeAssistantEngine(
            AssistantReply("About to: whatsapp.send_message. Confirm to run.", Outcome.REQUIRES_MANUAL),
        )
        val vm = ConversationViewModel(engine)
        vm.send("message Amma on whatsapp")
        testScheduler.advanceUntilIdle()
        vm.cancelPending()
        assertThat(vm.state.value.awaitingConfirmation).isFalse()
        assertThat(vm.state.value.messages.last().text).isEqualTo("Cancelled.")
    }
}
