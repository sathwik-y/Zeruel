package dev.sathwiky.zeruel.app.mcp

import com.google.common.truth.Truth.assertThat
import dev.sathwiky.zeruel.core.common.FixedZeruelClock
import dev.sathwiky.zeruel.core.data.dao.AuditChainDao
import dev.sathwiky.zeruel.core.data.entity.AuditChainEntity
import dev.sathwiky.zeruel.core.data.repo.LedgerRepository
import dev.sathwiky.zeruel.core.model.TrustLevel
import dev.sathwiky.zeruel.core.model.trust.SkillTrustSource
import dev.sathwiky.zeruel.feature.actions.driver.DriverRegistry
import dev.sathwiky.zeruel.feature.actions.ladder.ActionLadder
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Test

class ExecuteSkillAdapterTest {

    private class FakeAuditDao : AuditChainDao {
        val rows = mutableListOf<AuditChainEntity>()
        override suspend fun insert(entry: AuditChainEntity) { rows.add(entry) }
        override suspend fun all(): List<AuditChainEntity> = rows.toList()
        override fun stream(): Flow<List<AuditChainEntity>> = flowOf(rows.toList())
        override suspend fun latest(): AuditChainEntity? = rows.lastOrNull()
        override suspend fun count(): Int = rows.size
    }

    private fun adapter(level: TrustLevel): Pair<ExecuteSkillAdapter, FakeAuditDao> {
        val ladder = ActionLadder(DriverRegistry(emptySet()), { null })
        val dao = FakeAuditDao()
        val ledger = LedgerRepository(dao, FixedZeruelClock(1_000L))
        return ExecuteSkillAdapter(ladder, SkillTrustSource { level }, ledger) to dao
    }

    @Test fun `mcp below auto-remote stays requires_manual and never runs the ladder`() = runTest {
        val (adapter, dao) = adapter(TrustLevel.ASK_EVERY_TIME)
        val result = adapter.execute("whatsapp", "send_message", emptyMap())
        assertThat(result.status).isEqualTo("requires_manual")
        assertThat(dao.rows).hasSize(1)
    }

    @Test fun `auto-remote runs the action ladder`() = runTest {
        val (adapter, dao) = adapter(TrustLevel.AUTO_REMOTE)
        val result = adapter.execute("whatsapp", "send_message", emptyMap())
        // No driver/controller is registered in this unit context, so the ladder reports failure — but
        // it DID run, which is the point: the trust gate allowed remote execution.
        assertThat(result.status).isNotEqualTo("requires_manual")
        assertThat(dao.rows).hasSize(1)
    }
}
