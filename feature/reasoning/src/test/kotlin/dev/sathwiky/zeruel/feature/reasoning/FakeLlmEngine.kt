package dev.sathwiky.zeruel.feature.reasoning

import dev.sathwiky.zeruel.feature.reasoning.llm.LlmEngine
import dev.sathwiky.zeruel.feature.reasoning.llm.LlmResult

class FakeLlmEngine(
    private val available: Boolean = true,
    private val response: LlmResult = LlmResult.Text("{}"),
) : LlmEngine {
    override val name = "fake"
    override suspend fun isAvailable(): Boolean = available
    override suspend fun generate(prompt: String): LlmResult = response
}
