package dev.sathwiky.zeruel.feature.reasoning.llm

import android.content.Context
import com.google.ai.edge.aicore.GenerativeModel
import com.google.ai.edge.aicore.generationConfig

/**
 * On-device Gemini Nano via AICore. Reports [LlmResult.Unavailable] (so the Planner falls back to
 * the deterministic heuristic) whenever AICore/Nano isn't provisioned on the device or generation
 * fails. Strictly on-device — no network involved.
 */
class AiCoreLlmEngine(private val appContext: Context) : LlmEngine {
    override val name = "gemini-nano-aicore"

    private fun newModel(): GenerativeModel = GenerativeModel(
        generationConfig {
            context = appContext.applicationContext
            temperature = 0.2f
            topK = 16
            maxOutputTokens = 1024
        },
    )

    override suspend fun isAvailable(): Boolean = runCatching {
        val model = newModel()
        try {
            model.prepareInferenceEngine()
            true
        } finally {
            model.close()
        }
    }.getOrDefault(false)

    override suspend fun generate(prompt: String): LlmResult {
        val model = runCatching { newModel() }
            .getOrElse { return LlmResult.Unavailable(it.message ?: "init failed") }
        return try {
            val text = model.generateContent(prompt).text
            if (text.isNullOrBlank()) LlmResult.Unavailable("empty response") else LlmResult.Text(text)
        } catch (t: Throwable) {
            LlmResult.Unavailable(t.message ?: "aicore generation failed")
        } finally {
            runCatching { model.close() }
        }
    }
}
