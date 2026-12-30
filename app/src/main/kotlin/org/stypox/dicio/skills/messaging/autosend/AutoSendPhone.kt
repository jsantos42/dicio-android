package org.stypox.dicio.skills.messaging.autosend

import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Context
import android.view.accessibility.AccessibilityManager
import org.stypox.dicio.skills.messaging.ChannelMessageSender
import org.stypox.dicio.skills.messaging.OutgoingMessage
import org.stypox.dicio.skills.messaging.SendResult
import org.stypox.dicio.skills.messaging.isDeviceLocked

/**
 * What [AutoSendMessageSender] needs from the phone.
 */
interface AutoSendPhone {
    fun isLocked(): Boolean

    fun isAccessibilityServiceEnabled(): Boolean

    /**
     * Sends SMS, and opens the chat apps for the user to tap send.
     */
    fun openForTapToSend(message: OutgoingMessage): SendResult

    /**
     * Opens the chat of [message]'s E.164 number in a cleared task, for the accessibility service
     * to tap send.
     */
    fun openChatForAutoSend(message: OutgoingMessage): SendResult
}

class AndroidAutoSendPhone(private val context: Context) : AutoSendPhone {
    override fun isLocked(): Boolean = isDeviceLocked(context)

    override fun isAccessibilityServiceEnabled(): Boolean =
        isMessagingAccessibilityServiceEnabled(context)

    override fun openForTapToSend(message: OutgoingMessage): SendResult =
        ChannelMessageSender.send(context, message)

    override fun openChatForAutoSend(message: OutgoingMessage): SendResult =
        ChannelMessageSender.openChatForAutoSend(context, message)
}

fun isMessagingAccessibilityServiceEnabled(context: Context): Boolean {
    val manager = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as AccessibilityManager?
        ?: return false
    return manager
        .getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
        .map { it.resolveInfo.serviceInfo }
        .any {
            it.packageName == context.packageName
                && it.name == MessagingAccessibilityService::class.java.name
        }
}
