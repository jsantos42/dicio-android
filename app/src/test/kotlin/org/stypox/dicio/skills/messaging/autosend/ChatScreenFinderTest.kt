package org.stypox.dicio.skills.messaging.autosend

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe

private const val WHATSAPP_INPUT_ID = "com.whatsapp:id/entry"
private const val WHATSAPP_SEND_ID = "com.whatsapp:id/send"
private const val WHATSAPP_TITLE_ID = "com.whatsapp:id/conversation_contact_name"
private const val SIGNAL_TOOLBAR_ID = "org.thoughtcrime.securesms:id/toolbar"
private const val SIGNAL_TITLE_ID = "org.thoughtcrime.securesms:id/title"

private fun find(app: ChatApp, vararg nodes: ScreenNode) =
    findChatScreen(window(app, *nodes), app.screenSpec)

class ChatScreenFinderTest : StringSpec({
    "the label of the send button matches exactly in english and portuguese" {
        listOf("Send", "send", " SEND ", "Enviar", "enviar").forEach { label ->
            isSendButtonLabel(label) shouldBe true
        }
    }

    "longer labels that contain send are not the send button" {
        listOf(
            "Send voice message",
            "Send sticker",
            "Enviar localização",
            "Enviar mensagem de voz",
            "Resend",
            "",
        ).forEach { label ->
            isSendButtonLabel(label) shouldBe false
        }
    }

    "whatsapp nodes are found by their view ids" {
        val input = inputNode(MESSAGE_TEXT, viewId = WHATSAPP_INPUT_ID)
        val send = sendButtonNode(viewId = WHATSAPP_SEND_ID, description = null)

        val screen = find(
            ChatApp.WHATSAPP,
            titleNode(CONTACT_NAME, viewId = WHATSAPP_TITLE_ID),
            input,
            send,
        )

        screen.packageName shouldBe ChatApp.WHATSAPP.packageName
        screen.titleTexts shouldContainExactly listOf(CONTACT_NAME)
        screen.input shouldBe input
        screen.inputText shouldBe MESSAGE_TEXT
        screen.sendButton shouldBe send
    }

    "a send button hidden from the user is not found" {
        val hidden = FakeNode(viewId = WHATSAPP_SEND_ID, isClickable = true, isVisibleToUser = false)

        find(ChatApp.WHATSAPP, hidden).hasSendButton shouldBe false
    }

    "a send button that cannot be clicked is not found" {
        find(ChatApp.WHATSAPP, FakeNode(viewId = WHATSAPP_SEND_ID)).hasSendButton shouldBe false
    }

    "a button labelled with a longer send action is not the send button" {
        val voice = sendButtonNode(description = "Send voice message")

        find(ChatApp.TELEGRAM, voice).hasSendButton shouldBe false
    }

    "two buttons labelled send are ambiguous and none is used" {
        find(ChatApp.TELEGRAM, sendButtonNode(), sendButtonNode()).hasSendButton shouldBe false
    }

    "an empty input field reports an empty text" {
        find(ChatApp.WHATSAPP, inputNode(null, viewId = WHATSAPP_INPUT_ID)).inputText shouldBe ""
    }

    "a screen without an input field reports no input text" {
        find(ChatApp.WHATSAPP, titleNode(CONTACT_NAME)).inputText.shouldBeNull()
    }

    "without view ids the only editable text field is the input" {
        val input = inputNode(MESSAGE_TEXT, isFocused = false)

        find(ChatApp.TELEGRAM, input).input shouldBe input
    }

    "among several editable text fields the focused one is the input" {
        val focused = inputNode(MESSAGE_TEXT, isFocused = true)

        find(ChatApp.TELEGRAM, inputNode("search", isFocused = false), focused).input shouldBe
                focused
    }

    "several unfocused editable text fields are ambiguous and none is used" {
        find(
            ChatApp.TELEGRAM,
            inputNode("a", isFocused = false),
            inputNode("b", isFocused = false),
        ).input.shouldBeNull()
    }

    "telegram titles are the texts and descriptions in the top bar" {
        val screen = find(
            ChatApp.TELEGRAM,
            FakeNode(contentDescription = "$CONTACT_NAME\nonline", top = 50, bottom = 150),
            titleNode("Today", top = 400, bottom = 450),
        )

        screen.titleTexts shouldContainExactly listOf("$CONTACT_NAME\nonline")
    }

    "signal titles are searched inside the toolbar only" {
        val toolbar = FakeNode(
            viewId = SIGNAL_TOOLBAR_ID,
            children = listOf(titleNode(CONTACT_NAME, viewId = SIGNAL_TITLE_ID)),
        )

        val screen = find(ChatApp.SIGNAL, titleNode("Maria", viewId = SIGNAL_TITLE_ID), toolbar)

        screen.titleTexts shouldContainExactly listOf(CONTACT_NAME)
    }

    "signal falls back to the first text in the toolbar" {
        val toolbar = FakeNode(
            viewId = SIGNAL_TOOLBAR_ID,
            children = listOf(titleNode(CONTACT_NAME), titleNode("Safety number")),
        )

        find(ChatApp.SIGNAL, toolbar).titleTexts shouldContainExactly listOf(CONTACT_NAME)
    }

    "signal without a toolbar has no title" {
        find(ChatApp.SIGNAL, titleNode(CONTACT_NAME, viewId = SIGNAL_TITLE_ID))
            .titleTexts.shouldBeEmpty()
    }

    "nodes beyond the scanning limit are ignored" {
        val crowd = List(MAX_SCANNED_NODES) { FakeNode() }
        val lateInput = inputNode(MESSAGE_TEXT)

        find(ChatApp.TELEGRAM, *crowd.toTypedArray(), lateInput).input.shouldBeNull()
    }
})
