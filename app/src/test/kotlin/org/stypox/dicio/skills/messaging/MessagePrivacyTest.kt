package org.stypox.dicio.skills.messaging

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.string.shouldNotContain

private const val NUMBER = "+351912345678"
private const val TEXT = "the door code is 4321"

private val message = OutgoingMessage("João", NUMBER, MessagingChannel.WHATSAPP, TEXT)

class MessagePrivacyTest : StringSpec({
    "an outgoing message does not reveal its number or text" {
        val description = message.toString()

        description shouldNotContain NUMBER
        description shouldNotContain TEXT
    }

    "a delivered output does not reveal the number or text" {
        val description = MessagingOutput.Delivered(message, SendResult.CHAT_OPENED).toString()

        description shouldNotContain NUMBER
        description shouldNotContain TEXT
    }

    "a pending message does not reveal the number or text" {
        val description = PendingMessage(message, askedAtMillis = 0L).toString()

        description shouldNotContain NUMBER
        description shouldNotContain TEXT
    }

    "an invalid number is not put in the exception message" {
        val exception = shouldThrow<IllegalArgumentException> {
            whatsAppChatLink("912 345 678", TEXT)
        }

        exception.message.orEmpty() shouldNotContain "912 345 678"
    }
})
