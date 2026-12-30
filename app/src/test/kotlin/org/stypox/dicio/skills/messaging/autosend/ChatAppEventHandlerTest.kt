package org.stypox.dicio.skills.messaging.autosend

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import org.stypox.dicio.skills.messaging.MessagingChannel

private fun handle(
    app: ChatApp,
    root: ScreenNode?,
    opensWindow: Boolean = true,
    nowMillis: Long = ARMED_AT_MILLIS + 1,
    isDeviceLocked: Boolean = false,
): AutoSendAction? = handleChatAppEvent(
    ChatAppEvent(app.packageName, opensWindow),
    nowMillis,
    { root },
    { isDeviceLocked },
)

/**
 * The chat with [title] laid out as [app]'s screen spec expects.
 */
private class ChatWindow(
    app: ChatApp,
    inputText: String?,
    private val title: String = CONTACT_NAME,
    isClickAccepted: Boolean = true,
) {
    private val spec = app.screenSpec
    val input = inputNode(inputText, viewId = spec.inputIds.firstOrNull())
    val send = sendButtonNode(
        viewId = spec.sendButtonIds.firstOrNull(),
        isClickAccepted = isClickAccepted,
    )
    val root = window(app, titleBar(), input, send)

    private fun titleBar(): ScreenNode {
        val title = titleNode(title, viewId = spec.titleIds.firstOrNull())
        val toolbarId = spec.toolbarIds.firstOrNull() ?: return title
        return FakeNode(viewId = toolbarId, children = listOf(title))
    }
}

class ChatAppEventHandlerTest : StringSpec({
    beforeTest { PendingAutoSends.clear() }

    "without a pending send the window is never read" {
        val action = handleChatAppEvent(
            ChatAppEvent(ChatApp.TELEGRAM.packageName, opensWindow = true),
            ARMED_AT_MILLIS,
            { error("window read") },
            { error("lock state read") },
        )

        action.shouldBeNull()
    }

    "events of another package are ignored without reading the window" {
        armFor(MessagingChannel.TELEGRAM)

        val action = handleChatAppEvent(
            ChatAppEvent(ChatApp.WHATSAPP.packageName, opensWindow = true),
            ARMED_AT_MILLIS,
            { error("window read") },
            { error("lock state read") },
        )

        action.shouldBeNull()
        PendingAutoSends.current()?.app shouldBe ChatApp.TELEGRAM
    }

    "an expired pending send is disarmed without reading the window" {
        armFor(MessagingChannel.TELEGRAM)

        val action = handleChatAppEvent(
            ChatAppEvent(ChatApp.TELEGRAM.packageName, opensWindow = true),
            ARMED_AT_MILLIS + AUTO_SEND_TIMEOUT_MILLIS + 1,
            { error("window read") },
            { error("lock state read") },
        )

        action shouldBe AutoSendAction.Disarm(DisarmReason.EXPIRED)
        PendingAutoSends.current().shouldBeNull()
    }

    "the send button is clicked once and the pending send is consumed" {
        armFor(MessagingChannel.TELEGRAM)
        val chat = ChatWindow(ChatApp.TELEGRAM, MESSAGE_TEXT)

        val first = handle(ChatApp.TELEGRAM, chat.root)
        val second = handle(ChatApp.TELEGRAM, chat.root)

        first shouldBe AutoSendAction.ClickSend
        second.shouldBeNull()
        chat.send.clicks shouldBe 1
        PendingAutoSends.current().shouldBeNull()
    }

    "waiting keeps the pending send" {
        armFor(MessagingChannel.WHATSAPP)
        val chat = ChatWindow(ChatApp.WHATSAPP, "")

        handle(ChatApp.WHATSAPP, chat.root) shouldBe AutoSendAction.Wait

        chat.send.clicks shouldBe 0
        PendingAutoSends.current()?.app shouldBe ChatApp.WHATSAPP
    }

    "a mismatch disarms without clicking" {
        armFor(MessagingChannel.WHATSAPP)
        val chat = ChatWindow(ChatApp.WHATSAPP, "draft $MESSAGE_TEXT")

        handle(ChatApp.WHATSAPP, chat.root) shouldBe AutoSendAction.Disarm(DisarmReason.TEXT_MISMATCH)

        chat.send.clicks shouldBe 0
        PendingAutoSends.current().shouldBeNull()
    }

    "a locked phone disarms without clicking" {
        armFor(MessagingChannel.WHATSAPP)
        val chat = ChatWindow(ChatApp.WHATSAPP, MESSAGE_TEXT)

        handle(ChatApp.WHATSAPP, chat.root, isDeviceLocked = true)

        chat.send.clicks shouldBe 0
        PendingAutoSends.current().shouldBeNull()
    }

    "a window of another app than the event is never acted on" {
        armFor(MessagingChannel.WHATSAPP)
        val chat = ChatWindow(ChatApp.TELEGRAM, MESSAGE_TEXT)

        handle(ChatApp.WHATSAPP, chat.root) shouldBe AutoSendAction.Wait

        chat.send.clicks shouldBe 0
        PendingAutoSends.current()?.app shouldBe ChatApp.WHATSAPP
    }

    "a missing window keeps waiting" {
        armFor(MessagingChannel.WHATSAPP)

        handle(ChatApp.WHATSAPP, null).shouldBeNull()

        PendingAutoSends.current()?.app shouldBe ChatApp.WHATSAPP
    }

    "a stale pending send replaced by a new one is never clicked" {
        val stale = armFor(MessagingChannel.WHATSAPP)
        armFor(MessagingChannel.WHATSAPP)

        PendingAutoSends.remove(stale) shouldBe false
        PendingAutoSends.markTextTyped(stale) shouldBe false
    }

    "nothing is typed into whatsapp or telegram" {
        armFor(MessagingChannel.WHATSAPP)
        val chat = ChatWindow(ChatApp.WHATSAPP, "")

        handle(ChatApp.WHATSAPP, chat.root)

        chat.input.typedTexts.shouldBeEmpty()
    }

    "signal armed for joão never types into the chat with joão silva" {
        armFor(MessagingChannel.SIGNAL, contactName = "João")
        val other = ChatWindow(ChatApp.SIGNAL, "", title = "João Silva")

        handle(ChatApp.SIGNAL, other.root) shouldBe AutoSendAction.Wait
        handle(ChatApp.SIGNAL, other.root, opensWindow = false) shouldBe AutoSendAction.Wait

        other.input.typedTexts.shouldBeEmpty()
        other.send.clicks shouldBe 0
    }

    "signal never types into the matching chat before a new window is shown" {
        armFor(MessagingChannel.SIGNAL)
        val stale = ChatWindow(ChatApp.SIGNAL, "")

        repeat(2) {
            handle(ChatApp.SIGNAL, stale.root, opensWindow = false) shouldBe AutoSendAction.Wait
        }

        stale.input.typedTexts.shouldBeEmpty()
        stale.send.clicks shouldBe 0
    }

    "signal types once and sends once in the chat shown after a new window" {
        armFor(MessagingChannel.SIGNAL)
        val empty = ChatWindow(ChatApp.SIGNAL, "")
        val typed = ChatWindow(ChatApp.SIGNAL, MESSAGE_TEXT)

        val actions = listOf(
            handle(ChatApp.SIGNAL, empty.root, opensWindow = false),
            handle(ChatApp.SIGNAL, empty.root, opensWindow = true),
            handle(ChatApp.SIGNAL, empty.root, opensWindow = false),
            handle(ChatApp.SIGNAL, typed.root, opensWindow = false),
            handle(ChatApp.SIGNAL, typed.root, opensWindow = false),
        )

        actions shouldContainExactly listOf(
            AutoSendAction.Wait,
            AutoSendAction.SetText,
            AutoSendAction.Wait,
            AutoSendAction.ClickSend,
            null,
        )
        empty.input.typedTexts shouldContainExactly listOf(MESSAGE_TEXT)
        typed.input.typedTexts.shouldBeEmpty()
        typed.send.clicks shouldBe 1
    }

    "the window of another app is not searched at all" {
        armFor(MessagingChannel.WHATSAPP)
        val otherApp = object : ScreenNode by FakeNode(packageName = "com.android.launcher") {
            override val children: List<ScreenNode> get() = error("window searched")
        }

        handle(ChatApp.WHATSAPP, otherApp) shouldBe AutoSendAction.Wait

        PendingAutoSends.current()?.app shouldBe ChatApp.WHATSAPP
    }

    "a send button refusing the click is reported as not sent" {
        armFor(MessagingChannel.WHATSAPP)
        val chat = ChatWindow(ChatApp.WHATSAPP, MESSAGE_TEXT, isClickAccepted = false)

        handle(ChatApp.WHATSAPP, chat.root) shouldBe
                AutoSendAction.Disarm(DisarmReason.CLICK_FAILED)

        PendingAutoSends.current().shouldBeNull()
    }

    "a signal send disarmed after typing clears the text it typed" {
        armFor(MessagingChannel.SIGNAL)
        val chat = ChatWindow(ChatApp.SIGNAL, "")
        handle(ChatApp.SIGNAL, chat.root)
        val typed = ChatWindow(ChatApp.SIGNAL, MESSAGE_TEXT)

        handle(ChatApp.SIGNAL, typed.root, opensWindow = false, isDeviceLocked = true)

        typed.input.typedTexts shouldContainExactly listOf("")
        typed.send.clicks shouldBe 0
    }

    "a signal send disarmed after typing keeps anything else in the input field" {
        armFor(MessagingChannel.SIGNAL)
        handle(ChatApp.SIGNAL, ChatWindow(ChatApp.SIGNAL, "").root)
        val merged = ChatWindow(ChatApp.SIGNAL, "draft $MESSAGE_TEXT")

        handle(ChatApp.SIGNAL, merged.root, opensWindow = false) shouldBe
                AutoSendAction.Disarm(DisarmReason.TEXT_MISMATCH)

        merged.input.typedTexts.shouldBeEmpty()
    }

    "a signal send expiring after typing clears the text it typed" {
        armFor(MessagingChannel.SIGNAL)
        handle(ChatApp.SIGNAL, ChatWindow(ChatApp.SIGNAL, "").root)
        val typed = ChatWindow(ChatApp.SIGNAL, MESSAGE_TEXT)

        handle(
            ChatApp.SIGNAL,
            typed.root,
            opensWindow = false,
            nowMillis = ARMED_AT_MILLIS + AUTO_SEND_TIMEOUT_MILLIS + 1,
        ) shouldBe AutoSendAction.Disarm(DisarmReason.EXPIRED)

        typed.input.typedTexts shouldContainExactly listOf("")
    }

    "a pending send that expired without events is disarmed by the expiry check" {
        armFor(MessagingChannel.WHATSAPP)

        expirePendingAutoSend(ARMED_AT_MILLIS + AUTO_SEND_TIMEOUT_MILLIS + 1) { null } shouldBe true

        PendingAutoSends.current().shouldBeNull()
    }

    "the expiry check keeps a live pending send" {
        armFor(MessagingChannel.WHATSAPP)

        val lastLiveMillis = ARMED_AT_MILLIS + AUTO_SEND_TIMEOUT_MILLIS

        expirePendingAutoSend(lastLiveMillis) { error("window read") } shouldBe false

        PendingAutoSends.current()?.app shouldBe ChatApp.WHATSAPP
    }

    "the expiry check without a pending send reports nothing" {
        expirePendingAutoSend(ARMED_AT_MILLIS) { error("window read") } shouldBe false
    }
})
