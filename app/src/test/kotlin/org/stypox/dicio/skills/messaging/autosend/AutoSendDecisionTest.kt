package org.stypox.dicio.skills.messaging.autosend

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

private fun pending(
    app: ChatApp = ChatApp.WHATSAPP,
    contactName: String = CONTACT_NAME,
    state: PendingAutoSendState = PendingAutoSendState.WAITING_FOR_CHAT,
) = PendingAutoSend(app, contactName, INTERNATIONAL_NUMBER, MESSAGE_TEXT, ARMED_AT_MILLIS, state)

private fun decide(
    pending: PendingAutoSend = pending(),
    screen: ChatScreen = FakeChatScreen(packageName = pending.app.packageName),
    nowMillis: Long = ARMED_AT_MILLIS + 1,
    isDeviceLocked: Boolean = false,
) = decideAutoSend(pending, nowMillis, isDeviceLocked, screen)

private fun disarm(reason: DisarmReason) = AutoSendAction.Disarm(reason)

class AutoSendDecisionTest : StringSpec({
    "the confirmed text in the confirmed chat with a send button is sent" {
        decide() shouldBe AutoSendAction.ClickSend
    }

    "a pending send is live until the timeout" {
        decide(nowMillis = ARMED_AT_MILLIS + AUTO_SEND_TIMEOUT_MILLIS) shouldBe
                AutoSendAction.ClickSend
    }

    "a pending send older than the timeout is disarmed" {
        decide(nowMillis = ARMED_AT_MILLIS + AUTO_SEND_TIMEOUT_MILLIS + 1) shouldBe
                disarm(DisarmReason.EXPIRED)
    }

    "a clock earlier than the arming time is treated as expired" {
        decide(nowMillis = ARMED_AT_MILLIS - 1) shouldBe disarm(DisarmReason.EXPIRED)
    }

    "a screen of another app is never acted on" {
        decide(screen = FakeChatScreen(packageName = ChatApp.TELEGRAM.packageName)) shouldBe
                AutoSendAction.Wait
    }

    "a screen without a package is never acted on" {
        decide(screen = FakeChatScreen(packageName = null)) shouldBe AutoSendAction.Wait
    }

    "a locked phone disarms even before the chat app shows up" {
        decide(screen = FakeChatScreen(packageName = null), isDeviceLocked = true) shouldBe
                disarm(DisarmReason.DEVICE_LOCKED)
    }

    "a locked phone never sends" {
        decide(isDeviceLocked = true) shouldBe disarm(DisarmReason.DEVICE_LOCKED)
    }

    "a chat with someone else is disarmed" {
        decide(screen = FakeChatScreen(titleTexts = listOf("Maria Costa"))) shouldBe
                disarm(DisarmReason.WRONG_CHAT)
    }

    "a title containing the contact name inside another word does not match" {
        decide(
            pending = pending(contactName = "Ana"),
            screen = FakeChatScreen(titleTexts = listOf("Joana")),
        ) shouldBe disarm(DisarmReason.WRONG_CHAT)
    }

    "a contact name without letters or digits never matches a title" {
        decide(
            pending = pending(contactName = "❤️"),
            screen = FakeChatScreen(titleTexts = listOf("❤️")),
        ) shouldBe disarm(DisarmReason.WRONG_CHAT)
    }

    "the title matches the contact name ignoring case and accents" {
        decide(screen = FakeChatScreen(titleTexts = listOf("JOAO silva"))) shouldBe
                AutoSendAction.ClickSend
    }

    "the title may contain the contact name among other words" {
        decide(screen = FakeChatScreen(titleTexts = listOf("João Silva\nonline"))) shouldBe
                AutoSendAction.ClickSend
    }

    "any of the title texts may match" {
        decide(screen = FakeChatScreen(titleTexts = listOf("last seen today", "João Silva"))) shouldBe
                AutoSendAction.ClickSend
    }

    "an unsaved contact shown by number matches by digits" {
        decide(screen = FakeChatScreen(titleTexts = listOf("+351 912 345 678"))) shouldBe
                AutoSendAction.ClickSend
    }

    "a different number in the title does not match" {
        decide(screen = FakeChatScreen(titleTexts = listOf("+351 912 345 679"))) shouldBe
                disarm(DisarmReason.WRONG_CHAT)
    }

    "a screen without a chat title waits" {
        decide(screen = FakeChatScreen(titleTexts = emptyList())) shouldBe AutoSendAction.Wait
    }

    "a screen without an input field waits" {
        decide(screen = FakeChatScreen(inputText = null)) shouldBe AutoSendAction.Wait
    }

    "a draft before the confirmed text is never sent" {
        decide(screen = FakeChatScreen(inputText = "old draft $MESSAGE_TEXT")) shouldBe
                disarm(DisarmReason.TEXT_MISMATCH)
    }

    "a draft after the confirmed text is never sent" {
        decide(screen = FakeChatScreen(inputText = "$MESSAGE_TEXT old draft")) shouldBe
                disarm(DisarmReason.TEXT_MISMATCH)
    }

    "a text differing only in case is never sent" {
        decide(screen = FakeChatScreen(inputText = MESSAGE_TEXT.uppercase())) shouldBe
                disarm(DisarmReason.TEXT_MISMATCH)
    }

    "surrounding whitespace and unicode composition do not matter" {
        val decomposed = "  Chego a\u0300s 8 \n"

        decide(screen = FakeChatScreen(inputText = decomposed)) shouldBe AutoSendAction.ClickSend
    }

    "an empty input field in whatsapp and telegram waits for the prefilled text" {
        listOf(ChatApp.WHATSAPP, ChatApp.TELEGRAM).forEach { app ->
            decide(
                pending = pending(app = app),
                screen = FakeChatScreen(packageName = app.packageName, inputText = " "),
            ) shouldBe AutoSendAction.Wait
        }
    }

    "an empty input field that never fills up is disarmed at the timeout" {
        decide(
            screen = FakeChatScreen(inputText = ""),
            nowMillis = ARMED_AT_MILLIS + AUTO_SEND_TIMEOUT_MILLIS + 1,
        ) shouldBe disarm(DisarmReason.EXPIRED)
    }

    "signal gets the text typed into its empty input field" {
        decide(
            pending = pending(app = ChatApp.SIGNAL),
            screen = FakeChatScreen(packageName = ChatApp.SIGNAL.packageName, inputText = ""),
        ) shouldBe AutoSendAction.SetText
    }

    "signal does not type the text into a chat with someone else" {
        decide(
            pending = pending(app = ChatApp.SIGNAL),
            screen = FakeChatScreen(
                packageName = ChatApp.SIGNAL.packageName,
                titleTexts = listOf("Maria Costa"),
                inputText = "",
            ),
        ) shouldBe disarm(DisarmReason.WRONG_CHAT)
    }

    "signal types the text only once" {
        decide(
            pending = pending(app = ChatApp.SIGNAL, state = PendingAutoSendState.TEXT_TYPED),
            screen = FakeChatScreen(packageName = ChatApp.SIGNAL.packageName, inputText = ""),
        ) shouldBe AutoSendAction.Wait
    }

    "signal sends once the input field equals the typed text" {
        decide(
            pending = pending(app = ChatApp.SIGNAL, state = PendingAutoSendState.TEXT_TYPED),
            screen = FakeChatScreen(packageName = ChatApp.SIGNAL.packageName),
        ) shouldBe AutoSendAction.ClickSend
    }

    "a draft already in signal's input field is never sent" {
        decide(
            pending = pending(app = ChatApp.SIGNAL),
            screen = FakeChatScreen(packageName = ChatApp.SIGNAL.packageName),
        ) shouldBe disarm(DisarmReason.EXISTING_DRAFT)
    }

    "a typed signal text merged with another draft is never sent" {
        decide(
            pending = pending(app = ChatApp.SIGNAL, state = PendingAutoSendState.TEXT_TYPED),
            screen = FakeChatScreen(
                packageName = ChatApp.SIGNAL.packageName,
                inputText = "draft$MESSAGE_TEXT",
            ),
        ) shouldBe disarm(DisarmReason.TEXT_MISMATCH)
    }

    "a screen without a send button waits" {
        decide(screen = FakeChatScreen(hasSendButton = false)) shouldBe AutoSendAction.Wait
    }
})
