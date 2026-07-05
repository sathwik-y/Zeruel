package dev.sathwiky.zeruel.feature.memory

import dev.sathwiky.zeruel.core.model.MemorySource

/** One raw item produced by a source reader, before embedding/indexing. */
data class RawRecord(
    val source: MemorySource,
    val externalId: String,
    val subject: String,
    val content: String,
    val timestampMillis: Long,
    val metadata: Map<String, String> = emptyMap(),
)

/** A ranked search result over indexed memory. */
data class SearchHit(
    val id: String,
    val source: MemorySource,
    val externalId: String,
    val subject: String,
    val content: String,
    val score: Double,
    /** The item's own timestamp (SMS date), so results can answer "when did X text me". 0 if unknown. */
    val timestampMillis: Long = 0L,
)
