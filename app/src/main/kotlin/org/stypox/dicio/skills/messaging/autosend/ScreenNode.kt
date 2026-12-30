package org.stypox.dicio.skills.messaging.autosend

/**
 * A view in the window of another app, as seen by the accessibility service. It abstracts
 * Android's `AccessibilityNodeInfo` so that finding the chat parts can be tested without Android.
 *
 * @param text the text shown, or null if there is none or the view only shows its hint
 * @param top the top edge in screen coordinates
 * @param bottom the bottom edge in screen coordinates
 */
interface ScreenNode {
    val packageName: String?
    val viewId: String?
    val className: String?
    val text: String?
    val contentDescription: String?
    val isClickable: Boolean
    val isEditable: Boolean
    val isFocused: Boolean
    val isVisibleToUser: Boolean
    val top: Int
    val bottom: Int
    val children: List<ScreenNode>

    fun click(): Boolean

    fun setText(text: String): Boolean
}
