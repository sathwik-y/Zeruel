package dev.sathwiky.zeruel.feature.reasoning

import com.google.common.truth.Truth.assertThat
import dev.sathwiky.zeruel.feature.reasoning.catalog.ActionInfo
import dev.sathwiky.zeruel.feature.reasoning.catalog.SkillInfo
import dev.sathwiky.zeruel.feature.reasoning.plan.PlanParseResult
import dev.sathwiky.zeruel.feature.reasoning.plan.PlanParser
import org.junit.Test

class PlanParserTest {
    private val catalog = listOf(
        SkillInfo("whatsapp", "WhatsApp", listOf(ActionInfo("send_message", listOf("to", "text")))),
    )

    @Test fun `parses a valid single-step plan`() {
        val json = """{"intent":"msg mom","steps":[{"skill":"whatsapp","action":"send_message","params":{"to":"Mom","text":"hi"}}]}"""
        val result = PlanParser.parse(json, catalog)
        assertThat(result).isInstanceOf(PlanParseResult.Parsed::class.java)
        val plan = (result as PlanParseResult.Parsed).plan
        assertThat(plan.steps).hasSize(1)
        assertThat(plan.steps[0].params["to"]).isEqualTo("Mom")
    }

    @Test fun `drops steps with unknown skill`() {
        val json = """{"intent":"x","steps":[{"skill":"tinder","action":"swipe","params":{}}]}"""
        assertThat(PlanParser.parse(json, catalog)).isInstanceOf(PlanParseResult.Invalid::class.java)
    }

    @Test fun `tolerates markdown code fences around json`() {
        val json = "```json\n{\"intent\":\"x\",\"steps\":[{\"skill\":\"whatsapp\",\"action\":\"send_message\",\"params\":{}}]}\n```"
        assertThat(PlanParser.parse(json, catalog)).isInstanceOf(PlanParseResult.Parsed::class.java)
    }

    @Test fun `returns Invalid on malformed json`() {
        assertThat(PlanParser.parse("not json", catalog)).isInstanceOf(PlanParseResult.Invalid::class.java)
    }
}
