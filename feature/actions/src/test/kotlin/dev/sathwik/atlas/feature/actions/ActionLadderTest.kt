package dev.sathwik.atlas.feature.actions

import com.google.common.truth.Truth.assertThat
import dev.sathwik.atlas.core.model.ActionResult
import dev.sathwik.atlas.core.model.ActionStep
import dev.sathwik.atlas.feature.actions.driver.DriverRegistry
import dev.sathwik.atlas.feature.actions.driver.builtin.WhatsAppDriver
import dev.sathwik.atlas.feature.actions.ladder.ActionLadder
import kotlinx.coroutines.test.runTest
import org.junit.Test

class ActionLadderTest {
    private fun registry() = DriverRegistry(setOf(WhatsAppDriver()))

    @Test fun `dispatches to the matching driver and succeeds`() = runTest {
        val ladder = ActionLadder(registry(), { FakeAccessibilityController() })
        val result = ladder.execute(
            ActionStep("whatsapp", "send_message", mapOf("to" to "Mom", "text" to "hi")),
        )
        assertThat(result).isInstanceOf(ActionResult.Success::class.java)
    }

    @Test fun `unknown skill returns Failure`() = runTest {
        val ladder = ActionLadder(registry(), { FakeAccessibilityController() })
        val result = ladder.execute(ActionStep("tinder", "swipe", emptyMap()))
        assertThat(result).isInstanceOf(ActionResult.Failure::class.java)
    }

    @Test fun `null controller returns Failure`() = runTest {
        val ladder = ActionLadder(registry(), { null })
        val result = ladder.execute(ActionStep("whatsapp", "send_message", mapOf("to" to "A", "text" to "b")))
        assertThat(result).isInstanceOf(ActionResult.Failure::class.java)
    }
}
