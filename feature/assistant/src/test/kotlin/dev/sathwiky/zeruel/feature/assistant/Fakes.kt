package dev.sathwiky.zeruel.feature.assistant

import dev.sathwiky.zeruel.core.data.dao.AuditChainDao
import dev.sathwiky.zeruel.core.data.entity.AuditChainEntity
import dev.sathwiky.zeruel.core.model.ActionResult
import dev.sathwiky.zeruel.core.model.Plan
import dev.sathwiky.zeruel.core.model.Tier
import dev.sathwiky.zeruel.core.model.TriggerType
import dev.sathwiky.zeruel.core.model.TrustLevel
import dev.sathwiky.zeruel.core.model.trust.SkillTrustSource
import dev.sathwiky.zeruel.feature.actions.control.AccessibilityController
import dev.sathwiky.zeruel.feature.actions.control.GlobalAction
import dev.sathwiky.zeruel.feature.actions.control.NodeSelector
import dev.sathwiky.zeruel.feature.actions.control.ScrollDirection
import dev.sathwiky.zeruel.feature.actions.control.UiNode
import dev.sathwiky.zeruel.feature.actions.driver.ActionDescriptor
import dev.sathwiky.zeruel.feature.actions.driver.AppDriver
import dev.sathwiky.zeruel.feature.reasoning.llm.LlmEngine
import dev.sathwiky.zeruel.feature.reasoning.llm.LlmResult
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/** Engine that is never available → the Planner falls back to the deterministic HeuristicPlanner. */
class FakeLlmEngine : LlmEngine {
    override val name = "fake"
    override suspend fun isAvailable() = false
    override suspend fun generate(prompt: String): LlmResult = LlmResult.Unavailable("fake")
}

/** Driver that records execution and returns a fixed result, ignoring the controller. */
class FakeDriver(
    override val skill: String = "whatsapp",
    override val displayName: String = "WhatsApp",
    override val packageName: String = "com.whatsapp",
    override val supportedActions: List<ActionDescriptor> =
        listOf(ActionDescriptor("send_message", listOf("to", "text"))),
    private val result: ActionResult = ActionResult.Success(Tier.ACCESSIBILITY, 5L, "sent"),
) : AppDriver {
    var executed = false
    override suspend fun execute(
        action: String,
        params: Map<String, String>,
        controller: AccessibilityController,
    ): ActionResult {
        executed = true
        return result
    }
}

/** Inert controller; the fake driver never touches it but the ladder needs a non-null instance. */
class FakeController : AccessibilityController {
    override suspend fun launchApp(packageName: String) = true
    override suspend fun findNode(selector: NodeSelector): UiNode? = null
    override suspend fun waitForNode(selector: NodeSelector, timeoutMs: Long): UiNode? = null
    override suspend fun click(node: UiNode) = true
    override suspend fun setText(node: UiNode, text: String) = true
    override suspend fun scroll(direction: ScrollDirection) = true
    override suspend fun globalAction(action: GlobalAction) = true
    override suspend fun tap(x: Int, y: Int) = true
    override suspend fun currentPackage(): String? = "com.whatsapp"
    override suspend fun isSecureSurface() = false
    override suspend fun snapshotText() = "[fake-screen]"
}

/** In-memory AuditChainDao for ledger-append assertions. */
class FakeAuditDao : AuditChainDao {
    val entries = mutableListOf<AuditChainEntity>()
    override suspend fun insert(entry: AuditChainEntity) { entries.add(entry) }
    override suspend fun all(): List<AuditChainEntity> = entries.toList()
    override fun stream(): Flow<List<AuditChainEntity>> = flowOf(entries.toList())
    override suspend fun latest(): AuditChainEntity? = entries.lastOrNull()
    override suspend fun count(): Int = entries.size
}

/** Trust source that returns a fixed level for every skill. */
class FakeTrustSource(private val level: TrustLevel) : SkillTrustSource {
    override suspend fun trustLevel(skill: String): TrustLevel = level
}

/** Speech input that returns a canned transcript. */
class FakeSpeechInput(private val text: String, private val available: Boolean = true) : SpeechInput {
    override suspend fun listenOnce(): String = text
    override suspend fun isAvailable(): Boolean = available
}

/**
 * Records inputs and returns [firstReply] from [handle], switching to [confirmedReply] from
 * [confirm] (so confirm-flow tests can simulate a gated-then-approved action).
 */
class FakeAssistantEngine(
    private val firstReply: AssistantReply,
    private val confirmedReply: AssistantReply = firstReply,
) : AssistantEngine {
    var lastInput: String? = null
    var confirmCalled: Boolean = false
    var confirmedPlan: Plan? = null
    override suspend fun handle(input: String, trigger: TriggerType): AssistantReply {
        lastInput = input
        return firstReply
    }
    override suspend fun confirm(plan: Plan, trigger: TriggerType): AssistantReply {
        confirmCalled = true
        confirmedPlan = plan
        return confirmedReply
    }
}
