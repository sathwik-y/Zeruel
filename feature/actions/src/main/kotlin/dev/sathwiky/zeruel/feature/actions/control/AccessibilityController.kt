package dev.sathwiky.zeruel.feature.actions.control

/**
 * Everything a driver can do to the device UI. Implemented on-device by the accessibility service
 * and by a fake in tests, so driver logic is verifiable without a phone.
 */
interface AccessibilityController {
    suspend fun launchApp(packageName: String): Boolean
    suspend fun findNode(selector: NodeSelector): UiNode?
    suspend fun waitForNode(selector: NodeSelector, timeoutMs: Long = 5_000): UiNode?
    suspend fun click(node: UiNode): Boolean
    suspend fun setText(node: UiNode, text: String): Boolean
    suspend fun scroll(direction: ScrollDirection): Boolean
    suspend fun globalAction(action: GlobalAction): Boolean
    suspend fun tap(x: Int, y: Int): Boolean
    suspend fun currentPackage(): String?
    suspend fun isSecureSurface(): Boolean

    /** A newline-joined textual snapshot of the visible screen (text + content descriptions). */
    suspend fun snapshotText(): String
}
