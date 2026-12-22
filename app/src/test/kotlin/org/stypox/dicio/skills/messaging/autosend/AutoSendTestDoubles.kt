package org.stypox.dicio.skills.messaging.autosend

import org.stypox.dicio.skills.messaging.MessagingChannel
import org.stypox.dicio.skills.messaging.OutgoingMessage
import org.stypox.dicio.skills.messaging.SendResult

const val ARMED_AT_MILLIS = 1_000L
const val INTERNATIONAL_NUMBER = "+351912345678"
const val CONTACT_NAME = "João Silva"
const val MESSAGE_TEXT = "Chego às 8"

fun chatMessage(
    channel: MessagingChannel = MessagingChannel.WHATSAPP,
    number: String = INTERNATIONAL_NUMBER,
    contactName: String = CONTACT_NAME,
    canAutoSend: Boolean = true,
) = OutgoingMessage(contactName, number, channel, MESSAGE_TEXT, canAutoSend)

class FakePhone(
    var isDeviceLocked: Boolean = false,
    var isServiceEnabled: Boolean = true,
    var openResult: SendResult = SendResult.CHAT_OPENED,
) : AutoSendPhone {
    val tapToSendOpened = mutableListOf<OutgoingMessage>()
    val autoSendChatsOpened = mutableListOf<OutgoingMessage>()
    var pendingWhenOpening: PendingAutoSend? = null

    override fun isLocked(): Boolean = isDeviceLocked

    override fun isAccessibilityServiceEnabled(): Boolean = isServiceEnabled

    override fun openForTapToSend(message: OutgoingMessage): SendResult {
        tapToSendOpened.add(message)
        pendingWhenOpening = PendingAutoSends.current()
        return openResult
    }

    override fun openChatForAutoSend(message: OutgoingMessage): SendResult {
        autoSendChatsOpened.add(message)
        pendingWhenOpening = PendingAutoSends.current()
        return openResult
    }
}

fun autoSender(isAutoSendOn: Boolean = true, nowMillis: Long = ARMED_AT_MILLIS) =
    AutoSendMessageSender(isAutoSendOn, { error("no Android context in unit tests") }, { nowMillis })

fun armFor(
    channel: MessagingChannel,
    contactName: String = CONTACT_NAME,
    phone: FakePhone = FakePhone(),
): PendingAutoSend {
    autoSender().send(phone, chatMessage(channel, contactName = contactName))
    return PendingAutoSends.current()!!
}

class FakeNode(
    override val viewId: String? = null,
    override val className: String? = null,
    override val text: String? = null,
    override val contentDescription: String? = null,
    override val isClickable: Boolean = false,
    override val isEditable: Boolean = false,
    override val isFocused: Boolean = false,
    override val isVisibleToUser: Boolean = true,
    override val top: Int = 1000,
    override val bottom: Int = 1100,
    override val children: List<ScreenNode> = emptyList(),
    override val packageName: String? = null,
    private val isActionAccepted: Boolean = true,
) : ScreenNode {
    var clicks = 0
        private set
    val typedTexts = mutableListOf<String>()

    override fun click(): Boolean {
        clicks += 1
        return isActionAccepted
    }

    override fun setText(text: String): Boolean {
        typedTexts.add(text)
        return isActionAccepted
    }
}

const val EDIT_TEXT = "android.widget.EditText"
const val WINDOW_BOTTOM = 2000

fun window(app: ChatApp, vararg nodes: ScreenNode) = FakeNode(
    packageName = app.packageName,
    top = 0,
    bottom = WINDOW_BOTTOM,
    children = nodes.toList(),
)

fun inputNode(text: String?, viewId: String? = null, isFocused: Boolean = true) = FakeNode(
    viewId = viewId,
    className = EDIT_TEXT,
    text = text,
    isEditable = true,
    isFocused = isFocused,
)

fun sendButtonNode(
    viewId: String? = null,
    description: String? = "Send",
    isClickAccepted: Boolean = true,
) = FakeNode(
    viewId = viewId,
    contentDescription = description,
    isClickable = true,
    isActionAccepted = isClickAccepted,
)

fun titleNode(text: String, viewId: String? = null, top: Int = 60, bottom: Int = 120) =
    FakeNode(viewId = viewId, text = text, top = top, bottom = bottom)

data class FakeChatScreen(
    override val packageName: String? = ChatApp.WHATSAPP.packageName,
    override val titleTexts: List<String> = listOf(CONTACT_NAME),
    override val inputText: String? = MESSAGE_TEXT,
    override val hasSendButton: Boolean = true,
) : ChatScreen
