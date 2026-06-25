package dev.sathwik.atlas.core.common

import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

/** Injectable clock so timestamp-producing code (the trust ledger) is deterministic in tests. */
interface AtlasClock {
    fun nowEpochMillis(): Long
    fun nowIso(): String =
        DateTimeFormatter.ISO_INSTANT.format(
            Instant.ofEpochMilli(nowEpochMillis()).atOffset(ZoneOffset.UTC),
        )
}

object SystemAtlasClock : AtlasClock {
    override fun nowEpochMillis(): Long = System.currentTimeMillis()
}

class FixedAtlasClock(private val fixedMillis: Long) : AtlasClock {
    override fun nowEpochMillis(): Long = fixedMillis
}
