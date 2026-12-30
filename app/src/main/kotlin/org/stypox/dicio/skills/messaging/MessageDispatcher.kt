package org.stypox.dicio.skills.messaging

import org.dicio.skill.skill.SkillOutput
import org.dicio.skill.standard.StandardRecognizerData
import org.stypox.dicio.sentences.Sentences.UtilYesNo

/**
 * How long a confirmation stays valid: a "yes" said later, maybe by someone else near a phone left
 * unattended, does not send the message.
 */
const val CONFIRMATION_TIMEOUT_MILLIS = 2 * 60 * 1000L

/**
 * How many unclear answers to a confirmation are asked again before cancelling the message.
 */
const val MAX_UNCLEAR_CONFIRMATION_ANSWERS = 2

/**
 * A message waiting for the user to confirm it.
 *
 * @param askedAtMillis when the confirmation was first asked, according to the dispatcher's clock
 * @param unclearAnswers how many unclear answers the user has given so far
 */
data class PendingMessage(
    val message: OutgoingMessage,
    val askedAtMillis: Long,
    val unclearAnswers: Int = 0,
)

enum class SendDecision {
    SEND,
    EXPIRED,
    LOCKED,
}

/**
 * Decides, when the user confirms, whether the message can still be sent.
 *
 * @param elapsedMillis the time passed since the confirmation was asked
 */
fun decideSend(
    channel: MessagingChannel,
    isDeviceLocked: Boolean,
    allowSmsWhenLocked: Boolean,
    elapsedMillis: Long,
): SendDecision = when {
    isConfirmationExpired(elapsedMillis) -> SendDecision.EXPIRED
    !isChannelAvailable(isDeviceLocked, channel, allowSmsWhenLocked) -> SendDecision.LOCKED
    else -> SendDecision.SEND
}

/**
 * @param elapsedMillis the time passed since the confirmation was asked
 */
fun isConfirmationExpired(elapsedMillis: Long): Boolean =
    elapsedMillis > CONFIRMATION_TIMEOUT_MILLIS

/**
 * Asks the user to confirm messages and sends them once confirmed, checking again at that moment
 * that the phone is unlocked and that the confirmation has not expired.
 *
 * @param sendMessage sends a confirmed message (on Android through a [MessageSender])
 * @param clock the current time in milliseconds, which must not jump (e.g.
 * `SystemClock::elapsedRealtime`)
 */
class MessageDispatcher(
    val yesNoData: StandardRecognizerData<UtilYesNo>,
    private val sendMessage: suspend (OutgoingMessage) -> SendResult,
    private val isDeviceLocked: () -> Boolean,
    private val allowSmsWhenLocked: Boolean,
    private val clock: () -> Long,
) {
    fun confirm(message: OutgoingMessage): SkillOutput =
        MessagingOutput.Confirm(PendingMessage(message, clock()), this)

    fun isExpired(pending: PendingMessage): Boolean =
        isConfirmationExpired(clock() - pending.askedAtMillis)

    suspend fun onAnswer(pending: PendingMessage, answer: ConfirmationAnswer): SkillOutput =
        when (answer) {
            ConfirmationAnswer.SEND -> send(pending)
            ConfirmationAnswer.CANCEL -> MessagingOutput.Cancelled
            ConfirmationAnswer.UNCLEAR -> askAgain(pending)
        }

    private fun askAgain(pending: PendingMessage): SkillOutput =
        if (pending.unclearAnswers < MAX_UNCLEAR_CONFIRMATION_ANSWERS) {
            MessagingOutput.Confirm(pending.copy(unclearAnswers = pending.unclearAnswers + 1), this)
        } else {
            MessagingOutput.Cancelled
        }

    private suspend fun send(pending: PendingMessage): SkillOutput {
        val message = pending.message
        val decision = decideSend(
            channel = message.channel,
            isDeviceLocked = isDeviceLocked(),
            allowSmsWhenLocked = allowSmsWhenLocked,
            elapsedMillis = clock() - pending.askedAtMillis,
        )
        return when (decision) {
            SendDecision.SEND -> MessagingOutput.Delivered(message, sendMessage(message))
            SendDecision.EXPIRED -> MessagingOutput.Expired
            SendDecision.LOCKED -> MessagingOutput.UnlockFirst(message.channel)
        }
    }
}
