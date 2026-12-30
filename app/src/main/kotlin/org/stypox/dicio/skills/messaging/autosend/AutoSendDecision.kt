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
     * The screen is not ready yet, or shows another chat: keep the pending send until it expires.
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

    /**
     * The input field holds something else than exactly the confirmed text, e.g. a draft merged
     * with it.
     */
    TEXT_MISMATCH,

    /**
     * The input field of an app that does not receive the text already holds a draft.
     */
    EXISTING_DRAFT,

    /**
     * The send button did not accept the click, so the message may not have been sent.
     */
    CLICK_FAILED,
}

/**
 * Decides what the accessibility service does with [screen] for [pending]. Sending requires that
 * [pending] is live, that [screen] belongs to its app, that the phone is unlocked, that a title is
 * exactly the contact's, that the input field holds exactly the confirmed text and that the send
 * button is there. A locked phone, or an input field of the contact's chat that contradicts
 * [pending], disarms it; anything not shown yet, including another app's window or another chat
 * that may still be replaced by the contact's, waits until [pending] expires.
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
        inputText == null || screen.titleTexts.none { isChatWith(it, pending) } ->
            AutoSendAction.Wait
        else -> decideForInput(pending, inputText, screen.hasSendButton)
    }
}

/**
 * Whether the input field on [screen] still holds exactly the text typed for [pending], and
 * nothing else, so that it can be emptied when [pending] is disarmed instead of being left there
 * for anyone to send. Anything else in it belongs to the user.
 */
fun holdsOnlyTypedText(pending: PendingAutoSend, screen: ChatScreen): Boolean =
    pending.state == PendingAutoSendState.TEXT_TYPED
        && screen.packageName == pending.app.packageName
        && screen.inputText?.let(::comparableMessageText) == comparableMessageText(pending.text)

private fun decideForInput(
    pending: PendingAutoSend,
    inputText: String,
    hasSendButton: Boolean,
): AutoSendAction {
    val needsTyping = pending.app.typesTextItself
        && pending.state != PendingAutoSendState.TEXT_TYPED
    return when {
        needsTyping -> decideTyping(pending.state, inputText)
        inputText.isEmpty() -> AutoSendAction.Wait
        inputText != comparableMessageText(pending.text) ->
            AutoSendAction.Disarm(DisarmReason.TEXT_MISMATCH)
        !hasSendButton -> AutoSendAction.Wait
        else -> AutoSendAction.ClickSend
    }
}

/**
 * The window may still be a chat left open earlier until the app shows a new one, so the text is
 * typed only after that, and only into an empty input field.
 */
private fun decideTyping(state: PendingAutoSendState, inputText: String): AutoSendAction = when {
    state == PendingAutoSendState.WAITING_FOR_CHAT -> AutoSendAction.Wait
    inputText.isEmpty() -> AutoSendAction.SetText
    else -> AutoSendAction.Disarm(DisarmReason.EXISTING_DRAFT)
}

/**
 * Only surrounding whitespace and the Unicode composition of the text may differ, since apps may
 * trim it or compose accents differently; anything else is another message.
 */
private fun comparableMessageText(text: String): String =
    Normalizer.normalize(text.trim(), Normalizer.Form.NFC)

/**
 * Whether [title] is exactly the contact of [pending], i.e. has the same words as the contact
 * name, ignoring case, accents and punctuation, or the same digits as its number, as for contacts
 * the app does not know. A title merely containing the name (e.g. "João Silva" or the group
 * "Jantar do João" for "João") is another chat.
 */
private fun isChatWith(title: String, pending: PendingAutoSend): Boolean =
    namesContact(title, pending.contactName) || showsNumber(title, pending.internationalNumber)

private fun namesContact(title: String, contactName: String): Boolean {
    val contactWords = normalizedWords(contactName)
    return contactWords.isNotEmpty() && normalizedWords(title) == contactWords
}

private fun showsNumber(title: String, internationalNumber: String): Boolean {
    val titleDigits = digitsOf(title)
    return titleDigits.isNotEmpty() && titleDigits == digitsOf(internationalNumber)
}

private fun digitsOf(text: String): String =
    text.filter { it in '0'..'9' }
