package org.stypox.dicio.skills.messaging.autosend

import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.view.accessibility.AccessibilityNodeInfo

class AccessibilityScreenNode(private val info: AccessibilityNodeInfo) : ScreenNode {
    private val boundsInScreen: Rect by lazy { Rect().also(info::getBoundsInScreen) }

    override val packageName: String? get() = info.packageName?.toString()
    override val viewId: String? get() = info.viewIdResourceName
    override val className: String? get() = info.className?.toString()
    override val text: String? get() = if (isShowingHint()) null else info.text?.toString()
    override val contentDescription: String? get() = info.contentDescription?.toString()
    override val isClickable: Boolean get() = info.isClickable
    override val isEditable: Boolean get() = info.isEditable
    override val isFocused: Boolean get() = info.isFocused
    override val isVisibleToUser: Boolean get() = info.isVisibleToUser
    override val top: Int get() = boundsInScreen.top
    override val bottom: Int get() = boundsInScreen.bottom

    override val children: List<ScreenNode> by lazy {
        (0 until info.childCount)
            .mapNotNull(info::getChild)
            .map(::AccessibilityScreenNode)
    }

    override fun click(): Boolean =
        info.performAction(AccessibilityNodeInfo.ACTION_CLICK)

    override fun setText(text: String): Boolean {
        val arguments = Bundle()
        arguments.putCharSequence(
            AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,
            text,
        )
        return info.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, arguments)
    }

    // before Android 8 an empty field may report its hint as text, which never equals the
    // confirmed text and so only cancels the send
    private fun isShowingHint(): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && info.isShowingHintText
}
