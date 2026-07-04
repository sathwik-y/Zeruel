package dev.sathwiky.zeruel.core.data

import com.google.common.truth.Truth.assertThat
import dev.sathwiky.zeruel.core.common.FixedZeruelClock
import dev.sathwiky.zeruel.core.data.repo.ChainVerification
import dev.sathwiky.zeruel.core.data.repo.LedgerRepository
import dev.sathwiky.zeruel.core.model.ExecutionStep
import dev.sathwiky.zeruel.core.model.Outcome
import dev.sathwiky.zeruel.core.model.Tier
import dev.sathwiky.zeruel.core.model.TriggerType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import org.junit.Test

class LedgerRepositoryTest {

    private fun repo(dao: FakeAuditChainDao) = LedgerRepository(dao, FixedZeruelClock(1_000L))

    @Test fun `first entry chains on genesis`() = runTest {
        val dao = FakeAuditChainDao()
        val e = repo(dao).append(TriggerType.VOICE, "user", "hi", emptyList(), Outcome.COMPLETED, null)
        assertThat(e.prevHash).isEqualTo("GENESIS")
        assertThat(e.entryHash).matches("[0-9a-f]{64}")
    }

    @Test fun `second entry chains on the first`() = runTest {
        val dao = FakeAuditChainDao()
        val r = repo(dao)
        val first = r.append(TriggerType.VOICE, "user", "one", emptyList(), Outcome.COMPLETED, null)
        val second = r.append(TriggerType.TEXT, "user", "two", emptyList(), Outcome.COMPLETED, null)
        assertThat(second.prevHash).isEqualTo(first.entryHash)
    }

    @Test fun `verifyChain reports Valid for an untampered chain`() = runTest {
        val dao = FakeAuditChainDao()
        val r = repo(dao)
        r.append(TriggerType.VOICE, "user", "one", listOf(ExecutionStep("whatsapp", "send", Tier.ACCESSIBILITY, "success", 10)), Outcome.COMPLETED, null)
        r.append(TriggerType.VOICE, "user", "two", emptyList(), Outcome.COMPLETED, null)
        assertThat(r.verifyChain()).isEqualTo(ChainVerification.Valid)
    }

    @Test fun `verifyChain detects tampering with a past entry`() = runTest {
        val dao = FakeAuditChainDao()
        val r = repo(dao)
        r.append(TriggerType.VOICE, "user", "one", emptyList(), Outcome.COMPLETED, null)
        r.append(TriggerType.VOICE, "user", "two", emptyList(), Outcome.COMPLETED, null)
        // Attacker edits the first stored entry's intent but cannot recompute the hashes.
        dao.overwriteEntryData(0) { it.replace("one", "ONE") }
        val result = r.verifyChain()
        assertThat(result).isInstanceOf(ChainVerification.Broken::class.java)
        assertThat((result as ChainVerification.Broken).atIndex).isEqualTo(0)
    }

    @Test fun `verifyChain is Valid for an empty ledger`() = runTest {
        assertThat(repo(FakeAuditChainDao()).verifyChain()).isEqualTo(ChainVerification.Valid)
    }

    @Test fun `concurrent appends do not fork the hash chain`() = runTest {
        val dao = FakeAuditChainDao()
        val r = repo(dao)
        // Fire many appends across real threads at once: voice + chat + MCP all append concurrently
        // in production. Serialized correctly, the chain stays valid and every entry is recorded.
        val n = 200
        withContext(Dispatchers.Default) {
            (1..n).map { i ->
                launch { r.append(TriggerType.MCP, "client$i", "intent$i", emptyList(), Outcome.COMPLETED, null) }
            }.joinAll()
        }
        assertThat(dao.count()).isEqualTo(n)
        assertThat(r.verifyChain()).isEqualTo(ChainVerification.Valid)
    }
}
