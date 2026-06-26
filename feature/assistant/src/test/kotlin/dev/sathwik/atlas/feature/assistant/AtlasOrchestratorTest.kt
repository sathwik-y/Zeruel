package dev.sathwik.atlas.feature.assistant

import com.google.common.truth.Truth.assertThat
import dev.sathwik.atlas.core.common.FixedAtlasClock
import dev.sathwik.atlas.core.data.repo.LedgerRepository
import dev.sathwik.atlas.core.model.Outcome
import dev.sathwik.atlas.feature.actions.control.AccessibilityController
import dev.sathwik.atlas.feature.actions.driver.AppDriver
import dev.sathwik.atlas.feature.actions.driver.DriverRegistry
import dev.sathwik.atlas.feature.actions.ladder.ActionLadder
import dev.sathwik.atlas.feature.assistant.orchestrator.AtlasOrchestrator
import dev.sathwik.atlas.feature.reasoning.Planner
import kotlinx.coroutines.test.runTest
import org.junit.Test

class AtlasOrchestratorTest {
    private val planner = Planner(FakeLlmEngine())

    private fun orchestrator(
        drivers: Set<AppDriver> = setOf(FakeDriver()),
        controller: AccessibilityController? = FakeController(),
        dao: FakeAuditDao = FakeAuditDao(),
    ): Pair<AtlasOrchestrator, FakeAuditDao> {
        val registry = DriverRegistry(drivers)
        val ladder = ActionLadder(registry, { controller })
        val ledger = LedgerRepository(dao, FixedAtlasClock(1_000L))
        return AtlasOrchestrator(planner, registry, ladder, ledger) to dao
    }

    @Test fun `plans and executes a matched skill, ledgering completion`() = runTest {
        val (orchestrator, dao) = orchestrator()
        val reply = orchestrator.handle("message Amma on whatsapp that I am late")
        assertThat(reply.outcome).isEqualTo(Outcome.COMPLETED)
        assertThat(reply.message).isEqualTo("Done.")
        assertThat(dao.entries).hasSize(1)
    }

    @Test fun `asks for clarification when no skill matches and ledgers nothing`() = runTest {
        val (orchestrator, dao) = orchestrator()
        val reply = orchestrator.handle("tell me a joke")
        assertThat(reply.outcome).isEqualTo(Outcome.REQUIRES_MANUAL)
        assertThat(reply.message).contains("which app")
        assertThat(dao.entries).isEmpty()
    }

    @Test fun `surfaces failure when the accessibility service is not connected`() = runTest {
        val (orchestrator, dao) = orchestrator(controller = null)
        val reply = orchestrator.handle("message Bob on whatsapp that hi")
        assertThat(reply.outcome).isEqualTo(Outcome.FAILED)
        assertThat(reply.message).contains("accessibility service not connected")
        assertThat(dao.entries).hasSize(1)
    }
}
