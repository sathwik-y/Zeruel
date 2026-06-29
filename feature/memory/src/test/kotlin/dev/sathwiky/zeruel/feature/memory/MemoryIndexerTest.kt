package dev.sathwiky.zeruel.feature.memory

import com.google.common.truth.Truth.assertThat
import dev.sathwiky.zeruel.core.common.FixedZeruelClock
import dev.sathwiky.zeruel.core.model.MemorySource
import dev.sathwiky.zeruel.feature.memory.index.MemoryIndexer
import dev.sathwiky.zeruel.feature.memory.retention.RetentionPolicy
import dev.sathwiky.zeruel.feature.memory.store.MemoryStore
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.time.Duration

class MemoryIndexerTest {
    private fun rec(id: String, content: String) =
        RawRecord(MemorySource.SMS, id, "s", content, timestampMillis = 0L)

    @Test fun `indexes records with embeddings and expiry`() = runTest {
        val dao = FakeMemoryDao()
        val indexer = MemoryIndexer(
            readers = listOf(FakeSourceReader(MemorySource.SMS, listOf(rec("1", "order dosa"), rec("2", "pay rent")))),
            embedder = FakeEmbedder(),
            store = MemoryStore(dao),
            policy = RetentionPolicy(mapOf(MemorySource.SMS to Duration.ofDays(1)), null),
            clock = FixedZeruelClock(1_000L),
        )
        val n = indexer.indexAll()
        assertThat(n).isEqualTo(2)
        val stored = dao.rows.values.first { it.externalId == "1" }
        assertThat(stored.embedding).isNotNull()
        assertThat(stored.indexedAt).isEqualTo(1_000L)
        assertThat(stored.retentionExpiresAt).isEqualTo(1_000L + Duration.ofDays(1).toMillis())
    }

    @Test fun `stores entries even when the embedder is unavailable`() = runTest {
        val dao = FakeMemoryDao()
        val indexer = MemoryIndexer(
            readers = listOf(FakeSourceReader(MemorySource.SMS, listOf(rec("1", "hello")))),
            embedder = FakeEmbedder(available = false),
            store = MemoryStore(dao),
            policy = RetentionPolicy.DEFAULT,
            clock = FixedZeruelClock(0L),
        )
        assertThat(indexer.indexAll()).isEqualTo(1)
        assertThat(dao.rows.values.first().embedding).isNull()
    }

    @Test fun `re-indexing the same record is idempotent`() = runTest {
        val dao = FakeMemoryDao()
        val reader = FakeSourceReader(MemorySource.SMS, listOf(rec("1", "hello")))
        val indexer = MemoryIndexer(
            listOf(reader), FakeEmbedder(), MemoryStore(dao), RetentionPolicy.DEFAULT, FixedZeruelClock(0L),
        )
        indexer.indexAll()
        indexer.indexAll()
        assertThat(dao.count()).isEqualTo(1)
    }
}
