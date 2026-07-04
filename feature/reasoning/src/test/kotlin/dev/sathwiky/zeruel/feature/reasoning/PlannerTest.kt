package dev.sathwiky.zeruel.feature.reasoning

import com.google.common.truth.Truth.assertThat
import dev.sathwiky.zeruel.feature.reasoning.catalog.ActionInfo
import dev.sathwiky.zeruel.feature.reasoning.catalog.SkillInfo
import dev.sathwiky.zeruel.feature.reasoning.llm.LlmEngine
import dev.sathwiky.zeruel.feature.reasoning.llm.LlmResult
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.runTest
import org.junit.Test

class PlannerTest {
    private val catalog = listOf(
        SkillInfo("whatsapp", "WhatsApp", listOf(ActionInfo("send_message", listOf("to", "text")))),
    )

    @Test fun `uses the llm plan when valid`() = runTest {
        val json = """{"intent":"msg","steps":[{"skill":"whatsapp","action":"send_message","params":{"to":"Mom","text":"hi"}}]}"""
        val planner = Planner(FakeLlmEngine(available = true, response = LlmResult.Text(json)))
        val outcome = planner.plan("message mom hi", catalog, emptyList())
        assertThat(outcome).isInstanceOf(PlanOutcome.Planned::class.java)
        assertThat((outcome as PlanOutcome.Planned).source).isEqualTo("fake")
    }

    @Test fun `falls back to heuristic when engine unavailable`() = runTest {
        val planner = Planner(FakeLlmEngine(available = false))
        val outcome = planner.plan("message Mom on whatsapp that I am late", catalog, emptyList())
        assertThat(outcome).isInstanceOf(PlanOutcome.Planned::class.java)
        assertThat((outcome as PlanOutcome.Planned).source).isEqualTo("heuristic")
    }

    @Test fun `falls back to heuristic when llm output is invalid`() = runTest {
        val planner = Planner(FakeLlmEngine(available = true, response = LlmResult.Text("garbage")))
        val outcome = planner.plan("message Mom on whatsapp that I am late", catalog, emptyList())
        assertThat(outcome).isInstanceOf(PlanOutcome.Planned::class.java)
    }

    @Test fun `asks for clarification when nothing matches`() = runTest {
        val planner = Planner(FakeLlmEngine(available = false))
        val outcome = planner.plan("what is the weather", catalog, emptyList())
        assertThat(outcome).isInstanceOf(PlanOutcome.NeedsClarification::class.java)
    }

    @Test fun `falls back to the heuristic when the llm exceeds its time budget`() = runTest {
        val slowEngine = object : LlmEngine {
            override val name = "slow"
            override suspend fun isAvailable() = true
            override suspend fun generate(prompt: String): LlmResult {
                awaitCancellation() // a hung model must not hang the assistant
            }
        }
        val planner = Planner(slowEngine)
        val outcome = planner.plan("message Mom on whatsapp that I am late", catalog, emptyList())
        assertThat(outcome).isInstanceOf(PlanOutcome.Planned::class.java)
        assertThat((outcome as PlanOutcome.Planned).source).isEqualTo("heuristic")
    }

    @Test fun `asks for clarification when a skill matches but the details cannot be filled`() = runTest {
        val planner = Planner(FakeLlmEngine(available = false))
        val outcome = planner.plan("whatsapp", catalog, emptyList())
        assertThat(outcome).isInstanceOf(PlanOutcome.NeedsClarification::class.java)
    }
}
