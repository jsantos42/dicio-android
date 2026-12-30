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

    "the expiry check runs right after the pending send stops being live" {
        val now = ARMED_AT_MILLIS + 3_000L
        val expiresAt = now + pending().millisUntilExpiryAfter(now)

        pending().isLiveAt(expiresAt - 1) shouldBe true
        pending().isLiveAt(expiresAt) shouldBe false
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

    "a chat with someone else waits, since the requested chat may still show up" {
        decide(screen = FakeChatScreen(titleTexts = listOf("Maria Costa"))) shouldBe
                AutoSendAction.Wait
    }

    "a title containing the contact name inside another word does not match" {
        decide(
            pending = pending(contactName = "Ana"),
            screen = FakeChatScreen(titleTexts = listOf("Joana")),
        ) shouldBe AutoSendAction.Wait
    }

    "a title naming the contact among other words does not match" {
        listOf("João Silva", "Jantar do João").forEach { title ->
            decide(
                pending = pending(contactName = "João"),
                screen = FakeChatScreen(titleTexts = listOf(title)),
            ) shouldBe AutoSendAction.Wait
        }
    }

    "a title with the same words as the contact name matches despite punctuation" {
        decide(
            pending = pending(contactName = "João"),
            screen = FakeChatScreen(titleTexts = listOf("João!")),
        ) shouldBe AutoSendAction.ClickSend
    }

    "a contact name without letters or digits never matches a title" {
        decide(
            pending = pending(contactName = "❤️"),
            screen = FakeChatScreen(titleTexts = listOf("❤️")),
        ) shouldBe AutoSendAction.Wait
    }

    "the title matches the contact name ignoring case and accents" {
        decide(screen = FakeChatScreen(titleTexts = listOf("JOAO silva"))) shouldBe
                AutoSendAction.ClickSend
    }

    "a title followed by a status does not match" {
        decide(screen = FakeChatScreen(titleTexts = listOf("João Silva\nonline"))) shouldBe
                AutoSendAction.Wait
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
                AutoSendAction.Wait
    }

    "a draft in a chat with someone else waits instead of disarming" {
        decide(
            screen = FakeChatScreen(titleTexts = listOf("Maria Costa"), inputText = "draft"),
        ) shouldBe AutoSendAction.Wait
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

    "signal gets the text typed into the empty input field of a newly opened chat" {
        decide(
            pending = pending(app = ChatApp.SIGNAL, state = PendingAutoSendState.CHAT_OPENED),
            screen = FakeChatScreen(packageName = ChatApp.SIGNAL.packageName, inputText = ""),
        ) shouldBe AutoSendAction.SetText
    }

    "signal never types into a chat shown before a new window opened" {
        listOf("", "draft").forEach { inputText ->
            decide(
                pending = pending(app = ChatApp.SIGNAL),
                screen = FakeChatScreen(
                    packageName = ChatApp.SIGNAL.packageName,
                    inputText = inputText,
                ),
            ) shouldBe AutoSendAction.Wait
        }
    }

    "signal does not type the text into a chat with someone else" {
        decide(
            pending = pending(app = ChatApp.SIGNAL, state = PendingAutoSendState.CHAT_OPENED),
            screen = FakeChatScreen(
                packageName = ChatApp.SIGNAL.packageName,
                titleTexts = listOf("Maria Costa"),
                inputText = "",
            ),
        ) shouldBe AutoSendAction.Wait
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
            pending = pending(app = ChatApp.SIGNAL, state = PendingAutoSendState.CHAT_OPENED),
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

    "the text typed into signal is cleared when it is still alone in the input field" {
        holdsOnlyTypedText(
            pending(app = ChatApp.SIGNAL, state = PendingAutoSendState.TEXT_TYPED),
            FakeChatScreen(packageName = ChatApp.SIGNAL.packageName, inputText = " $MESSAGE_TEXT "),
        ) shouldBe true
    }

    "an input field holding anything else than the typed text is left alone" {
        listOf("draft $MESSAGE_TEXT", "", null).forEach { inputText ->
            holdsOnlyTypedText(
                pending(app = ChatApp.SIGNAL, state = PendingAutoSendState.TEXT_TYPED),
                FakeChatScreen(packageName = ChatApp.SIGNAL.packageName, inputText = inputText),
            ) shouldBe false
        }
    }

    "an input field is left alone if nothing was typed into it" {
        listOf(ChatApp.SIGNAL, ChatApp.WHATSAPP).forEach { app ->
            holdsOnlyTypedText(
                pending(app = app, state = PendingAutoSendState.CHAT_OPENED),
                FakeChatScreen(packageName = app.packageName),
            ) shouldBe false
        }
    }

    "the input field of another app is left alone" {
        holdsOnlyTypedText(
            pending(app = ChatApp.SIGNAL, state = PendingAutoSendState.TEXT_TYPED),
            FakeChatScreen(packageName = ChatApp.WHATSAPP.packageName),
        ) shouldBe false
    }
})
