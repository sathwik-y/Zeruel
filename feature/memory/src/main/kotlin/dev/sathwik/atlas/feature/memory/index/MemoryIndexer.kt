package dev.sathwik.atlas.feature.memory.index

import dev.sathwik.atlas.core.common.AtlasClock
import dev.sathwik.atlas.feature.memory.Embedder
import dev.sathwik.atlas.feature.memory.MemorySourceReader
import dev.sathwik.atlas.feature.memory.embed.Quantizer
import dev.sathwik.atlas.feature.memory.retention.RetentionPolicy
import dev.sathwik.atlas.feature.memory.store.MemoryStore

/** Reads each source, embeds the text (when the model is available), and stores it with expiry. */
class MemoryIndexer(
    private val readers: List<MemorySourceReader>,
    private val embedder: Embedder,
    private val store: MemoryStore,
    private val policy: RetentionPolicy,
    private val clock: AtlasClock,
) {
    suspend fun indexAll(): Int = readers.sumOf { index(it) }

    suspend fun index(reader: MemorySourceReader): Int {
        val now = clock.nowEpochMillis()
        var stored = 0
        // Full index: read every record (no watermark tracked yet), so epoch-0 items are not skipped.
        for (record in reader.read(FULL_REINDEX)) {
            val embedding = embedder.embed("${record.subject} ${record.content}")
                ?.let { Quantizer.quantize(it) }
            store.upsert(
                record = record,
                embedding = embedding,
                indexedAt = now,
                expiresAt = policy.expiryFor(record.source, now),
            )
            stored++
        }
        return stored
    }

    private companion object {
        /** Sentinel "since" that includes every record (the reader filter is strictly-greater-than). */
        const val FULL_REINDEX = Long.MIN_VALUE
    }
}
