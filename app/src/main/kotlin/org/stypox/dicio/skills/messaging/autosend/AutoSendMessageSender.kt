package org.stypox.dicio.skills.messaging.autosend

import android.content.Context
import org.stypox.dicio.skills.messaging.MessageSender
import org.stypox.dicio.skills.messaging.OutgoingMessage
import org.stypox.dicio.skills.messaging.SendResult
import org.stypox.dicio.skills.messaging.isInternationalNumber
import java.util.concurrent.atomic.AtomicReference

// Private to this file, so that only AutoSendMessageSender, which receives the messages the user
// confirmed, can arm a send: Kotlin has no narrower visibility shared by a class and an object.
private val armedSend = AtomicReference<PendingAutoSend?>(null)

/**
 * The message, if any, that the accessibility service may send. Only [AutoSendMessageSender] can
 * arm one; here it can only be read, moved on to [PendingAutoSendState.TEXT_TYPED] once, or
 * removed.
 */
object PendingAutoSends {
    fun current(): PendingAutoSend? = armedSend.get()

    /**
     * @return whether [pending] was still armed and waiting for its text, so that it is typed at
     * most once
     */
    fun markTextTyped(pending: PendingAutoSend): Boolean =
        pending.state == PendingAutoSendState.WAITING_FOR_CHAT
            && armedSend.compareAndSet(pending, pending.copy(state = PendingAutoSendState.TEXT_TYPED))

    /**
     * @return whether [pending] was still armed, so that a send button is clicked at most once
     */
    fun remove(pending: PendingAutoSend): Boolean =
        armedSend.compareAndSet(pending, null)

    fun clear() {
        armedSend.set(null)
    }
}

/**
 * Sends messages the user confirmed like [phone][AutoSendPhone.openForTapToSend] does, except
 * that, if [isAutoSendOn], messages for chat apps are armed for the accessibility service to tap
 * send just before the chat is opened. Nothing is armed for SMS, on a locked phone, while the
 * accessibility service is disabled or without the contact's international number.
 *
 * @param phoneOf the phone as seen from a context, which tests replace
 * @param clock the current time in milliseconds, which must not jump (e.g.
 * `SystemClock::elapsedRealtime`)
 */
class AutoSendMessageSender(
    private val isAutoSendOn: Boolean,
    private val phoneOf: (Context) -> AutoSendPhone,
    private val clock: () -> Long,
) : MessageSender {
    override fun send(context: Context, message: OutgoingMessage): SendResult =
        send(phoneOf(context), message)

    internal fun send(phone: AutoSendPhone, message: OutgoingMessage): SendResult {
        val app = ChatApp.of(message.channel)
        return when {
            app == null || !isAutoSendOn || phone.isLocked() -> phone.openForTapToSend(message)
            !phone.isAccessibilityServiceEnabled() ->
                serviceDisabledResult(phone.openForTapToSend(message))
            else -> sendThroughApp(phone, app, message)
        }
    }

    private fun serviceDisabledResult(result: SendResult): SendResult =
        when (result) {
            SendResult.CHAT_OPENED,
            SendResult.CHAT_PICKER_OPENED -> SendResult.AUTO_SEND_SERVICE_DISABLED
            else -> result
        }

    private fun sendThroughApp(
        phone: AutoSendPhone,
        app: ChatApp,
        message: OutgoingMessage,
    ): SendResult {
        val number = internationalNumberOf(phone, message)
            ?: return phone.openForTapToSend(message)
        val pending = PendingAutoSend(app, message.contactName, number, message.text, clock())
        armedSend.set(pending)
        val result = try {
            openChat(phone, app, message, number)
        } catch (e: RuntimeException) {
            PendingAutoSends.remove(pending)
            throw e
        }
        return if (result == SendResult.CHAT_OPENED) {
            SendResult.AUTO_SENDING
        } else {
            PendingAutoSends.remove(pending)
            result
        }
    }

    private fun internationalNumberOf(phone: AutoSendPhone, message: OutgoingMessage): String? {
        val number = if (message.channel.needsInternationalNumber) {
            message.number
        } else {
            phone.internationalNumberOf(message.number)
        }
        return number?.takeIf(::isInternationalNumber)
    }

    // Signal's share screen is not bound to a recipient, so its chat is opened by number instead
    private fun openChat(
        phone: AutoSendPhone,
        app: ChatApp,
        message: OutgoingMessage,
        internationalNumber: String,
    ): SendResult = if (app.typesTextItself) {
        phone.openEmptySignalChat(internationalNumber)
    } else {
        phone.openForTapToSend(message)
    }
}
