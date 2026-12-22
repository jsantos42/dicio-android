package org.stypox.dicio.skills.messaging

import android.content.Context

/**
 * @param number the number as stored in the contact for SMS, in E.164 format for the channels
 * that [MessagingChannel.needsInternationalNumber]
 */
data class OutgoingMessage(
    val contactName: String,
    val number: String,
    val channel: MessagingChannel,
    val text: String,
)

enum class SendResult {
    SENT,
    CHAT_OPENED,
    CHAT_PICKER_OPENED,
    APP_NOT_INSTALLED,
}

/**
 * Sends a message the user has confirmed. Every confirmed message goes through this interface,
 * so behaviours that apply after the confirmation can wrap an implementation of it.
 */
fun interface MessageSender {
    fun send(context: Context, message: OutgoingMessage): SendResult
}
