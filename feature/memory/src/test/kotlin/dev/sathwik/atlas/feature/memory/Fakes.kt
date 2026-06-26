package dev.sathwik.atlas.feature.memory

import dev.sathwik.atlas.feature.memory.embed.EmbeddingMath

/**
 * Deterministic embedder for tests: bag-of-words over a tiny fixed vocabulary, L2-normalized.
 * Texts sharing words get higher cosine similarity, so ranking is meaningful without a model.
 */
class FakeEmbedder(
    private val vocab: List<String> = listOf("dosa", "order", "pizza", "meeting", "pay", "rent"),
    override val dimension: Int = 6,
    private val available: Boolean = true,
) : Embedder {
    override suspend fun isAvailable(): Boolean = available
    override suspend fun embed(text: String): FloatArray? {
        if (!available) return null
        val words = text.lowercase().split(Regex("[^a-z0-9]+")).filter { it.isNotEmpty() }
        val v = FloatArray(dimension)
        for (i in vocab.indices) v[i] = words.count { it == vocab[i] }.toFloat()
        return EmbeddingMath.l2Normalize(v)
    }
}
