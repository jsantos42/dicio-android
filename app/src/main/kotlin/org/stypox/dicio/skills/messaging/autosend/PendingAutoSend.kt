package org.stypox.dicio.skills.messaging.autosend

/**
 * How long after the chat app is opened the accessibility service may still tap send: long enough
 * for the app to start, short enough that the user cannot have started doing something else.
 */
const val AUTO_SEND_TIMEOUT_MILLIS = 10_000L

enum class PendingAutoSendState {
    WAITING_FOR_CHAT,

    /**
     * The confirmed text was typed into the input field, which happens at most once.
     */
    TEXT_TYPED,
}

/**
 * A message the user confirmed by voice, which the accessibility service may send once in [app],
 * only to the chat with [contactName] or [internationalNumber] and only with exactly [text].
 *
 * @param armedAtMillis when the chat app was opened, according to the clock that never jumps
 * (`SystemClock.elapsedRealtime`)
 */
data class PendingAutoSend(
    val app: ChatApp,
    val contactName: String,
    val internationalNumber: String,
    val text: String,
    val armedAtMillis: Long,
    val state: PendingAutoSendState = PendingAutoSendState.WAITING_FOR_CHAT,
) {
    fun isLiveAt(nowMillis: Long): Boolean =
        nowMillis - armedAtMillis in 0..AUTO_SEND_TIMEOUT_MILLIS

    // the contact, the number and the text are private, keep them out of logs and crash reports
    override fun toString(): String = "PendingAutoSend(app=$app, state=$state)"
}
