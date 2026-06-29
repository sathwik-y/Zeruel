package dev.sathwiky.zeruel.feature.memory.onnx

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import dev.sathwiky.zeruel.feature.memory.Embedder
import dev.sathwiky.zeruel.feature.memory.embed.EmbeddingMath
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.LongBuffer

/** On-device embeddings via ONNX Runtime + MiniLM-L6-v2. Returns null when the model is absent. */
class OnnxMiniLmEmbedder(
    private val models: MiniLmModelProvider,
    override val dimension: Int = 384,
) : Embedder {

    private val env: OrtEnvironment by lazy { OrtEnvironment.getEnvironment() }

    override suspend fun isAvailable(): Boolean = models.isInstalled()

    override suspend fun embed(text: String): FloatArray? = withContext(Dispatchers.IO) {
        val vocab = models.loadVocab() ?: return@withContext null
        if (!models.modelFile.exists()) return@withContext null
        val enc = WordPieceTokenizer(vocab).encode(text)
        val seq = enc.ids.size
        try {
            env.createSession(models.modelFile.absolutePath, OrtSession.SessionOptions()).use { session ->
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
            }
        } catch (t: Throwable) {
            null
        }
    }
}
