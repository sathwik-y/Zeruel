package dev.sathwiky.zeruel.feature.memory

import com.google.common.truth.Truth.assertThat
import dev.sathwiky.zeruel.core.data.entity.MemoryEntryEntity
import dev.sathwiky.zeruel.feature.memory.embed.Quantizer
import dev.sathwiky.zeruel.feature.memory.search.MemorySearchEngine
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.Test

class MemorySearchEngineTest {
    private val embedder = FakeEmbedder()

    private fun entry(id: String, content: String): MemoryEntryEntity = runBlocking {
        val emb = embedder.embed(content)!!
        MemoryEntryEntity(
            id = id, source = "SMS", externalId = id, subject = "", content = content,
            metadataJson = "{}", embedding = Quantizer.quantize(emb),
            indexedAt = 0L, retentionExpiresAt = null,
        )
    }

    @Test fun `ranks the semantically and lexically relevant entry first`() = runTest {
        val engine = MemorySearchEngine(embedder)
        val candidates = listOf(
            entry("a", "pay the rent today"),
            entry("b", "order a dosa for dinner"),
            entry("c", "team meeting at noon"),
        )
        val hits = engine.search("order dosa", candidates)
        assertThat(hits.first().externalId).isEqualTo("b")
    }

    @Test fun `dedups near-identical content keeping the best`() = runTest {
        val engine = MemorySearchEngine(embedder)
        val candidates = listOf(
            entry("a", "order a dosa"),
            entry("b", "Order a DOSA"), // same normalized content
        )
        val hits = engine.search("dosa", candidates)
        assertThat(hits).hasSize(1)
    }

    @Test fun `keyword-only still ranks when embeddings are absent`() = runTest {
        val engine = MemorySearchEngine(FakeEmbedder(available = false))
        val candidates = listOf(
            MemoryEntryEntity("a", "SMS", "a", "", "order a dosa", "{}", null, 0L, null),
            MemoryEntryEntity("b", "SMS", "b", "", "pay the rent", "{}", null, 0L, null),
        )
        val hits = engine.search("dosa", candidates)
        assertThat(hits.first().externalId).isEqualTo("a")
    }

    @Test fun `without a query embedding, entries with no term overlap are dropped`() = runTest {
        // Entries carry embeddings but the query can't be embedded (model broken at query time).
        // The old zero-vector cosine gave every row a 0.5 semantic floor; now they score 0 and drop.
        val engine = MemorySearchEngine(FakeEmbedder(available = false))
        val candidates = listOf(
            entry("a", "order a dosa"),
            entry("b", "pay the rent"),
        )
        val hits = engine.search("dosa", candidates)
        assertThat(hits).hasSize(1)
        assertThat(hits.first().externalId).isEqualTo("a")
    }

    @Test fun `respects topK`() = runTest {
        val engine = MemorySearchEngine(embedder)
        val candidates = (1..5).map { entry("e$it", "order dosa number $it") }
        assertThat(engine.search("dosa", candidates, topK = 2)).hasSize(2)
    }
}
