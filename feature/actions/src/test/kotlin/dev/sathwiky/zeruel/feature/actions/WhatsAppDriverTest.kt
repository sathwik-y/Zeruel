package dev.sathwiky.zeruel.feature.actions

import com.google.common.truth.Truth.assertThat
import dev.sathwiky.zeruel.core.model.ActionResult
import dev.sathwiky.zeruel.feature.actions.driver.builtin.WhatsAppDriver
import kotlinx.coroutines.test.runTest
import org.junit.Test

class WhatsAppDriverTest {
    @Test fun `send_message launches whatsapp, opens contact and sends`() = runTest {
        val fake = FakeAccessibilityController()
        val result = WhatsAppDriver().execute(
            action = "send_message",
            params = mapOf("to" to "Mom", "text" to "running late"),
            controller = fake,
        )
        assertThat(result).isInstanceOf(ActionResult.Success::class.java)
        assertThat(fake.calls).contains("launchApp:com.whatsapp")
        assertThat(fake.calls.any { it.contains("running late") }).isTrue()
    }

    @Test fun `unknown action returns Failure`() = runTest {
        val result = WhatsAppDriver().execute("teleport", emptyMap(), FakeAccessibilityController())
        assertThat(result).isInstanceOf(ActionResult.Failure::class.java)
    }

    @Test fun `secure surface blocks the send`() = runTest {
        val result = WhatsAppDriver().execute(
            "send_message",
            mapOf("to" to "Mom", "text" to "hi"),
            FakeAccessibilityController(secure = true),
        )
        assertThat(result).isInstanceOf(ActionResult.RequiresManual::class.java)
    }

    @Test fun `a missing node failure reports what is on screen`() = runTest {
        val fake = FakeAccessibilityController(nodesPresent = false)
        val result = WhatsAppDriver().execute(
            "send_message",
            mapOf("to" to "Mom", "text" to "hi"),
            fake,
        )
        assertThat(result).isInstanceOf(ActionResult.Failure::class.java)
        // The failure carries a snapshot of the real screen so selectors can be pinned on-device.
        assertThat((result as ActionResult.Failure).error).contains("fake-screen")
        assertThat(fake.calls).contains("snapshotText")
    }

    @Test fun `does not report success when a tap fails`() = runTest {
        val fake = FakeAccessibilityController(clickFails = true)
        val result = WhatsAppDriver().execute(
            "send_message",
            mapOf("to" to "Mom", "text" to "hi"),
            fake,
        )
        // A silent false "sent" would be written to the trust ledger — never allowed.
        assertThat(result).isInstanceOf(ActionResult.Failure::class.java)
    }

    @Test fun `does not report success when typing fails`() = runTest {
        val fake = FakeAccessibilityController(setTextFails = true)
        val result = WhatsAppDriver().execute(
            "send_message",
            mapOf("to" to "Mom", "text" to "hi"),
            fake,
        )
        assertThat(result).isInstanceOf(ActionResult.Failure::class.java)
    }

    @Test fun `fails clearly when whatsapp is not installed`() = runTest {
        val fake = FakeAccessibilityController(launchFails = true)
        val result = WhatsAppDriver().execute(
            "send_message",
            mapOf("to" to "Mom", "text" to "hi"),
            fake,
        )
        assertThat(result).isInstanceOf(ActionResult.Failure::class.java)
    }

    @Test fun `selects the contact from the results, not the search field`() = runTest {
        val fake = FakeAccessibilityController()
        WhatsAppDriver().execute("send_message", mapOf("to" to "Mom", "text" to "hi"), fake)
        // The step that opens the conversation must exclude the search input (an EditText),
        // otherwise it clicks the search box (whose text is now "Mom") and never opens the chat.
        val contactLookup = fake.calls.first { it.startsWith("findNode") && it.contains("text=Mom") }
        assertThat(contactLookup).contains("excludeClassName=EditText")
    }

    @Test fun `recovers when whatsapp resumes inside a chat by backing out to the list`() = runTest {
        // Search affordance is hidden (resumed mid-conversation) until the driver presses BACK.
        val fake = FakeAccessibilityController(hideSearchUntilBack = true)
        val result = WhatsAppDriver().execute(
            "send_message",
            mapOf("to" to "Mom", "text" to "hi"),
            fake,
        )
        assertThat(result).isInstanceOf(ActionResult.Success::class.java)
        assertThat(fake.calls).contains("global:BACK")
    }
}
