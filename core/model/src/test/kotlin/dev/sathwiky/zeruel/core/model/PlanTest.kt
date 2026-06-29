package dev.sathwiky.zeruel.core.model

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class PlanTest {
    @Test fun `single-step plan is not multi-step`() {
        val plan = Plan(
            intent = "reorder my last Swiggy dosa",
            steps = listOf(ActionStep(skill = "swiggy", action = "reorder_last", params = emptyMap())),
        )
        assertThat(plan.isMultiStep).isFalse()
        assertThat(plan.steps).hasSize(1)
    }

    @Test fun `multi-step plan is detected`() {
        val plan = Plan(
            intent = "reorder dosa and tell mom I'm late",
            steps = listOf(
                ActionStep("swiggy", "reorder_last", emptyMap()),
                ActionStep("whatsapp", "send_message", mapOf("to" to "Mom", "text" to "running late")),
            ),
        )
        assertThat(plan.isMultiStep).isTrue()
        assertThat(plan.steps[1].params["to"]).isEqualTo("Mom")
    }

    @Test fun `trust levels are ordered ask-every-time lowest`() {
        assertThat(TrustLevel.ASK_EVERY_TIME.ordinal).isEqualTo(0)
        assertThat(TrustLevel.AUTO_REMOTE.ordinal).isEqualTo(3)
    }
}
