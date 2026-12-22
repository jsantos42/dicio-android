package org.stypox.dicio.skills.messaging.autosend

import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Context
import android.telephony.PhoneNumberUtils
import android.view.accessibility.AccessibilityManager
import org.stypox.dicio.skills.messaging.ChannelMessageSender
import org.stypox.dicio.skills.messaging.InternationalNumberFormatter
import org.stypox.dicio.skills.messaging.OutgoingMessage
import org.stypox.dicio.skills.messaging.SendResult
import org.stypox.dicio.skills.messaging.countryIsoCandidates
import org.stypox.dicio.skills.messaging.isDeviceLocked

/**
 * What [AutoSendMessageSender] needs from the phone.
 */
interface AutoSendPhone {
    fun isLocked(): Boolean

    fun isAccessibilityServiceEnabled(): Boolean

    /**
     * @return [number] in E.164 format, or null if no country code can be added to it
     */
    fun internationalNumberOf(number: String): String?

    /**
     * Sends SMS, and opens the chat apps for the user to tap send.
     */
    fun openForTapToSend(message: OutgoingMessage): SendResult

    fun openEmptySignalChat(internationalNumber: String): SendResult
}

class AndroidAutoSendPhone(private val context: Context) : AutoSendPhone {
    override fun isLocked(): Boolean = isDeviceLocked(context)

    override fun isAccessibilityServiceEnabled(): Boolean =
        isMessagingAccessibilityServiceEnabled(context)

    override fun internationalNumberOf(number: String): String? =
        InternationalNumberFormatter(
            countryIsoCandidates(context),
            PhoneNumberUtils::formatNumberToE164,
        ).format(number)

    override fun openForTapToSend(message: OutgoingMessage): SendResult =
        ChannelMessageSender.send(context, message)

    override fun openEmptySignalChat(internationalNumber: String): SendResult =
        ChannelMessageSender.openEmptySignalChat(context, internationalNumber)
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
