package dev.sathwiky.zeruel.feature.memory.onnx

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.util.Log
import dev.sathwiky.zeruel.feature.memory.Embedder
import dev.sathwiky.zeruel.feature.memory.embed.EmbeddingMath
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.LongBuffer

/**
 * On-device embeddings via ONNX Runtime + MiniLM-L6-v2. Returns null when the model is absent.
 *
 * The ONNX session and the tokenizer's vocab are loaded once and cached: building a session parses
 * a ~23 MB model and the vocab is 30k lines, so doing that per call turned a full SMS index into
 * tens of minutes of pegged CPU. `session.run` is thread-safe, so the cached session is shared
 * across the indexer and query paths. A load failure is remembered so it isn't retried per call,
 * but a merely-absent model (still being provisioned) is not — so the first index after install works.
 */
class OnnxMiniLmEmbedder(
    private val models: MiniLmModelProvider,
    override val dimension: Int = 384,
) : Embedder {

    private val env: OrtEnvironment by lazy { OrtEnvironment.getEnvironment() }

    @Volatile private var session: OrtSession? = null
    @Volatile private var tokenizer: WordPieceTokenizer? = null
    @Volatile private var loadFailed = false
    private val lock = Any()

    override suspend fun isAvailable(): Boolean = models.isInstalled()

    private fun ensureReady(): Pair<OrtSession, WordPieceTokenizer>? {
        session?.let { s -> tokenizer?.let { t -> return s to t } }
        if (loadFailed) return null
        synchronized(lock) {
            session?.let { s -> tokenizer?.let { t -> return s to t } }
            if (loadFailed) return null
            val vocab = models.loadVocab() ?: return null // not installed yet — retry later, don't latch
            if (!models.modelFile.exists()) return null
            return try {
                val s = env.createSession(models.modelFile.absolutePath, OrtSession.SessionOptions())
                val t = WordPieceTokenizer(vocab)
                session = s
                tokenizer = t
                s to t
            } catch (t: Throwable) {
                loadFailed = true
                Log.w(TAG, "failed to load MiniLM model", t)
                null
            }
        }
    }

    override suspend fun embed(text: String): FloatArray? = withContext(Dispatchers.IO) {
        val (session, tokenizer) = ensureReady() ?: return@withContext null
        val enc = tokenizer.encode(text)
        val seq = enc.ids.size
        try {
            val shape = longArrayOf(1, seq.toLong())
            val ids = OnnxTensor.createTensor(env, LongBuffer.wrap(enc.ids), shape)
            val mask = OnnxTensor.createTensor(env, LongBuffer.wrap(enc.mask), shape)
            val types = OnnxTensor.createTensor(env, LongBuffer.wrap(LongArray(seq)), shape)
            try {
                val inputs = mapOf(
                    "input_ids" to ids,
                    "attention_mask" to mask,
                    "token_type_ids" to types,
                )
                session.run(inputs).use { results ->
                    @Suppress("UNCHECKED_CAST")
                    val last = (results[0].value as Array<Array<FloatArray>>)[0] // [seq][dim]
                    val pooled = EmbeddingMath.meanPool(last, IntArray(seq) { enc.mask[it].toInt() })
                    EmbeddingMath.l2Normalize(pooled)
                }
            } finally {
                ids.close()
                mask.close()
                types.close()
            }
        } catch (t: Throwable) {
            Log.w(TAG, "embedding failed", t)
            null
        }
    }

    private companion object {
        const val TAG = "OnnxMiniLm"
    }
}
