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

    @Test fun `extracts the json object from surrounding chatter`() {
        val raw = "Here is the plan you asked for:\n" +
            """{"intent":"msg","steps":[{"skill":"whatsapp","action":"send_message","params":{"to":"Mom","text":"hi"}}]}""" +
            "\nLet me know if you need anything else!"
        val result = PlanParser.parse(raw, catalog)
        assertThat(result).isInstanceOf(PlanParseResult.Parsed::class.java)
        assertThat((result as PlanParseResult.Parsed).plan.steps[0].params["to"]).isEqualTo("Mom")
    }

    @Test fun `rejects a plan when any step is unrecognised`() {
        val json = """{"intent":"x","steps":[""" +
            """{"skill":"whatsapp","action":"send_message","params":{"to":"Mom","text":"hi"}},""" +
            """{"skill":"tinder","action":"swipe","params":{}}]}"""
        assertThat(PlanParser.parse(json, catalog)).isInstanceOf(PlanParseResult.Invalid::class.java)
    }

    @Test fun `matches skill and action names case-insensitively`() {
        val json = """{"intent":"x","steps":[{"skill":"WhatsApp","action":"Send_Message","params":{"to":"Mom","text":"hi"}}]}"""
        val result = PlanParser.parse(json, catalog)
        assertThat(result).isInstanceOf(PlanParseResult.Parsed::class.java)
        assertThat((result as PlanParseResult.Parsed).plan.steps[0].action).isEqualTo("send_message")
    }

    @Test fun `tolerates non-string param values`() {
        val json = """{"intent":"x","steps":[{"skill":"whatsapp","action":"send_message","params":{"to":"Mom","text":42}}]}"""
        val result = PlanParser.parse(json, catalog)
        assertThat(result).isInstanceOf(PlanParseResult.Parsed::class.java)
        assertThat((result as PlanParseResult.Parsed).plan.steps[0].params["text"]).isEqualTo("42")
    }

    @Test fun `tolerates uppercase code fences`() {
        val raw = "```JSON\n" +
            """{"intent":"x","steps":[{"skill":"whatsapp","action":"send_message","params":{"to":"Mom","text":"hi"}}]}""" +
            "\n```"
        assertThat(PlanParser.parse(raw, catalog)).isInstanceOf(PlanParseResult.Parsed::class.java)
    }
}
