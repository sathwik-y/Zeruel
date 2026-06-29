package dev.sathwiky.zeruel.feature.memory.retention

import dev.sathwiky.zeruel.core.model.MemorySource
import java.time.Duration

/** Per-source retention windows. A null duration (and null default) means "keep forever". */
class RetentionPolicy(
    private val perSource: Map<MemorySource, Duration>,
    private val default: Duration?,
) {
    /** Epoch-millis at which an item indexed at [indexedAtMillis] expires, or null to keep forever. */
    fun expiryFor(source: MemorySource, indexedAtMillis: Long): Long? {
        val window = perSource[source] ?: default ?: return null
        return indexedAtMillis + window.toMillis()
    }

    companion object {
        /** Sensible defaults: keep SMS 1 year, everything else 90 days. */
        val DEFAULT = RetentionPolicy(
            perSource = mapOf(MemorySource.SMS to Duration.ofDays(365)),
            default = Duration.ofDays(90),
        )
    }
}
