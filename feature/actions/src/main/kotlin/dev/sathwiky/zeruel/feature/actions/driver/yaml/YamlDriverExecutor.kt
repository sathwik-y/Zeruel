package dev.sathwiky.zeruel.feature.actions.driver.yaml

import dev.sathwiky.zeruel.core.model.ActionResult
import dev.sathwiky.zeruel.core.model.Tier
import dev.sathwiky.zeruel.feature.actions.control.AccessibilityController
import dev.sathwiky.zeruel.feature.actions.control.GlobalAction
import dev.sathwiky.zeruel.feature.actions.control.NodeSelector
import dev.sathwiky.zeruel.feature.actions.control.ScrollDirection

/** Executes a parsed [YamlAction] against an [AccessibilityController] (Tier 2). */
class YamlDriverExecutor(private val controller: AccessibilityController) {

    suspend fun execute(
        driverPackage: String,
        action: YamlAction,
        params: Map<String, String>,
    ): ActionResult {
        if (controller.isSecureSurface()) {
            return ActionResult.RequiresManual(
                Tier.ACCESSIBILITY,
                0,
                "secure surface — manual confirmation required",
            )
        }
        for (step in action.steps) {
            val outcome = runStep(driverPackage, step, params)
            if (outcome != null) return outcome
        }
        return ActionResult.Success(Tier.ACCESSIBILITY, 0, "completed ${action.name}")
    }

    /** Returns a terminal [ActionResult] to short-circuit, or null to continue. */
    private suspend fun runStep(pkg: String, step: YamlStep, params: Map<String, String>): ActionResult? =
        when (step.type) {
            "launch_app" -> if (controller.launchApp(pkg)) null else fail("launch failed")
            "wait_for_node" -> {
                val sel = step.selector.toNodeSelector(params)
                if (controller.waitForNode(sel) == null) fail("node not found: $sel") else null
            }
            "tap" -> {
                val sel = step.selector.toNodeSelector(params)
                val node = controller.findNode(sel) ?: return fail("tap target not found: $sel")
                if (controller.click(node)) null else fail("tap failed")
            }
            "type_text" -> {
                val sel = NodeSelector(resourceId = step.target)
                val node = controller.findNode(sel) ?: return fail("input not found: ${step.target}")
                val value = (step.text ?: "").substitute(params)
                if (controller.setText(node, value)) null else fail("type failed")
            }
            "scroll" -> if (controller.scroll(ScrollDirection.DOWN)) null else fail("scroll failed")
            "back" -> if (controller.globalAction(GlobalAction.BACK)) null else fail("back failed")
            "home" -> if (controller.globalAction(GlobalAction.HOME)) null else fail("home failed")
            else -> fail("unknown step type: ${step.type}")
        }

    private fun fail(reason: String) = ActionResult.Failure(Tier.ACCESSIBILITY, 0, reason)

    private fun YamlSelector?.toNodeSelector(params: Map<String, String>): NodeSelector =
        NodeSelector(
            resourceId = this?.resourceId?.substitute(params),
            text = this?.text?.substitute(params),
            contentDesc = this?.contentDesc?.substitute(params),
        )

    private fun String.substitute(params: Map<String, String>): String =
        params.entries.fold(this) { acc, (k, v) -> acc.replace("{$k}", v) }
}
