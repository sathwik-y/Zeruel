package dev.sathwiky.zeruel.core.common

import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

/** Injectable clock so timestamp-producing code (the trust ledger) is deterministic in tests. */
interface ZeruelClock {
    fun nowEpochMillis(): Long
    fun nowIso(): String =
        DateTimeFormatter.ISO_INSTANT.format(
            Instant.ofEpochMilli(nowEpochMillis()).atOffset(ZoneOffset.UTC),
        )
}

object SystemZeruelClock : ZeruelClock {
    override fun nowEpochMillis(): Long = System.currentTimeMillis()
}

class FixedZeruelClock(private val fixedMillis: Long) : ZeruelClock {
    override fun nowEpochMillis(): Long = fixedMillis
}
