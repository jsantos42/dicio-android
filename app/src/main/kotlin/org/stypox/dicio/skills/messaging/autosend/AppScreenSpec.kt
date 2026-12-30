package org.stypox.dicio.skills.messaging.autosend

/**
 * How to find the parts of a chat screen of an app. View ids are tried first, then the fallbacks
 * that [findChatScreen] applies to every app: the focused or only editable [EDIT_TEXT_CLASS] as
 * the input, the clickable node labelled exactly as one of [SEND_BUTTON_LABELS] as the send
 * button.
 *
 * The apps change their layouts without notice, so every value here must be checked on a phone
 * after the apps update. Signal's ids and labels come from its open source layouts and strings,
 * Telegram's labels from its open source code; WhatsApp is closed source and its ids have not
 * been checked against any source or device yet.
 *
 * @param inputIds the view ids of the message input field
 * @param sendButtonIds the view ids of the send button
 * @param titleIds the view ids of the chat title, searched inside the toolbar if [toolbarIds] is
 * not empty
 * @param toolbarIds the view ids of the toolbar, whose first text is the title if no [titleIds]
 * is found
 * @param titlesInTopBar whether the texts and descriptions in the top bar of the window are the
 * title, for apps without view ids
 */
data class AppScreenSpec(
    val inputIds: List<String> = emptyList(),
    val sendButtonIds: List<String> = emptyList(),
    val titleIds: List<String> = emptyList(),
    val toolbarIds: List<String> = emptyList(),
    val titlesInTopBar: Boolean = false,
)

const val EDIT_TEXT_CLASS = "android.widget.EditText"

/**
 * The labels of the send button in English and Portuguese, compared exactly after normalization,
 * so that e.g. "Send voice message" or "Enviar localização" never match.
 */
val SEND_BUTTON_LABELS = listOf("Send", "Enviar")

/**
 * The part of the window height, from the top, taken as the top bar where apps without view ids
 * show the chat title.
 */
const val TOP_BAR_HEIGHT_FRACTION = 0.15

private val WHATSAPP_SCREEN = AppScreenSpec(
    inputIds = listOf("com.whatsapp:id/entry"),
    sendButtonIds = listOf("com.whatsapp:id/send"),
    titleIds = listOf("com.whatsapp:id/conversation_contact_name"),
)

// Telegram draws its views itself and sets no view ids, so only the fallbacks apply. One of the
// texts in the top bar must be exactly the contact name: if Telegram puts the status after the
// name in the same description (e.g. "João\nonline"), nothing matches and nothing is sent.
private val TELEGRAM_SCREEN = AppScreenSpec(
    titlesInTopBar = true,
)

private val SIGNAL_SCREEN = AppScreenSpec(
    inputIds = listOf("org.thoughtcrime.securesms:id/embedded_text_editor"),
    sendButtonIds = listOf("org.thoughtcrime.securesms:id/send_button"),
    titleIds = listOf("org.thoughtcrime.securesms:id/title"),
    toolbarIds = listOf("org.thoughtcrime.securesms:id/toolbar"),
)

val ChatApp.screenSpec: AppScreenSpec
    get() = when (this) {
        ChatApp.WHATSAPP -> WHATSAPP_SCREEN
        ChatApp.TELEGRAM -> TELEGRAM_SCREEN
        ChatApp.SIGNAL -> SIGNAL_SCREEN
    }
