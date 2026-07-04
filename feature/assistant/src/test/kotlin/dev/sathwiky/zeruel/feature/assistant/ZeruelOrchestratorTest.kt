package dev.sathwiky.zeruel.feature.assistant

import com.google.common.truth.Truth.assertThat
import dev.sathwiky.zeruel.core.common.FixedZeruelClock
import dev.sathwiky.zeruel.core.data.repo.LedgerRepository
import dev.sathwiky.zeruel.core.model.Outcome
import dev.sathwiky.zeruel.core.model.TriggerType
import dev.sathwiky.zeruel.core.model.TrustLevel
import dev.sathwiky.zeruel.feature.actions.control.AccessibilityController
import dev.sathwiky.zeruel.feature.actions.driver.AppDriver
import dev.sathwiky.zeruel.feature.actions.driver.DriverRegistry
import dev.sathwiky.zeruel.feature.actions.ladder.ActionLadder
import dev.sathwiky.zeruel.feature.assistant.orchestrator.ZeruelOrchestrator
import dev.sathwiky.zeruel.feature.reasoning.Planner
import kotlinx.coroutines.test.runTest
import org.junit.Test

class ZeruelOrchestratorTest {
    private val planner = Planner(FakeLlmEngine())

    private fun orchestrator(
        drivers: Set<AppDriver> = setOf(FakeDriver()),
        controller: AccessibilityController? = FakeController(),
        dao: FakeAuditDao = FakeAuditDao(),
        trust: TrustLevel = TrustLevel.AUTO_NOTIFY,
    ): Pair<ZeruelOrchestrator, FakeAuditDao> {
        val registry = DriverRegistry(drivers)
        val ladder = ActionLadder(registry, { controller })
        val ledger = LedgerRepository(dao, FixedZeruelClock(1_000L))
        return ZeruelOrchestrator(planner, registry, ladder, ledger, FakeTrustSource(trust)) to dao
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
        assertThat(reply.message).contains("Tell me the app")
        assertThat(dao.entries).isEmpty()
    }

    @Test fun `surfaces failure when the accessibility service is not connected`() = runTest {
        val (orchestrator, dao) = orchestrator(controller = null)
        val reply = orchestrator.handle("message Bob on whatsapp that hi")
        assertThat(reply.outcome).isEqualTo(Outcome.FAILED)
        assertThat(reply.message).contains("accessibility service not connected")
        assertThat(dao.entries).hasSize(1)
    }

    @Test fun `ask-every-time prompts for confirmation and does not execute`() = runTest {
        val driver = FakeDriver()
        val (orchestrator, dao) =
            orchestrator(drivers = setOf(driver), trust = TrustLevel.ASK_EVERY_TIME)
        val reply = orchestrator.handle("message Amma on whatsapp that I am late")
        assertThat(reply.outcome).isEqualTo(Outcome.REQUIRES_MANUAL)
        assertThat(reply.message).startsWith("About to")
        assertThat(reply.pendingPlan).isNotNull() // the reviewed plan travels back for confirmation
        assertThat(driver.executed).isFalse()
        assertThat(dao.entries).hasSize(1) // the gated attempt is still ledgered
    }

    @Test fun `confirm runs exactly the plan that was shown`() = runTest {
        val driver = FakeDriver()
        val (orchestrator, _) =
            orchestrator(drivers = setOf(driver), trust = TrustLevel.ASK_EVERY_TIME)
        val prompt = orchestrator.handle("message Amma on whatsapp that I am late")
        val plan = prompt.pendingPlan!!
        val reply = orchestrator.confirm(plan, TriggerType.TEXT)
        assertThat(reply.outcome).isEqualTo(Outcome.COMPLETED)
        assertThat(driver.executed).isTrue()
    }

    @Test fun `confirm still denies a remote-only trigger`() = runTest {
        val driver = FakeDriver()
        val (orchestrator, _) =
            orchestrator(drivers = setOf(driver), trust = TrustLevel.ASK_EVERY_TIME)
        val plan = orchestrator.handle("message Amma on whatsapp that I am late").pendingPlan!!
        // A confirmation cannot elevate an MCP trigger past the AUTO_REMOTE requirement.
        val reply = orchestrator.confirm(plan, TriggerType.MCP)
        assertThat(reply.outcome).isEqualTo(Outcome.REQUIRES_MANUAL)
        assertThat(driver.executed).isFalse()
    }

    @Test fun `mcp trigger below auto-remote is denied without executing`() = runTest {
        val driver = FakeDriver()
        val (orchestrator, _) =
            orchestrator(drivers = setOf(driver), trust = TrustLevel.AUTO_SILENT)
        val reply = orchestrator.handle("message Bob on whatsapp that hi", TriggerType.MCP)
        assertThat(reply.outcome).isEqualTo(Outcome.REQUIRES_MANUAL)
        assertThat(reply.message).contains("AUTO_REMOTE")
        assertThat(driver.executed).isFalse()
    }
}
