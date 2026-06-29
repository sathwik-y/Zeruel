package dev.sathwiky.zeruel.feature.memory.search

import dev.sathwiky.zeruel.core.data.entity.MemoryEntryEntity
import dev.sathwiky.zeruel.core.model.MemorySource
import dev.sathwiky.zeruel.feature.memory.Embedder
import dev.sathwiky.zeruel.feature.memory.SearchHit
import dev.sathwiky.zeruel.feature.memory.embed.Quantizer

/** Fuses semantic (cosine) and keyword (term-coverage) scores, dedups, and ranks. */
class MemorySearchEngine(
    private val embedder: Embedder,
    private val alpha: Double = 0.6,
) {
    suspend fun search(
        query: String,
        candidates: List<MemoryEntryEntity>,
        topK: Int = 10,
    ): List<SearchHit> {
        val queryVec = embedder.embed(query)
        val scored = candidates.map { e ->
            val semantic = VectorRanker.semantic(
                queryVec ?: FloatArray(0),
                e.embedding?.let { Quantizer.dequantize(it) },
            )
            val keyword = KeywordScorer.score(query, "${e.subject} ${e.content}")
            val score = alpha * semantic + (1 - alpha) * keyword
            SearchHit(
                id = e.id,
                source = runCatching { MemorySource.valueOf(e.source) }.getOrDefault(MemorySource.SMS),
                externalId = e.externalId,
                subject = e.subject,
                content = e.content,
                score = score,
            )
        }
        return scored
            .filter { it.score > 0.0 }
            .groupBy { normalize(it.content) }
            .map { (_, group) -> group.maxBy { it.score } }
            .sortedByDescending { it.score }
            .take(topK)
    }

    private fun normalize(text: String): String =
        text.lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }.joinToString(" ")
}
