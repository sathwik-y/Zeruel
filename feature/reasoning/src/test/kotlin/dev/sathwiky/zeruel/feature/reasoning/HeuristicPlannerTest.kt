package dev.sathwiky.zeruel.feature.reasoning

import com.google.common.truth.Truth.assertThat
import dev.sathwiky.zeruel.feature.reasoning.catalog.ActionInfo
import dev.sathwiky.zeruel.feature.reasoning.catalog.SkillInfo
import dev.sathwiky.zeruel.feature.reasoning.plan.HeuristicPlanner
import org.junit.Test

class HeuristicPlannerTest {
    private val catalog = listOf(
        SkillInfo("whatsapp", "WhatsApp", listOf(ActionInfo("send_message", listOf("to", "text")))),
    )

    @Test fun `maps a whatsapp message intent`() {
        val plan = HeuristicPlanner.plan("message Mom on whatsapp that I am running late", catalog)
        assertThat(plan).isNotNull()
        assertThat(plan!!.steps.single().skill).isEqualTo("whatsapp")
        assertThat(plan.steps.single().action).isEqualTo("send_message")
    }

    @Test fun `extracts recipient and message text`() {
        val plan = HeuristicPlanner.plan("message Mom on whatsapp that I am late", catalog)!!
        assertThat(plan.steps.single().params["to"]).isEqualTo("Mom")
        assertThat(plan.steps.single().params["text"]).contains("late")
    }

    @Test fun `returns null when no skill keyword present`() {
        assertThat(HeuristicPlanner.plan("what is the meaning of life", catalog)).isNull()
    }
}
