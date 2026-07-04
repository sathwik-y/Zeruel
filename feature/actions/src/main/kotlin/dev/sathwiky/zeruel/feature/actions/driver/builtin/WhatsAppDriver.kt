package dev.sathwiky.zeruel.feature.actions.driver.builtin

import dev.sathwiky.zeruel.core.model.ActionResult
import dev.sathwiky.zeruel.core.model.Tier
import dev.sathwiky.zeruel.feature.actions.control.AccessibilityController
import dev.sathwiky.zeruel.feature.actions.control.GlobalAction
import dev.sathwiky.zeruel.feature.actions.control.NodeSelector
import dev.sathwiky.zeruel.feature.actions.control.UiNode
import dev.sathwiky.zeruel.feature.actions.driver.ActionDescriptor
import dev.sathwiky.zeruel.feature.actions.driver.AppDriver
import dev.sathwiky.zeruel.feature.actions.security.SecureSurfaceGuard
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject

/**
 * Drives WhatsApp via accessibility. send_message(to, text). Never sends on a secure surface.
 *
 * WhatsApp's view ids and labels drift across versions/locales, so every step tries several
 * candidate selectors instead of one hard-coded id. When a step can't find its node, the failure
 * carries a snapshot of what is actually on screen — so the exact labels can be pinned from a real
 * device instead of guessed blind.
 */
class WhatsAppDriver @Inject constructor() : AppDriver {
    override val packageName = "com.whatsapp"
    override val skill = "whatsapp"
    override val displayName = "WhatsApp"
    override val supportedActions = listOf(
        ActionDescriptor("send_message", listOf("to", "text")),
    )

    override suspend fun execute(
        action: String,
        params: Map<String, String>,
        controller: AccessibilityController,
    ): ActionResult = when (action) {
        "send_message" -> sendMessage(params, controller)
        else -> ActionResult.Failure(Tier.ACCESSIBILITY, 0, "unsupported action: $action")
    }

    private suspend fun sendMessage(
        params: Map<String, String>,
        controller: AccessibilityController,
    ): ActionResult {
        val to = params["to"] ?: return ActionResult.Failure(Tier.ACCESSIBILITY, 0, "missing 'to'")
        val text = params["text"] ?: return ActionResult.Failure(Tier.ACCESSIBILITY, 0, "missing 'text'")
        if (SecureSurfaceGuard.mustStop(controller)) {
            return ActionResult.RequiresManual(Tier.ACCESSIBILITY, 0, "secure surface")
        }

        if (!controller.launchApp(packageName)) {
            return ActionResult.Failure(Tier.ACCESSIBILITY, 0, "couldn't open WhatsApp — is it installed?")
        }

        // WhatsApp may resume inside a previous conversation; back out until the search affordance
        // (only on the chat list) is reachable, so repeat runs don't fail from stale state.
        val searchBtn = openChatList(controller)
            ?: return controller.diagnose("search button not found")
        if (!controller.click(searchBtn)) return controller.diagnose("couldn't tap search")

        val searchField = controller.firstOf(STEP_MS, *SEARCH_FIELD)
            ?: return controller.diagnose("search field not found")
        if (!controller.setText(searchField, to)) return controller.diagnose("couldn't type the contact name")

        // Exclude the search EditText (its text is now the contact name too) so we open the result
        // row, not the search box.
        val contact = controller.firstOf(
            STEP_MS,
            NodeSelector(text = to, excludeClassName = "EditText"),
            NodeSelector(contentDesc = to, excludeClassName = "EditText"),
        ) ?: return controller.diagnose("contact not found: $to")
        if (!controller.click(contact)) return controller.diagnose("couldn't open the chat with $to")

        val input = controller.firstOf(STEP_MS, *MESSAGE_FIELD)
            ?: return controller.diagnose("message field not found")
        if (!controller.setText(input, text)) return controller.diagnose("couldn't type the message")

        val send = controller.firstOf(STEP_MS, *SEND_BUTTON)
            ?: return controller.diagnose("send button not found")
        if (!controller.click(send)) return controller.diagnose("couldn't tap send")

        return ActionResult.Success(Tier.ACCESSIBILITY, 0, "sent to $to")
    }

    /** Finds the chat-list search affordance, pressing BACK a few times if WhatsApp resumed elsewhere. */
    private suspend fun openChatList(controller: AccessibilityController): UiNode? {
        repeat(BACK_ATTEMPTS) { attempt ->
            controller.firstOf(if (attempt == 0) LOAD_MS else STEP_MS, *SEARCH_BUTTON)?.let { return it }
            controller.globalAction(GlobalAction.BACK)
            delay(BACK_SETTLE_MS)
        }
        return controller.firstOf(STEP_MS, *SEARCH_BUTTON)
    }

    /** Polls all candidate selectors within a single deadline so a stale first selector can't starve the rest. */
    private suspend fun AccessibilityController.firstOf(timeoutMs: Long, vararg selectors: NodeSelector): UiNode? {
        if (selectors.isEmpty()) return null
        return withTimeoutOrNull(timeoutMs) {
            while (true) {
                for (selector in selectors) findNode(selector)?.let { return@withTimeoutOrNull it }
                delay(POLL_MS)
            }
            @Suppress("UNREACHABLE_CODE") null
        }
    }

    /** Builds a failure that includes a trimmed snapshot of the current screen for on-device debugging. */
    private suspend fun AccessibilityController.diagnose(reason: String): ActionResult.Failure {
        val screen = runCatching { snapshotText() }.getOrDefault("(screen unavailable)")
            .lineSequence().take(SNAPSHOT_LINES).joinToString(" | ").take(SNAPSHOT_CHARS)
        return ActionResult.Failure(Tier.ACCESSIBILITY, 0, "$reason — on screen: $screen")
    }

    private companion object {
        const val LOAD_MS = 6_000L // first lookup after launch: WhatsApp may still be loading
        const val STEP_MS = 4_000L
        const val POLL_MS = 150L
        const val BACK_ATTEMPTS = 3
        const val BACK_SETTLE_MS = 500L
        const val SNAPSHOT_LINES = 12
        const val SNAPSHOT_CHARS = 400

        val SEARCH_BUTTON = arrayOf(
            NodeSelector(contentDesc = "Search"),
            NodeSelector(text = "Search"),
            NodeSelector(resourceId = "com.whatsapp:id/menuitem_search"),
            NodeSelector(resourceId = "com.whatsapp:id/search"),
        )
        val SEARCH_FIELD = arrayOf(
            NodeSelector(resourceId = "com.whatsapp:id/search_input"),
            NodeSelector(resourceId = "com.whatsapp:id/search_src_text"),
            NodeSelector(text = "Search…"),
            NodeSelector(text = "Search..."),
        )
        val MESSAGE_FIELD = arrayOf(
            NodeSelector(resourceId = "com.whatsapp:id/entry"),
            NodeSelector(contentDesc = "Type a message"),
            NodeSelector(text = "Message"),
        )
        val SEND_BUTTON = arrayOf(
            NodeSelector(contentDesc = "Send"),
            NodeSelector(resourceId = "com.whatsapp:id/send"),
        )
    }
}
