package dev.sathwiky.zeruel.feature.memory

import dev.sathwiky.zeruel.core.model.MemorySource

/** Reads personal data from one source into raw records. Device impls are permission-gated. */
interface MemorySourceReader {
    val source: MemorySource

    /** Records with timestamp strictly greater than [sinceMillis]; empty if the source is unavailable. */
    suspend fun read(sinceMillis: Long = 0L): List<RawRecord>
}
