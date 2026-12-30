package org.stypox.dicio.skills.messaging.autosend

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import org.stypox.dicio.skills.messaging.MessagingChannel
import org.stypox.dicio.skills.messaging.OutgoingMessage
import org.stypox.dicio.skills.messaging.SendResult

class AutoSendMessageSenderTest : StringSpec({
    beforeTest { PendingAutoSends.clear() }

    "sms is sent as usual and never arms" {
        val phone = FakePhone(openResult = SendResult.SMS_SENDING)
        val sms = chatMessage(channel = MessagingChannel.SMS, number = "912 345 678")

        val result = autoSender().send(phone, sms)

        result shouldBe SendResult.SMS_SENDING
        phone.tapToSendOpened shouldContainExactly listOf(sms)
        PendingAutoSends.current().shouldBeNull()
    }

    "with the setting off the chat is opened for tap to send without arming" {
        val phone = FakePhone()

        val result = autoSender(isAutoSendOn = false).send(phone, chatMessage())

        result shouldBe SendResult.CHAT_OPENED
        phone.tapToSendOpened shouldContainExactly listOf(chatMessage())
        PendingAutoSends.current().shouldBeNull()
    }

    "with the service disabled the chat is opened for tap to send and the user is told why" {
        val phone = FakePhone(isServiceEnabled = false)

        val result = autoSender().send(phone, chatMessage())

        result shouldBe SendResult.AUTO_SEND_SERVICE_DISABLED
        phone.tapToSendOpened shouldContainExactly listOf(chatMessage())
        PendingAutoSends.current().shouldBeNull()
    }

    "with the service disabled a missing app is still reported" {
        val phone = FakePhone(isServiceEnabled = false, openResult = SendResult.APP_NOT_INSTALLED)

        autoSender().send(phone, chatMessage()) shouldBe SendResult.APP_NOT_INSTALLED
    }

    "a locked phone never arms" {
        val phone = FakePhone(isDeviceLocked = true)

        autoSender().send(phone, chatMessage())

        PendingAutoSends.current().shouldBeNull()
    }

    "whatsapp is armed with the confirmed message before its chat is opened for automatic send" {
        val phone = FakePhone()

        val result = autoSender().send(phone, chatMessage())

        result shouldBe SendResult.AUTO_SENDING
        phone.autoSendChatsOpened shouldContainExactly listOf(chatMessage())
        phone.tapToSendOpened.shouldBeEmpty()
        phone.pendingWhenOpening shouldBe PendingAutoSend(
            ChatApp.WHATSAPP,
            CONTACT_NAME,
            INTERNATIONAL_NUMBER,
            MESSAGE_TEXT,
            ARMED_AT_MILLIS,
        )
        PendingAutoSends.current() shouldBe phone.pendingWhenOpening
    }

    "telegram is armed for its package" {
        val pending = armFor(MessagingChannel.TELEGRAM)

        pending.app.packageName shouldBe "org.telegram.messenger"
    }

    "arming replaces the previous pending send" {
        armFor(MessagingChannel.WHATSAPP)

        val pending = armFor(MessagingChannel.TELEGRAM)

        PendingAutoSends.current() shouldBe pending
    }

    "a missing app disarms" {
        val phone = FakePhone(openResult = SendResult.APP_NOT_INSTALLED)

        val result = autoSender().send(phone, chatMessage())

        result shouldBe SendResult.APP_NOT_INSTALLED
        PendingAutoSends.current().shouldBeNull()
    }

    "a failure while opening the app disarms" {
        val phone = object : AutoSendPhone by FakePhone() {
            override fun openChatForAutoSend(message: OutgoingMessage) =
                throw SecurityException("not allowed")
        }

        shouldThrow<SecurityException> { autoSender().send(phone, chatMessage()) }

        PendingAutoSends.current().shouldBeNull()
    }

    "signal arms with exactly the number shown in the confirmation" {
        val phone = FakePhone()
        val signalMessage = chatMessage(channel = MessagingChannel.SIGNAL)

        val result = autoSender().send(phone, signalMessage)

        result shouldBe SendResult.AUTO_SENDING
        phone.autoSendChatsOpened shouldContainExactly listOf(signalMessage)
        phone.tapToSendOpened.shouldBeEmpty()
        PendingAutoSends.current()?.internationalNumber shouldBe signalMessage.number
    }

    "a message not prepared for automatic sending falls back to tap to send and does not arm" {
        listOf(MessagingChannel.SIGNAL, MessagingChannel.WHATSAPP).forEach { channel ->
            val phone = FakePhone()
            val message = chatMessage(channel = channel, canAutoSend = false)

            autoSender().send(phone, message)

            phone.tapToSendOpened shouldContainExactly listOf(message)
            phone.autoSendChatsOpened.shouldBeEmpty()
            PendingAutoSends.current().shouldBeNull()
        }
    }

    "a chat number not in international format falls back to tap to send" {
        val phone = FakePhone()

        autoSender().send(phone, chatMessage(number = "912345678"))

        phone.pendingWhenOpening.shouldBeNull()
        PendingAutoSends.current().shouldBeNull()
    }

    "the pending send keeps private data out of its description" {
        val description = armFor(MessagingChannel.WHATSAPP).toString()

        listOf(CONTACT_NAME, INTERNATIONAL_NUMBER, MESSAGE_TEXT).forEach { private ->
            description.contains(private) shouldBe false
        }
    }
})
