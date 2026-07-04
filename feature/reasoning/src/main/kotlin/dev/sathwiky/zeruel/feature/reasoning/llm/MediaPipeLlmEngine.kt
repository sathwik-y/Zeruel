package dev.sathwiky.zeruel.feature.reasoning.llm

import android.content.Context
import android.util.Log
import com.google.mediapipe.tasks.genai.llminference.LlmInference
import com.google.mediapipe.tasks.genai.llminference.LlmInference.LlmInferenceOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

/**
 * On-device LLM via MediaPipe LLM Inference, running a small instruct model (Qwen2.5-0.5B) bundled
 * with the app. Unlike AICore/Gemini Nano this needs no device allowlist — it runs on any modern
 * Android phone. Strictly on-device, no network.
 *
 * The model is loaded lazily and cached: the first call pays the load cost (the model is ~0.5 GB),
 * subsequent calls reuse the session. A missing model file is NOT treated as permanent — the
 * bundled model is copied out of the APK asynchronously on first launch, so the file can appear
 * (or finish growing) after the first command. Only a genuine load failure of that exact file is
 * remembered, so a broken file isn't re-loaded on every command but a replaced file is retried.
 */
class MediaPipeLlmEngine(
    private val context: Context,
    private val modelPath: String,
    private val maxTokens: Int = 1024,
) : LlmEngine {
    override val name = "qwen2.5-0.5b-mediapipe"

    @Volatile private var inference: LlmInference? = null
    @Volatile private var failedForLength = -1L
    private val generateMutex = Mutex()

    private fun ensureLoaded(): LlmInference? {
        inference?.let { return it }
        synchronized(this) {
            inference?.let { return it }
            val file = File(modelPath)
            if (!file.exists() || file.length() < MIN_MODEL_BYTES) return null
            if (file.length() == failedForLength) return null
            return try {
                val options = LlmInferenceOptions.builder()
                    .setModelPath(modelPath)
                    .setMaxTokens(maxTokens)
                    .build()
                LlmInference.createFromOptions(context, options).also {
                    inference = it
                    Log.i(TAG, "loaded ${file.length()} byte model from $modelPath")
                }
            } catch (t: Throwable) {
                failedForLength = file.length()
                Log.w(TAG, "failed to load model at $modelPath (${file.length()} bytes)", t)
                null
            }
        }
    }

    override suspend fun isAvailable(): Boolean = withContext(Dispatchers.IO) { ensureLoaded() != null }

    override suspend fun generate(prompt: String): LlmResult = withContext(Dispatchers.IO) {
        val engine = ensureLoaded() ?: return@withContext LlmResult.Unavailable("model not installed")
        try {
            // MediaPipe generateResponse is not re-entrant; voice and chat can race here.
            val raw = generateMutex.withLock { engine.generateResponse(chatml(prompt)) }
            val text = raw?.substringBefore(IM_END)?.trim()
            if (text.isNullOrBlank()) LlmResult.Unavailable("empty response") else LlmResult.Text(text)
        } catch (c: CancellationException) {
            throw c
        } catch (t: Throwable) {
            Log.w(TAG, "generation failed", t)
            LlmResult.Unavailable(t.message ?: "mediapipe generation failed")
        }
    }

    /**
     * Qwen2.5 is chat-tuned on the ChatML template; MediaPipe's generateResponse applies no
     * template of its own, so a raw prompt makes the model behave like a base completer (rambles,
     * never emits a stop token, burns the whole token budget). Wrap explicitly.
     */
    private fun chatml(prompt: String): String =
        "<|im_start|>system\nYou are a helpful assistant.<|im_end|>\n" +
            "<|im_start|>user\n$prompt<|im_end|>\n" +
            "<|im_start|>assistant\n"

    private companion object {
        const val TAG = "MediaPipeLlm"
        const val IM_END = "<|im_end|>"

        // A real .task model is hundreds of MB; guard against a truncated/missing file.
        const val MIN_MODEL_BYTES = 100_000_000L
    }
}
