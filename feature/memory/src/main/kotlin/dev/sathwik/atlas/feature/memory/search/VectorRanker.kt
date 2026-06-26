package dev.sathwik.atlas.feature.memory.search

import dev.sathwik.atlas.feature.memory.embed.EmbeddingMath

/** Maps a cosine similarity to a [0,1] semantic score. Missing embeddings score 0. */
object VectorRanker {
    fun semantic(query: FloatArray, embedding: FloatArray?): Double {
        if (embedding == null) return 0.0
        val cos = EmbeddingMath.cosine(query, embedding).toDouble()
        return ((cos + 1.0) / 2.0).coerceIn(0.0, 1.0)
    }
}
