package dev.sathwiky.zeruel.feature.actions

import com.google.common.truth.Truth.assertThat
import dev.sathwiky.zeruel.core.model.ActionResult
import dev.sathwiky.zeruel.core.model.ActionStep
import dev.sathwiky.zeruel.core.model.Tier
import dev.sathwiky.zeruel.feature.actions.driver.DriverRegistry
import dev.sathwiky.zeruel.feature.actions.driver.builtin.WhatsAppDriver
import dev.sathwiky.zeruel.feature.actions.ladder.ActionLadder
import dev.sathwiky.zeruel.feature.actions.ladder.DormantTierAdapter
import dev.sathwiky.zeruel.feature.actions.ladder.TierAdapter
import kotlinx.coroutines.test.runTest
import org.junit.Test

class TieredLadderTest {
    private class FakeTier(
        override val tier: Tier,
        private val available: Boolean,
        private val result: ActionResult?,
    ) : TierAdapter {
        override suspend fun isAvailable(): Boolean = available
        override suspend fun execute(step: ActionStep): ActionResult? = result
    }

    private fun registry() = DriverRegistry(setOf(WhatsAppDriver()))
    private val sendStep = ActionStep("whatsapp", "send_message", mapOf("to" to "Mom", "text" to "hi"))

    @Test fun `tier-1 handles the step when available, skipping the driver`() = runTest {
        val tier1 = FakeTier(Tier.APPFUNCTIONS, available = true, result = ActionResult.Success(Tier.APPFUNCTIONS, 1L))
        val ladder = ActionLadder(registry(), { FakeAccessibilityController() }, tier1 = tier1)
        val result = ladder.execute(sendStep)
        assertThat(result).isInstanceOf(ActionResult.Success::class.java)
        assertThat(result.tier).isEqualTo(Tier.APPFUNCTIONS)
    }

    @Test fun `falls to tier-2 driver when tier-1 is dormant`() = runTest {
        val ladder = ActionLadder(registry(), { FakeAccessibilityController() })
        val result = ladder.execute(sendStep)
        assertThat(result).isInstanceOf(ActionResult.Success::class.java)
        assertThat(result.tier).isEqualTo(Tier.ACCESSIBILITY)
    }

    @Test fun `falls to tier-3 vision when tier-2 fails and vision is available`() = runTest {
        val tier3 = FakeTier(Tier.VISION, available = true, result = ActionResult.Success(Tier.VISION, 2L))
        val ladder = ActionLadder(
            registry(),
            { FakeAccessibilityController() },
            tier1 = DormantTierAdapter(Tier.APPFUNCTIONS),
            tier3 = tier3,
        )
        // unknown skill → tier-2 Failure → tier-3 takes over
        val result = ladder.execute(ActionStep("tinder", "swipe", emptyMap()))
        assertThat(result).isInstanceOf(ActionResult.Success::class.java)
        assertThat(result.tier).isEqualTo(Tier.VISION)
    }
}
