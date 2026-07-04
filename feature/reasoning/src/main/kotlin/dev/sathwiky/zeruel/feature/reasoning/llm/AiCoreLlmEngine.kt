package dev.sathwiky.zeruel.feature.reasoning.llm

import android.content.Context
import android.util.Log
import com.google.ai.edge.aicore.GenerativeModel
import com.google.ai.edge.aicore.generationConfig
import kotlinx.coroutines.CancellationException

/**
 * On-device Gemini Nano via AICore. Reports [LlmResult.Unavailable] (so the Planner falls back to
 * the deterministic heuristic) whenever AICore/Nano isn't provisioned on the device or generation
 * fails. Strictly on-device — no network involved.
 */
class AiCoreLlmEngine(private val appContext: Context) : LlmEngine {
    override val name = "gemini-nano-aicore"

    /**
     * Probing availability spins up (and tears down) a whole inference engine; on devices without
     * Nano that work would otherwise be re-done on every command, so the answer is cached for the
     * process lifetime. Nano provisioning states don't flip mid-session in practice.
     */
    @Volatile private var cachedAvailable: Boolean? = null

    private fun newModel(): GenerativeModel = GenerativeModel(
        generationConfig {
            context = appContext.applicationContext
            temperature = 0.2f
            topK = 16
            maxOutputTokens = 1024
        },
    )

    override suspend fun isAvailable(): Boolean {
        cachedAvailable?.let { return it }
        val available = try {
            val model = newModel()
            try {
                model.prepareInferenceEngine()
                true
            } finally {
                model.close()
            }
        } catch (c: CancellationException) {
            throw c
        } catch (t: Throwable) {
            Log.i(TAG, "AICore unavailable: ${t.message}")
            false
        }
        cachedAvailable = available
        return available
    }

    override suspend fun generate(prompt: String): LlmResult {
        val model = runCatching { newModel() }
            .getOrElse { return LlmResult.Unavailable(it.message ?: "init failed") }
        return try {
            val text = model.generateContent(prompt).text
            if (text.isNullOrBlank()) LlmResult.Unavailable("empty response") else LlmResult.Text(text)
        } catch (c: CancellationException) {
            throw c
        } catch (t: Throwable) {
            Log.w(TAG, "generation failed", t)
            LlmResult.Unavailable(t.message ?: "aicore generation failed")
        } finally {
            runCatching { model.close() }
        }
    }

    private companion object {
        const val TAG = "AiCoreLlm"
    }
}
