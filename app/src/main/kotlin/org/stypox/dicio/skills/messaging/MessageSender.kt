package org.stypox.dicio.skills.messaging

import android.content.Context

/**
 * The most parts an SMS may be split into: longer texts are more likely dictated by mistake, and
 * each part is charged separately.
 */
const val MAX_SMS_PARTS = 6

/**
 * @param number the number as stored in the contact for SMS, in E.164 format for the channels
 * that [MessagingChannel.needsInternationalNumber]
 */
data class OutgoingMessage(
    val contactName: String,
    val number: String,
    val channel: MessagingChannel,
    val text: String,
) {
    // the number and the text are private, keep them out of logs and crash reports
    override fun toString(): String = "OutgoingMessage(channel=$channel)"
}

enum class SendResult {
    /**
     * The SMS was handed to the system, which does not mean that it was delivered.
     */
    SMS_SENDING,
    SMS_TOO_LONG,
    SMS_UNAVAILABLE,
    SMS_PERMISSION_MISSING,
    CHAT_OPENED,
    CHAT_PICKER_OPENED,
    APP_NOT_INSTALLED,

    /**
     * The chat was opened and the accessibility service will tap send, which happens later.
     */
    AUTO_SENDING,

    /**
     * The chat was opened for the user to tap send, since automatic sending is on but its
     * accessibility service is disabled.
     */
    AUTO_SEND_SERVICE_DISABLED,
}

fun isTooLongForSms(partCount: Int): Boolean =
    partCount > MAX_SMS_PARTS

/**
 * Sends a message the user has confirmed. Every confirmed message goes through this interface,
 * so behaviours that apply after the confirmation can wrap an implementation of it.
 */
fun interface MessageSender {
    fun send(context: Context, message: OutgoingMessage): SendResult
}
