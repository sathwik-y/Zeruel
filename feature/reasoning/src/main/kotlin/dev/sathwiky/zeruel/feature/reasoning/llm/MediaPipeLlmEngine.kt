package dev.sathwiky.zeruel.feature.reasoning.llm

import android.content.Context
import com.google.mediapipe.tasks.genai.llminference.LlmInference
import com.google.mediapipe.tasks.genai.llminference.LlmInference.LlmInferenceOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * On-device LLM via MediaPipe LLM Inference, running a small instruct model (Qwen2.5-0.5B) bundled
 * with the app. Unlike AICore/Gemini Nano this needs no device allowlist — it runs on any modern
 * Android phone. Strictly on-device, no network.
 *
 * The model is loaded lazily and cached: the first call pays the load cost (the model is ~0.5 GB),
 * subsequent calls reuse the session. If the model file is absent (e.g. a build without the bundled
 * asset) or the engine can't initialise, it reports unavailable so the [Planner] falls back to
 * AICore and then the deterministic heuristic — it never crashes the app.
 */
class MediaPipeLlmEngine(
    private val context: Context,
    private val modelPath: String,
    private val maxTokens: Int = 1024,
) : LlmEngine {
    override val name = "qwen2.5-0.5b-mediapipe"

    @Volatile private var inference: LlmInference? = null
    @Volatile private var failed = false

    private fun ensureLoaded(): LlmInference? {
        inference?.let { return it }
        if (failed) return null
        synchronized(this) {
            inference?.let { return it }
            if (failed) return null
            val file = File(modelPath)
            if (!file.exists() || file.length() < MIN_MODEL_BYTES) {
                failed = true
                return null
            }
            return try {
                val options = LlmInferenceOptions.builder()
                    .setModelPath(modelPath)
                    .setMaxTokens(maxTokens)
                    .build()
                LlmInference.createFromOptions(context, options).also { inference = it }
            } catch (t: Throwable) {
                failed = true
                null
            }
        }
    }

    override suspend fun isAvailable(): Boolean = withContext(Dispatchers.IO) { ensureLoaded() != null }

    override suspend fun generate(prompt: String): LlmResult = withContext(Dispatchers.IO) {
        val engine = ensureLoaded() ?: return@withContext LlmResult.Unavailable("model not installed")
        try {
            val text = engine.generateResponse(prompt)
            if (text.isNullOrBlank()) LlmResult.Unavailable("empty response") else LlmResult.Text(text)
        } catch (t: Throwable) {
            LlmResult.Unavailable(t.message ?: "mediapipe generation failed")
        }
    }

    private companion object {
        // A real .task model is hundreds of MB; guard against a truncated/missing file.
        const val MIN_MODEL_BYTES = 100_000_000L
    }
}
