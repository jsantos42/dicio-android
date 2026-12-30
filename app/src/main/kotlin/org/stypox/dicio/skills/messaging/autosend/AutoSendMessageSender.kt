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
 * arm one; here it can only be read, moved on through [PendingAutoSendState] once per state, or
 * removed.
 */
object PendingAutoSends {
    fun current(): PendingAutoSend? = armedSend.get()

    /**
     * Records that the chat app showed a new window after [pending] was armed.
     *
     * @return [pending] as it is now armed, i.e. moved on to [PendingAutoSendState.CHAT_OPENED] if
     * it was still armed and waiting for the chat, otherwise unchanged
     */
    fun markChatOpened(pending: PendingAutoSend): PendingAutoSend {
        if (pending.state != PendingAutoSendState.WAITING_FOR_CHAT) {
            return pending
        }
        val opened = pending.copy(state = PendingAutoSendState.CHAT_OPENED)
        return if (armedSend.compareAndSet(pending, opened)) opened else pending
    }

    /**
     * @return whether [pending] was still armed and its chat opened, so that the text is typed at
     * most once and only into a chat shown after arming
     */
    fun markTextTyped(pending: PendingAutoSend): Boolean =
        pending.state == PendingAutoSendState.CHAT_OPENED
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
 * that, if [isAutoSendOn], messages for chat apps that [OutgoingMessage.canAutoSend] are armed for
 * the accessibility service to tap send just before their chat is opened in a cleared task. Nothing
 * is armed for SMS, on a locked phone or while the accessibility service is disabled. No number is
 * computed here: the chat is opened with the number the user confirmed.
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
            !message.canAutoSend || !isInternationalNumber(message.number) ->
                phone.openForTapToSend(message)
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
        val pending =
            PendingAutoSend(app, message.contactName, message.number, message.text, clock())
        armedSend.set(pending)
        val result = try {
            phone.openChatForAutoSend(message)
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
}
