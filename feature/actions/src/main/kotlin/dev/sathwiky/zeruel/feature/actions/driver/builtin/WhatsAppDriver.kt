package dev.sathwiky.zeruel.feature.actions.driver.builtin

import dev.sathwiky.zeruel.core.model.ActionResult
import dev.sathwiky.zeruel.core.model.Tier
import dev.sathwiky.zeruel.feature.actions.control.AccessibilityController
import dev.sathwiky.zeruel.feature.actions.control.NodeSelector
import dev.sathwiky.zeruel.feature.actions.driver.ActionDescriptor
import dev.sathwiky.zeruel.feature.actions.driver.AppDriver
import dev.sathwiky.zeruel.feature.actions.security.SecureSurfaceGuard
import javax.inject.Inject

/** Drives WhatsApp via accessibility. send_message(to, text). Never sends on a secure surface. */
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
        controller.launchApp(packageName)
        val searchBtn = controller.waitForNode(NodeSelector(contentDesc = "Search"))
            ?: return ActionResult.Failure(Tier.ACCESSIBILITY, 0, "search button not found")
        controller.click(searchBtn)
        val searchField = controller.findNode(NodeSelector(resourceId = "com.whatsapp:id/search_input"))
            ?: controller.findNode(NodeSelector(text = "Search…"))
            ?: return ActionResult.Failure(Tier.ACCESSIBILITY, 0, "search field not found")
        controller.setText(searchField, to)
        val contact = controller.waitForNode(NodeSelector(text = to))
            ?: return ActionResult.Failure(Tier.ACCESSIBILITY, 0, "contact not found: $to")
        controller.click(contact)
        val input = controller.waitForNode(NodeSelector(resourceId = "com.whatsapp:id/entry"))
            ?: return ActionResult.Failure(Tier.ACCESSIBILITY, 0, "message field not found")
        controller.setText(input, text)
        val send = controller.findNode(NodeSelector(contentDesc = "Send"))
            ?: return ActionResult.Failure(Tier.ACCESSIBILITY, 0, "send button not found")
        controller.click(send)
        return ActionResult.Success(Tier.ACCESSIBILITY, 0, "sent to $to")
    }
}
