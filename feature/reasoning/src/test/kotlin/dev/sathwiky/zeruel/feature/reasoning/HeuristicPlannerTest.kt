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

    @Test fun `extracts recipient after 'to' even with msg shorthand`() {
        val plan = HeuristicPlanner.plan("send a greeting msg to bhargav on whatsapp", catalog)!!
        assertThat(plan.steps.single().params["to"]).isEqualTo("Bhargav")
    }

    @Test fun `defaults a greeting body when the user asks for a greeting`() {
        val plan = HeuristicPlanner.plan("send a greeting msg to bhargav on whatsapp", catalog)!!
        assertThat(plan.steps.single().params["text"]).isNotEmpty()
    }

    @Test fun `parses 'tell Name that body' phrasing`() {
        val plan = HeuristicPlanner.plan("whatsapp tell Bhargav that hello", catalog)!!
        assertThat(plan.steps.single().params["to"]).isEqualTo("Bhargav")
        assertThat(plan.steps.single().params["text"]).isEqualTo("hello")
    }

    @Test fun `parses 'send body to Name' phrasing`() {
        val plan = HeuristicPlanner.plan("on whatsapp say hi to Bhargav", catalog)!!
        assertThat(plan.steps.single().params["to"]).isEqualTo("Bhargav")
        assertThat(plan.steps.single().params["text"]).isEqualTo("hi")
    }

    @Test fun `does not treat app word or messaging verb as the recipient`() {
        val plan = HeuristicPlanner.plan("whatsapp message Bhargav that hi", catalog)!!
        assertThat(plan.steps.single().params["to"]).isEqualTo("Bhargav")
    }

    @Test fun `strips trailing app name from the body`() {
        val plan = HeuristicPlanner.plan("message Mom that running late on whatsapp", catalog)!!
        assertThat(plan.steps.single().params["text"]).isEqualTo("running late")
    }

    @Test fun `uses the words after the recipient as the body when no marker is present`() {
        val plan = HeuristicPlanner.plan("whatsapp Bhargav good morning", catalog)!!
        assertThat(plan.steps.single().params["to"]).isEqualTo("Bhargav")
        assertThat(plan.steps.single().params["text"]).isEqualTo("good morning")
    }

    @Test fun `keeps the real content instead of defaulting to a canned greeting`() {
        val plan = HeuristicPlanner.plan("whatsapp tell mom hello I reached safely", catalog)!!
        assertThat(plan.steps.single().params["text"]).isEqualTo("hello I reached safely")
    }

    @Test fun `body after the recipient skips the app phrase`() {
        val plan = HeuristicPlanner.plan("message Bhargav on whatsapp I will be there in 10 minutes", catalog)!!
        assertThat(plan.steps.single().params["to"]).isEqualTo("Bhargav")
        assertThat(plan.steps.single().params["text"]).isEqualTo("I will be there in 10 minutes")
    }

    @Test fun `does not truncate a body that legitimately ends with to-someone`() {
        val plan = HeuristicPlanner.plan("tell bhargav on whatsapp that I gave the book to sam", catalog)!!
        assertThat(plan.steps.single().params["text"]).isEqualTo("I gave the book to sam")
    }

    @Test fun `does not mistake apostrophes for quotes`() {
        val plan = HeuristicPlanner.plan("whatsapp Bhargav it's John's phone", catalog)!!
        assertThat(plan.steps.single().params["text"]).isEqualTo("it's John's phone")
    }

    @Test fun `returns null rather than an unfillable plan when only the app is named`() {
        assertThat(HeuristicPlanner.plan("whatsapp", catalog)).isNull()
    }

    @Test fun `returns null when the recipient cannot be found`() {
        assertThat(HeuristicPlanner.plan("send something on whatsapp", catalog)).isNull()
    }
}
