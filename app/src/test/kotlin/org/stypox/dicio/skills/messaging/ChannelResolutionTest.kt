package org.stypox.dicio.skills.messaging

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

private fun resolvedChannel(spokenApp: String) =
    resolveChannel(spokenApp, MessagingChannel.SMS)

class ChannelResolutionTest : StringSpec({
    "no spoken app uses the default channel" {
        resolveChannel(null, MessagingChannel.TELEGRAM) shouldBe
                ChannelResolution.Resolved(MessagingChannel.TELEGRAM)
    }

    "a blank spoken app uses the default channel" {
        resolveChannel("  ", MessagingChannel.SIGNAL) shouldBe
                ChannelResolution.Resolved(MessagingChannel.SIGNAL)
    }

    "speech recognition spellings of whatsapp" {
        listOf(
            "whatsapp", "WhatsApp", "whats app", "what's up", "uótsap", "zap", "o whatsapp",
        ).forEach { spokenApp ->
            resolvedChannel(spokenApp) shouldBe
                    ChannelResolution.Resolved(MessagingChannel.WHATSAPP)
        }
    }

    "speech recognition spellings of telegram" {
        listOf("telegram", "telegrama", "Telegram").forEach { spokenApp ->
            resolveChannel(spokenApp, MessagingChannel.WHATSAPP) shouldBe
                    ChannelResolution.Resolved(MessagingChannel.TELEGRAM)
        }
    }

    "speech recognition spellings of signal" {
        listOf("signal", "sinal", "o signal").forEach { spokenApp ->
            resolvedChannel(spokenApp) shouldBe
                    ChannelResolution.Resolved(MessagingChannel.SIGNAL)
        }
    }

    "sms and text messages map to sms even with another default" {
        listOf("sms", "SMS", "mensagem de texto", "text", "text message").forEach { spokenApp ->
            resolveChannel(spokenApp, MessagingChannel.WHATSAPP) shouldBe
                    ChannelResolution.Resolved(MessagingChannel.SMS)
        }
    }

    "an unknown app is reported instead of falling back to the default" {
        resolvedChannel(" facebook ") shouldBe ChannelResolution.Unknown("facebook")
    }
})
