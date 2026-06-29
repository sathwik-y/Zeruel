package dev.sathwiky.zeruel.core.common

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class LedgerHashingTest {
    @Test fun `genesis hash constant is GENESIS`() {
        assertThat(GENESIS_HASH).isEqualTo("GENESIS")
    }

    @Test fun `entryHash is deterministic for same inputs`() {
        val a = LedgerHashing.entryHash("{\"intent\":\"hi\"}", GENESIS_HASH)
        val b = LedgerHashing.entryHash("{\"intent\":\"hi\"}", GENESIS_HASH)
        assertThat(a).isEqualTo(b)
    }

    @Test fun `entryHash changes when data changes`() {
        val a = LedgerHashing.entryHash("{\"intent\":\"hi\"}", GENESIS_HASH)
        val b = LedgerHashing.entryHash("{\"intent\":\"bye\"}", GENESIS_HASH)
        assertThat(a).isNotEqualTo(b)
    }

    @Test fun `entryHash chains on prevHash`() {
        val first = LedgerHashing.entryHash("{\"i\":1}", GENESIS_HASH)
        val second = LedgerHashing.entryHash("{\"i\":2}", first)
        val secondDifferentPrev = LedgerHashing.entryHash("{\"i\":2}", "OTHER")
        assertThat(second).isNotEqualTo(secondDifferentPrev)
    }

    @Test fun `entryHash is a 64-char hex string`() {
        val h = LedgerHashing.entryHash("{}", GENESIS_HASH)
        assertThat(h).matches("[0-9a-f]{64}")
    }
}
