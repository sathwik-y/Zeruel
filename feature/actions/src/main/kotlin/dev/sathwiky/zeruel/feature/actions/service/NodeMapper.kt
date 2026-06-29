package dev.sathwiky.zeruel.feature.actions.service

import android.graphics.Rect
import android.view.accessibility.AccessibilityNodeInfo
import dev.sathwiky.zeruel.feature.actions.control.Bounds
import dev.sathwiky.zeruel.feature.actions.control.UiNode

/** Maps an Android accessibility node into the driver-facing [UiNode] abstraction. */
internal fun AccessibilityNodeInfo.toUiNode(): UiNode {
    val r = Rect().also { getBoundsInScreen(it) }
    return UiNode(
        id = viewIdResourceName,
        text = text?.toString(),
        contentDesc = contentDescription?.toString(),
        className = className?.toString(),
        clickable = isClickable,
        bounds = Bounds(r.left, r.top, r.right, r.bottom),
    )
}
