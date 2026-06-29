package dev.sathwiky.zeruel.core.common

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class ZeruelClockTest {
    @Test fun `fixed clock returns the configured millis`() {
        assertThat(FixedZeruelClock(1_718_000_000_000L).nowEpochMillis()).isEqualTo(1_718_000_000_000L)
    }

    @Test fun `fixed clock formats iso instant in UTC`() {
        assertThat(FixedZeruelClock(0L).nowIso()).isEqualTo("1970-01-01T00:00:00Z")
    }
}
