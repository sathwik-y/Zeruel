package dev.sathwiky.zeruel.feature.memory

import com.google.common.truth.Truth.assertThat
import dev.sathwiky.zeruel.core.model.MemorySource
import dev.sathwiky.zeruel.feature.memory.store.MemoryStore
import kotlinx.coroutines.test.runTest
import org.junit.Test

class MemoryStoreTest {
    private fun record(id: String, content: String, src: MemorySource = MemorySource.SMS) =
        RawRecord(src, id, "subject", content, timestampMillis = 0L)

    @Test fun `upsert then read back by source`() = runTest {
        val store = MemoryStore(FakeMemoryDao())
        store.upsert(record("1", "hello"), embedding = byteArrayOf(1, 2), indexedAt = 5L, expiresAt = null)
        val rows = store.bySource(MemorySource.SMS)
        assertThat(rows).hasSize(1)
        assertThat(rows.first().content).isEqualTo("hello")
        assertThat(rows.first().embedding).isEqualTo(byteArrayOf(1, 2))
    }

    @Test fun `forget removes a single source only`() = runTest {
        val store = MemoryStore(FakeMemoryDao())
        store.upsert(record("1", "a", MemorySource.SMS), null, 0L, null)
        store.upsert(record("2", "b", MemorySource.GMAIL), null, 0L, null)
        store.forget(MemorySource.SMS)
        assertThat(store.bySource(MemorySource.SMS)).isEmpty()
        assertThat(store.bySource(MemorySource.GMAIL)).hasSize(1)
    }

    @Test fun `forgetAll clears everything`() = runTest {
        val store = MemoryStore(FakeMemoryDao())
        store.upsert(record("1", "a"), null, 0L, null)
        store.forgetAll()
        assertThat(store.count()).isEqualTo(0)
    }

    @Test fun `purgeExpired drops only past-expiry rows`() = runTest {
        val store = MemoryStore(FakeMemoryDao())
        store.upsert(record("1", "old"), null, 0L, expiresAt = 100L)
        store.upsert(record("2", "live"), null, 0L, expiresAt = 10_000L)
        store.upsert(record("3", "forever"), null, 0L, expiresAt = null)
        val removed = store.purgeExpired(now = 1_000L)
        assertThat(removed).isEqualTo(1)
        assertThat(store.count()).isEqualTo(2)
    }
}
