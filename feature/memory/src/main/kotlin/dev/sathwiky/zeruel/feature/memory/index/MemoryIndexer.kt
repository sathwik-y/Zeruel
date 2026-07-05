package dev.sathwiky.zeruel.feature.memory.index

import dev.sathwiky.zeruel.core.common.ZeruelClock
import dev.sathwiky.zeruel.feature.memory.Embedder
import dev.sathwiky.zeruel.feature.memory.MemorySourceReader
import dev.sathwiky.zeruel.feature.memory.embed.Quantizer
import dev.sathwiky.zeruel.feature.memory.retention.RetentionPolicy
import dev.sathwiky.zeruel.feature.memory.store.MemoryStore

/** Reads each source, embeds the text (when the model is available), and stores it with expiry. */
class MemoryIndexer(
    private val readers: List<MemorySourceReader>,
    private val embedder: Embedder,
    private val store: MemoryStore,
    private val policy: RetentionPolicy,
    private val clock: ZeruelClock,
) {
    suspend fun indexAll(): Int = readers.sumOf { index(it) }

    /**
     * Incremental: read only records newer than the watermark (the newest source timestamp already
     * stored), so re-running each launch cheaply picks up new items instead of re-embedding the
     * whole corpus. An interrupted first index resumes from where it stopped, since the watermark
     * is the max of what actually landed. Retention keys off the item's own timestamp.
     */
    suspend fun index(reader: MemorySourceReader): Int {
        val now = clock.nowEpochMillis()
        val since = store.maxTimestamp(reader.source)
        var stored = 0
        for (record in reader.read(since)) {
            val embedding = embedder.embed("${record.subject} ${record.content}")
                ?.let { Quantizer.quantize(it) }
            val expiryBasis = if (record.timestampMillis > 0) record.timestampMillis else now
            store.upsert(
                record = record,
                embedding = embedding,
                indexedAt = now,
                expiresAt = policy.expiryFor(record.source, expiryBasis),
            )
            stored++
        }
        return stored
    }
}
