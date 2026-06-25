package dev.sathwik.atlas.core.data

import com.google.common.truth.Truth.assertThat
import dev.sathwik.atlas.core.common.FixedAtlasClock
import dev.sathwik.atlas.core.data.repo.ChainVerification
import dev.sathwik.atlas.core.data.repo.LedgerRepository
import dev.sathwik.atlas.core.model.ExecutionStep
import dev.sathwik.atlas.core.model.Outcome
import dev.sathwik.atlas.core.model.Tier
import dev.sathwik.atlas.core.model.TriggerType
import kotlinx.coroutines.test.runTest
import org.junit.Test

class LedgerRepositoryTest {

    private fun repo(dao: FakeAuditChainDao) = LedgerRepository(dao, FixedAtlasClock(1_000L))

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
}
