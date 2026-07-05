package dev.sathwiky.zeruel.feature.memory

import dev.sathwiky.zeruel.core.data.dao.MemoryDao
import dev.sathwiky.zeruel.core.data.entity.MemoryEntryEntity
import dev.sathwiky.zeruel.core.model.MemorySource
import dev.sathwiky.zeruel.feature.memory.embed.EmbeddingMath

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

/** In-memory MemoryDao for JVM tests (keyword search is a naive substring match). */
class FakeMemoryDao : MemoryDao {
    val rows = mutableMapOf<String, MemoryEntryEntity>()

    override suspend fun upsert(entity: MemoryEntryEntity) { rows[entity.id] = entity }
    override suspend fun bySource(source: String): List<MemoryEntryEntity> =
        rows.values.filter { it.source == source }.sortedByDescending { it.sourceTimestamp }
    override suspend fun maxSourceTimestamp(source: String): Long? =
        rows.values.filter { it.source == source }.maxOfOrNull { it.sourceTimestamp }
    override suspend fun deleteSource(source: String) {
        rows.values.toList().filter { it.source == source }.forEach { rows.remove(it.id) }
    }
    override suspend fun all(): List<MemoryEntryEntity> = rows.values.toList()
    override suspend fun searchKeyword(query: String): List<MemoryEntryEntity> =
        rows.values.filter { r -> query.split(' ').any { r.content.contains(it, ignoreCase = true) } }
    override suspend fun deleteExpired(now: Long): Int {
        val gone = rows.values.toList().filter { it.retentionExpiresAt != null && it.retentionExpiresAt!! <= now }
        gone.forEach { rows.remove(it.id) }
        return gone.size
    }
    override suspend fun deleteAll() { rows.clear() }
    override suspend fun count(): Int = rows.size
}

/** Source reader backed by a fixed list, honouring the [sinceMillis] filter. */
class FakeSourceReader(
    override val source: MemorySource,
    private val records: List<RawRecord>,
) : MemorySourceReader {
    override suspend fun read(sinceMillis: Long): List<RawRecord> =
        records.filter { it.timestampMillis > sinceMillis }
}
