package dev.sathwiky.zeruel.feature.actions.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Intent
import android.graphics.Path
import android.os.Bundle
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import dev.sathwiky.zeruel.feature.actions.control.AccessibilityController
import dev.sathwiky.zeruel.feature.actions.control.GlobalAction
import dev.sathwiky.zeruel.feature.actions.control.NodeSelector
import dev.sathwiky.zeruel.feature.actions.control.ScrollDirection
import dev.sathwiky.zeruel.feature.actions.control.UiNode
import kotlinx.coroutines.delay

/**
 * The single AccessibilityService. Exposes itself as an [AccessibilityController] via a static
 * holder so the action ladder can drive it. On-device behaviour is verified on the device; the
 * logic that *uses* this is unit-tested through [AccessibilityController] fakes.
 */
class ZeruelAccessibilityService : AccessibilityService(), AccessibilityController {

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onDestroy() {
        if (instance === this) instance = null
        super.onDestroy()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) { /* used in later phases */ }

    override fun onInterrupt() { /* no-op */ }

    // --- AccessibilityController ---

    override suspend fun launchApp(packageName: String): Boolean {
        val intent = packageManager.getLaunchIntentForPackage(packageName) ?: return false
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        startActivity(intent)
        delay(SETTLE_MS)
        return true
    }

    override suspend fun findNode(selector: NodeSelector): UiNode? = findInfo(selector)?.toUiNode()

    override suspend fun waitForNode(selector: NodeSelector, timeoutMs: Long): UiNode? {
        val deadline = SystemClock.uptimeMillis() + timeoutMs
        while (SystemClock.uptimeMillis() < deadline) {
            findInfo(selector)?.let { return it.toUiNode() }
            delay(POLL_MS)
        }
        return null
    }

    override suspend fun click(node: UiNode): Boolean {
        val info = relocate(node) ?: return false
        // The matched node may be a non-clickable label inside a clickable row; Android does not
        // bubble ACTION_CLICK to the parent, so walk up to the first clickable ancestor.
        var target: AccessibilityNodeInfo? = info
        while (target != null && !target.isClickable) target = target.parent
        return (target ?: info).performAction(AccessibilityNodeInfo.ACTION_CLICK)
    }

    override suspend fun setText(node: UiNode, text: String): Boolean {
        val info = relocate(node) ?: return false
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        }
        return info.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
    }

    /** Re-find a node we handed to a driver, by id, then contentDesc, then text. */
    private fun relocate(node: UiNode): AccessibilityNodeInfo? =
        node.id?.let { byId(it) }
            ?: node.contentDesc?.let { desc -> rootInActiveWindow?.let { findByContentDesc(it, desc) } }
            ?: node.text?.let { byText(it) }

    override suspend fun scroll(direction: ScrollDirection): Boolean =
        rootInActiveWindow?.performAction(
            if (direction == ScrollDirection.DOWN || direction == ScrollDirection.RIGHT) {
                AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
            } else {
                AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
            },
        ) ?: false

    override suspend fun globalAction(action: GlobalAction): Boolean = performGlobalAction(
        when (action) {
            GlobalAction.HOME -> GLOBAL_ACTION_HOME
            GlobalAction.BACK -> GLOBAL_ACTION_BACK
            GlobalAction.RECENTS -> GLOBAL_ACTION_RECENTS
            GlobalAction.NOTIFICATIONS -> GLOBAL_ACTION_NOTIFICATIONS
        },
    )

    override suspend fun tap(x: Int, y: Int): Boolean {
        val path = Path().apply { moveTo(x.toFloat(), y.toFloat()) }
        val stroke = GestureDescription.StrokeDescription(path, 0, 50)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        return dispatchGesture(gesture, null, null)
    }

    override suspend fun currentPackage(): String? = rootInActiveWindow?.packageName?.toString()

    override suspend fun isSecureSurface(): Boolean {
        // Heuristic: if we cannot read the active window content, treat it as a protected surface.
        return rootInActiveWindow == null
    }

    override suspend fun snapshotText(): String {
        val root = rootInActiveWindow ?: return "(no foreground window — is the screen on?)"
        val lines = mutableListOf<String>()
        collectText(root, lines, depth = 0)
        val pkg = root.packageName?.toString()?.let { "[$it]" } ?: ""
        val body = lines.distinct().take(MAX_SNAPSHOT_LINES).joinToString("\n")
        return (pkg + "\n" + body).trim().ifEmpty { "(no readable text on screen)" }
    }

    private fun collectText(node: AccessibilityNodeInfo?, out: MutableList<String>, depth: Int) {
        if (node == null || depth > MAX_DEPTH || out.size >= MAX_SNAPSHOT_LINES) return
        // Never surface secret fields (passwords, OTP entry) in a snapshot — this text is written to
        // the ledger and returned over MCP's read_screen to remote clients.
        if (node.isPassword) {
            out.add("[password field]")
        } else {
            val text = node.text?.toString()?.trim()
            val desc = node.contentDescription?.toString()?.trim()
            when {
                !text.isNullOrEmpty() -> out.add(text)
                !desc.isNullOrEmpty() -> out.add(desc)
            }
        }
        for (i in 0 until node.childCount) collectText(node.getChild(i), out, depth + 1)
    }

    // --- helpers ---

    private fun byId(id: String): AccessibilityNodeInfo? =
        rootInActiveWindow?.findAccessibilityNodeInfosByViewId(id)?.firstOrNull()

    private fun byText(text: String): AccessibilityNodeInfo? =
        rootInActiveWindow?.findAccessibilityNodeInfosByText(text)?.firstOrNull()

    /**
     * Resolve a selector to a node, honouring its exclusion/clickable filters. Text lookups can
     * return several nodes (e.g. the search box AND the result row both contain the contact name);
     * the filters let a driver skip the wrong one.
     */
    private fun findInfo(selector: NodeSelector): AccessibilityNodeInfo? {
        val candidates: List<AccessibilityNodeInfo> = when {
            selector.resourceId != null ->
                rootInActiveWindow?.findAccessibilityNodeInfosByViewId(selector.resourceId).orEmpty()
            selector.text != null ->
                rootInActiveWindow?.findAccessibilityNodeInfosByText(selector.text).orEmpty()
            selector.contentDesc != null ->
                rootInActiveWindow?.let { findByContentDesc(it, selector.contentDesc) }?.let { listOf(it) }.orEmpty()
            else -> emptyList()
        }
        return candidates.firstOrNull { selector.accepts(it.className?.toString(), it.isClickable) }
    }

    private fun findByContentDesc(root: AccessibilityNodeInfo, desc: String): AccessibilityNodeInfo? {
        if (root.contentDescription?.toString() == desc) return root
        for (i in 0 until root.childCount) {
            root.getChild(i)?.let { child ->
                findByContentDesc(child, desc)?.let { return it }
            }
        }
        return null
    }

    companion object {
        @Volatile
        var instance: ZeruelAccessibilityService? = null
            private set

        private const val SETTLE_MS = 1_200L
        private const val POLL_MS = 200L
        private const val MAX_DEPTH = 40
        private const val MAX_SNAPSHOT_LINES = 80
    }
}
