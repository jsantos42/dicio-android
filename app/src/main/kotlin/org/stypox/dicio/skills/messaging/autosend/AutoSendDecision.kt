package org.stypox.dicio.skills.messaging.autosend

import org.stypox.dicio.skills.messaging.normalizedWords
import java.text.Normalizer

/**
 * What the accessibility service sees of a chat app's window, limited to what [decideAutoSend]
 * needs.
 *
 * @param titleTexts the texts that may be the chat title, empty if none was found
 * @param inputText the text in the message input field, empty if it only shows its hint, or null
 * if there is no input field
 */
interface ChatScreen {
    val packageName: String?
    val titleTexts: List<String>
    val inputText: String?
    val hasSendButton: Boolean
}

sealed interface AutoSendAction {
    /**
     * The screen is not ready yet: keep the pending send until it expires.
     */
    data object Wait : AutoSendAction

    /**
     * Type the confirmed text into the empty input field, for apps that open the chat without it.
     */
    data object SetText : AutoSendAction

    data object ClickSend : AutoSendAction

    data class Disarm(val reason: DisarmReason) : AutoSendAction
}

enum class DisarmReason {
    EXPIRED,
    DEVICE_LOCKED,
    WRONG_CHAT,

    /**
     * The input field holds something else than exactly the confirmed text, e.g. a draft merged
     * with it.
     */
    TEXT_MISMATCH,

    /**
     * The input field of an app that does not receive the text already holds a draft.
     */
    EXISTING_DRAFT,
}

/**
 * Decides what the accessibility service does with [screen] for [pending]. Sending requires that
 * [pending] is live, that [screen] belongs to its app, that the phone is unlocked, that the title
 * is the contact's, that the input field holds exactly the confirmed text and that the send
 * button is there. A locked phone or anything on the chat screen that contradicts [pending]
 * disarms it; anything not shown yet, including another app's window, waits.
 */
fun decideAutoSend(
    pending: PendingAutoSend,
    nowMillis: Long,
    isDeviceLocked: Boolean,
    screen: ChatScreen,
): AutoSendAction {
    val inputText = screen.inputText?.let(::comparableMessageText)
    return when {
        !pending.isLiveAt(nowMillis) -> AutoSendAction.Disarm(DisarmReason.EXPIRED)
        isDeviceLocked -> AutoSendAction.Disarm(DisarmReason.DEVICE_LOCKED)
        // the active window may still be another app's while the chat app starts
        screen.packageName != pending.app.packageName -> AutoSendAction.Wait
        inputText == null || screen.titleTexts.isEmpty() -> AutoSendAction.Wait
        screen.titleTexts.none { isChatWith(it, pending) } ->
            AutoSendAction.Disarm(DisarmReason.WRONG_CHAT)
        else -> decideForInput(pending, inputText, screen.hasSendButton)
    }
}

private fun decideForInput(
    pending: PendingAutoSend,
    inputText: String,
    hasSendButton: Boolean,
): AutoSendAction {
    val needsTyping = pending.app.typesTextItself
        && pending.state == PendingAutoSendState.WAITING_FOR_CHAT
    return when {
        needsTyping && inputText.isEmpty() -> AutoSendAction.SetText
        needsTyping -> AutoSendAction.Disarm(DisarmReason.EXISTING_DRAFT)
        inputText.isEmpty() -> AutoSendAction.Wait
        inputText != comparableMessageText(pending.text) ->
            AutoSendAction.Disarm(DisarmReason.TEXT_MISMATCH)
        !hasSendButton -> AutoSendAction.Wait
        else -> AutoSendAction.ClickSend
    }
}

/**
 * Only surrounding whitespace and the Unicode composition of the text may differ, since apps may
 * trim it or compose accents differently; anything else is another message.
 */
private fun comparableMessageText(text: String): String =
    Normalizer.normalize(text.trim(), Normalizer.Form.NFC)

/**
 * Whether [title] names the contact of [pending], i.e. contains the words of the contact name in
 * order, ignoring case and accents, or shows its number, as for contacts the app does not know.
 */
private fun isChatWith(title: String, pending: PendingAutoSend): Boolean =
    namesContact(title, pending.contactName) || showsNumber(title, pending.internationalNumber)

private fun namesContact(title: String, contactName: String): Boolean {
    val contactWords = normalizedWords(contactName)
    return contactWords.isNotEmpty()
        && normalizedWords(title).windowed(contactWords.size).contains(contactWords)
}

private fun showsNumber(title: String, internationalNumber: String): Boolean {
    val titleDigits = digitsOf(title)
    return titleDigits.isNotEmpty() && titleDigits == digitsOf(internationalNumber)
}

private fun digitsOf(text: String): String =
    text.filter { it in '0'..'9' }
