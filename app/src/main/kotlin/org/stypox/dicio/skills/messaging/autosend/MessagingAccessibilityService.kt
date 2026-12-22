package org.stypox.dicio.skills.messaging.autosend

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.os.SystemClock
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import org.stypox.dicio.skills.messaging.isDeviceLocked

/**
 * Taps send in WhatsApp, Telegram and Signal right after the user confirmed a message by voice,
 * only for that message and that chat. All decisions are taken by [handleChatAppEvent].
 */
class MessagingAccessibilityService : AccessibilityService() {
    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        val action = handleChatAppEvent(
            eventPackage = event.packageName?.toString(),
            nowMillis = SystemClock.elapsedRealtime(),
            window = { rootInActiveWindow?.let(::AccessibilityScreenNode) },
            isDeviceLocked = { isDeviceLocked(this) },
        )
        if (action is AutoSendAction.Disarm) {
            Log.i(TAG, "Automatic send cancelled: ${action.reason}")
        }
    }

    override fun onInterrupt() = Unit

    override fun onUnbind(intent: Intent?): Boolean {
        PendingAutoSends.clear()
        return super.onUnbind(intent)
    }

    companion object {
        private const val TAG = "MessagingAccessibility"
    }
}
