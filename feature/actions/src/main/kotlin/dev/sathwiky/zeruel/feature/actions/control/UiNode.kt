package dev.sathwiky.zeruel.feature.actions.control

/**
 * A way to locate a node in the current screen. At least one of [resourceId]/[text]/[contentDesc]
 * should be non-null. [excludeClassName] rejects matches whose class name contains that substring
 * (e.g. to skip the search `EditText` when picking a contact row whose text is the same string),
 * and [clickableOnly] keeps only clickable matches.
 */
data class NodeSelector(
    val resourceId: String? = null,
    val text: String? = null,
    val contentDesc: String? = null,
    val excludeClassName: String? = null,
    val clickableOnly: Boolean = false,
) {
    val isEmpty: Boolean get() = resourceId == null && text == null && contentDesc == null

    /** Whether a candidate node passes the exclusion/clickable filters. */
    fun accepts(className: String?, clickable: Boolean): Boolean {
        if (excludeClassName != null && className?.contains(excludeClassName, ignoreCase = true) == true) return false
        if (clickableOnly && !clickable) return false
        return true
    }
}

/** Screen-space rectangle of a node. */
data class Bounds(val left: Int, val top: Int, val right: Int, val bottom: Int) {
    val centerX: Int get() = (left + right) / 2
    val centerY: Int get() = (top + bottom) / 2
}

/** Driver-facing abstraction over an accessibility node — no Android types leak to drivers. */
data class UiNode(
    val id: String?,
    val text: String?,
    val contentDesc: String?,
    val className: String?,
    val clickable: Boolean,
    val bounds: Bounds,
)

enum class ScrollDirection { UP, DOWN, LEFT, RIGHT }

enum class GlobalAction { HOME, BACK, RECENTS, NOTIFICATIONS }
