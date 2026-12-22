package org.stypox.dicio.skills.messaging

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class ChatLinksTest : StringSpec({
    "whatsapp link uses the digits of the number and the encoded text" {
        whatsAppChatLink("+351912345678", "olá") shouldBe
                "https://wa.me/351912345678?text=ol%C3%A1"
    }

    "telegram link uses the digits of the number and the encoded text" {
        telegramChatLink("+351912345678", "olá") shouldBe
                "tg://resolve?phone=351912345678&text=ol%C3%A1"
    }

    "signal link opens the chat of the number with its plus sign" {
        signalChatLink("+351912345678") shouldBe "sgnl://signal.me/#p/+351912345678"
    }

    "signal link only accepts numbers in e.164 format" {
        listOf(
            "351912345678",
            "+351 912 345 678",
            "+351912345678#u/other",
            "+351912345678/x",
            "",
        ).forEach { number ->
            shouldThrow<IllegalArgumentException> { signalChatLink(number) }
        }
    }

    "spaces are encoded as %20 and not as plus signs" {
        encodeQueryValue("i am late") shouldBe "i%20am%20late"
    }

    "plus signs in the text stay distinguishable from spaces" {
        encodeQueryValue("1+1") shouldBe "1%2B1"
    }

    "characters with a meaning in urls are encoded" {
        listOf(
            "a&b" to "a%26b",
            "#tag" to "%23tag",
            "a=b?" to "a%3Db%3F",
            "50%" to "50%25",
            "x/y" to "x%2Fy",
        ).forEach { (text, encoded) ->
            encodeQueryValue(text) shouldBe encoded
        }
    }

    "accents and emoji are encoded as utf-8" {
        encodeQueryValue("jantar à noite") shouldBe "jantar%20%C3%A0%20noite"
        encodeQueryValue("😀") shouldBe "%F0%9F%98%80"
    }

    "user text cannot inject another query parameter" {
        whatsAppChatLink("+39123456", "hi&phone=000") shouldBe
                "https://wa.me/39123456?text=hi%26phone%3D000"
    }

    "the international number must be a plus followed by digits only" {
        listOf(
            "351912345678",
            "+351 912 345 678",
            "+351912345678&text=x",
            "+",
            "",
            "+12345678901234567",
        ).forEach { number ->
            shouldThrow<IllegalArgumentException> { whatsAppChatLink(number, "hi") }
        }
    }
})
