package dev.sathwiky.zeruel.feature.actions

import dev.sathwiky.zeruel.feature.actions.control.AccessibilityController
import dev.sathwiky.zeruel.feature.actions.control.Bounds
import dev.sathwiky.zeruel.feature.actions.control.GlobalAction
import dev.sathwiky.zeruel.feature.actions.control.NodeSelector
import dev.sathwiky.zeruel.feature.actions.control.ScrollDirection
import dev.sathwiky.zeruel.feature.actions.control.UiNode

/**
 * In-memory [AccessibilityController] for pure-JVM driver tests. Records every call and returns a
 * synthetic node for any selector (unless [nodesPresent] is false). [secure] forces the
 * secure-surface guard.
 */
class FakeAccessibilityController(
    private val secure: Boolean = false,
    private val nodesPresent: Boolean = true,
) : AccessibilityController {
    val calls = mutableListOf<String>()
    private var currentPkg: String? = null

    private fun node(sel: NodeSelector) = UiNode(
        id = sel.resourceId,
        text = sel.text,
        contentDesc = sel.contentDesc,
        className = "android.widget.View",
        clickable = true,
        bounds = Bounds(0, 0, 100, 50),
    )

    override suspend fun launchApp(packageName: String): Boolean {
        calls.add("launchApp:$packageName")
        currentPkg = packageName
        return true
    }

    override suspend fun findNode(selector: NodeSelector): UiNode? {
        calls.add("findNode:$selector")
        return if (nodesPresent) node(selector) else null
    }

    override suspend fun waitForNode(selector: NodeSelector, timeoutMs: Long): UiNode? {
        calls.add("waitForNode:$selector")
        return if (nodesPresent) node(selector) else null
    }

    override suspend fun click(node: UiNode): Boolean {
        calls.add("click:${node.id ?: node.text ?: node.contentDesc}")
        return true
    }

    override suspend fun setText(node: UiNode, text: String): Boolean {
        calls.add("setText:${node.id}=$text")
        return true
    }

    override suspend fun scroll(direction: ScrollDirection): Boolean {
        calls.add("scroll:$direction")
        return true
    }

    override suspend fun globalAction(action: GlobalAction): Boolean {
        calls.add("global:$action")
        return true
    }

    override suspend fun tap(x: Int, y: Int): Boolean {
        calls.add("tap:$x,$y")
        return true
    }

    override suspend fun currentPackage(): String? = currentPkg

    override suspend fun isSecureSurface(): Boolean = secure

    override suspend fun snapshotText(): String {
        calls.add("snapshotText")
        return "[fake-screen]\nHome\nSettings"
    }
}
