package org.stypox.dicio.skills.messaging.autosend

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.widget.Toast
import org.stypox.dicio.R
import org.stypox.dicio.skills.messaging.isDeviceLocked

/**
 * Taps send in WhatsApp, Telegram and Signal right after the user confirmed a message by voice,
 * only for that message and that chat. All decisions are taken by [handleChatAppEvent]; whenever
 * a pending send is given up, including when it expires, the user is told to tap send themselves.
 */
class MessagingAccessibilityService : AccessibilityService() {
    private val handler = Handler(Looper.getMainLooper())
    private val expiryCheck = Runnable {
        if (expirePendingAutoSend(SystemClock.elapsedRealtime(), ::activeWindow)) {
            reportNotSent(DisarmReason.EXPIRED)
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        val action = handleChatAppEvent(
            event = ChatAppEvent(
                packageName = event.packageName?.toString(),
                opensWindow = event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED,
            ),
            nowMillis = SystemClock.elapsedRealtime(),
            window = ::activeWindow,
            isDeviceLocked = { isDeviceLocked(this) },
        )
        if (action is AutoSendAction.Disarm) {
            reportNotSent(action.reason)
        }
        scheduleExpiryCheck()
    }

    override fun onInterrupt() = Unit

    override fun onUnbind(intent: Intent?): Boolean {
        handler.removeCallbacks(expiryCheck)
        PendingAutoSends.clear()
        return super.onUnbind(intent)
    }

    private fun activeWindow(): ScreenNode? =
        rootInActiveWindow?.let(::AccessibilityScreenNode)

    private fun scheduleExpiryCheck() {
        val pending = PendingAutoSends.current() ?: return
        handler.removeCallbacks(expiryCheck)
        handler.postDelayed(
            expiryCheck,
            pending.millisUntilExpiryAfter(SystemClock.elapsedRealtime()),
        )
    }

    // the toast holds no message text, name or number, since anyone may be looking at the screen
    private fun reportNotSent(reason: DisarmReason) {
        Log.i(TAG, "Automatic send cancelled: $reason")
        Toast.makeText(this, R.string.skill_messaging_auto_send_not_sent, Toast.LENGTH_SHORT)
            .show()
    }

    companion object {
        private const val TAG = "MessagingAccessibility"
    }
}
