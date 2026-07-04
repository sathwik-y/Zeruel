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
    /** Selectors (matched by any set field) that should report "not found". */
    private val absent: List<NodeSelector> = emptyList(),
    /** If true, every [click] returns false (node present but not actionable). */
    private val clickFails: Boolean = false,
    /** If true, every [setText] returns false. */
    private val setTextFails: Boolean = false,
    /**
     * Models WhatsApp resumed inside a conversation: the search affordance is hidden until a BACK
     * global action returns to the chat list.
     */
    private val hideSearchUntilBack: Boolean = false,
    /** If true, [launchApp] returns false (app not installed). */
    private val launchFails: Boolean = false,
) : AccessibilityController {
    val calls = mutableListOf<String>()
    private var currentPkg: String? = null
    private var backedOut = false

    private fun searchHidden(sel: NodeSelector): Boolean =
        hideSearchUntilBack && !backedOut && (
            sel.text.equals("Search", ignoreCase = true) ||
                sel.contentDesc.equals("Search", ignoreCase = true) ||
                sel.resourceId?.contains("search") == true
            )

    private fun node(sel: NodeSelector) = UiNode(
        id = sel.resourceId,
        text = sel.text,
        contentDesc = sel.contentDesc,
        // A synthetic result row: clickable, and not the excluded class, so it passes the filter.
        className = "android.widget.TextView",
        clickable = true,
        bounds = Bounds(0, 0, 100, 50),
    )

    private fun isAbsent(sel: NodeSelector): Boolean = absent.any { a ->
        (a.resourceId != null && a.resourceId == sel.resourceId) ||
            (a.text != null && a.text == sel.text) ||
            (a.contentDesc != null && a.contentDesc == sel.contentDesc)
    }

    override suspend fun launchApp(packageName: String): Boolean {
        calls.add("launchApp:$packageName")
        if (launchFails) return false
        currentPkg = packageName
        return true
    }

    private fun present(sel: NodeSelector): Boolean = nodesPresent && !isAbsent(sel) && !searchHidden(sel)

    override suspend fun findNode(selector: NodeSelector): UiNode? {
        calls.add("findNode:$selector")
        return if (present(selector)) node(selector) else null
    }

    override suspend fun waitForNode(selector: NodeSelector, timeoutMs: Long): UiNode? {
        calls.add("waitForNode:$selector")
        return if (present(selector)) node(selector) else null
    }

    override suspend fun click(node: UiNode): Boolean {
        calls.add("click:${node.id ?: node.text ?: node.contentDesc}")
        return !clickFails
    }

    override suspend fun setText(node: UiNode, text: String): Boolean {
        calls.add("setText:${node.id ?: node.text ?: node.contentDesc}=$text")
        return !setTextFails
    }

    override suspend fun scroll(direction: ScrollDirection): Boolean {
        calls.add("scroll:$direction")
        return true
    }

    override suspend fun globalAction(action: GlobalAction): Boolean {
        calls.add("global:$action")
        if (action == GlobalAction.BACK) backedOut = true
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
