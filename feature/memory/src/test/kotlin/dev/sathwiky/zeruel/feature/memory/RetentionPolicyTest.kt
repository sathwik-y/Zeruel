package dev.sathwiky.zeruel.feature.memory

import com.google.common.truth.Truth.assertThat
import dev.sathwiky.zeruel.core.model.MemorySource
import dev.sathwiky.zeruel.feature.memory.retention.RetentionPolicy
import org.junit.Test
import java.time.Duration

class RetentionPolicyTest {
    @Test fun `per-source duration sets expiry`() {
        val policy = RetentionPolicy(
            perSource = mapOf(MemorySource.SMS to Duration.ofDays(30)),
            default = null,
        )
        val expiry = policy.expiryFor(MemorySource.SMS, indexedAtMillis = 1_000L)
        assertThat(expiry).isEqualTo(1_000L + Duration.ofDays(30).toMillis())
    }

    @Test fun `falls back to default duration`() {
        val policy = RetentionPolicy(perSource = emptyMap(), default = Duration.ofDays(7))
        assertThat(policy.expiryFor(MemorySource.GMAIL, 0L))
            .isEqualTo(Duration.ofDays(7).toMillis())
    }

    @Test fun `null default means keep forever`() {
        val policy = RetentionPolicy(perSource = emptyMap(), default = null)
        assertThat(policy.expiryFor(MemorySource.SMS, 0L)).isNull()
    }
}
