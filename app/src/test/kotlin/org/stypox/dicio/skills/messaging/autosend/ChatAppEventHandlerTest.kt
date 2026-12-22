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
    eventPackage: String? = app.packageName,
    nowMillis: Long = ARMED_AT_MILLIS + 1,
    isDeviceLocked: Boolean = false,
): AutoSendAction? = handleChatAppEvent(eventPackage, nowMillis, { root }, { isDeviceLocked })

/**
 * The chat with [CONTACT_NAME] laid out as [app]'s screen spec expects.
 */
private class ChatWindow(app: ChatApp, inputText: String?) {
    private val spec = app.screenSpec
    val input = inputNode(inputText, viewId = spec.inputIds.firstOrNull())
    val send = sendButtonNode(viewId = spec.sendButtonIds.firstOrNull())
    val root = window(app, titleBar(), input, send)

    private fun titleBar(): ScreenNode {
        val title = titleNode(CONTACT_NAME, viewId = spec.titleIds.firstOrNull())
        val toolbarId = spec.toolbarIds.firstOrNull() ?: return title
        return FakeNode(viewId = toolbarId, children = listOf(title))
    }
}

class ChatAppEventHandlerTest : StringSpec({
    beforeTest { PendingAutoSends.clear() }

    "without a pending send the window is never read" {
        val action = handleChatAppEvent(
            ChatApp.TELEGRAM.packageName,
            ARMED_AT_MILLIS,
            { error("window read") },
            { error("lock state read") },
        )

        action.shouldBeNull()
    }

    "events of another package are ignored without reading the window" {
        armFor(MessagingChannel.TELEGRAM)

        val action = handleChatAppEvent(
            ChatApp.WHATSAPP.packageName,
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
            ChatApp.TELEGRAM.packageName,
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

    "signal gets the text typed once and is sent only when the field shows it" {
        armFor(MessagingChannel.SIGNAL)
        val empty = ChatWindow(ChatApp.SIGNAL, "")
        val typed = ChatWindow(ChatApp.SIGNAL, MESSAGE_TEXT)

        val actions = listOf(
            handle(ChatApp.SIGNAL, empty.root),
            handle(ChatApp.SIGNAL, empty.root),
            handle(ChatApp.SIGNAL, typed.root),
        )

        actions shouldContainExactly listOf(
            AutoSendAction.SetText,
            AutoSendAction.Wait,
            AutoSendAction.ClickSend,
        )
        empty.input.typedTexts shouldContainExactly listOf(MESSAGE_TEXT)
        empty.send.clicks shouldBe 0
        typed.send.clicks shouldBe 1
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
})
