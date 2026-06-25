package dev.sathwik.atlas.core.common

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class AtlasClockTest {
    @Test fun `fixed clock returns the configured millis`() {
        assertThat(FixedAtlasClock(1_718_000_000_000L).nowEpochMillis()).isEqualTo(1_718_000_000_000L)
    }

    @Test fun `fixed clock formats iso instant in UTC`() {
        assertThat(FixedAtlasClock(0L).nowIso()).isEqualTo("1970-01-01T00:00:00Z")
    }
}
