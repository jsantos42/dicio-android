package org.stypox.dicio.skills.messaging

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class MessagingChannelTest : StringSpec({
    "an unlocked device can use every channel" {
        MessagingChannel.entries.forEach { channel ->
            isChannelAvailable(isDeviceLocked = false, channel = channel) shouldBe true
        }
    }

    "a locked device can still send sms" {
        isChannelAvailable(isDeviceLocked = true, channel = MessagingChannel.SMS) shouldBe true
    }

    "a locked device cannot open another app" {
        listOf(
            MessagingChannel.WHATSAPP,
            MessagingChannel.TELEGRAM,
            MessagingChannel.SIGNAL,
        ).forEach { channel ->
            isChannelAvailable(isDeviceLocked = true, channel = channel) shouldBe false
        }
    }

    "only chat links need an international number" {
        MessagingChannel.entries.filter { it.needsInternationalNumber } shouldBe
                listOf(MessagingChannel.WHATSAPP, MessagingChannel.TELEGRAM)
    }

    "every default channel setting maps to a channel" {
        listOf(
            MessagingDefaultChannel.DEFAULT_CHANNEL_SMS to MessagingChannel.SMS,
            MessagingDefaultChannel.DEFAULT_CHANNEL_WHATSAPP to MessagingChannel.WHATSAPP,
            MessagingDefaultChannel.DEFAULT_CHANNEL_TELEGRAM to MessagingChannel.TELEGRAM,
            MessagingDefaultChannel.DEFAULT_CHANNEL_SIGNAL to MessagingChannel.SIGNAL,
            MessagingDefaultChannel.UNRECOGNIZED to MessagingChannel.SMS,
        ).forEach { (setting, channel) ->
            setting.toMessagingChannel() shouldBe channel
        }
    }

    "every channel maps back to its default channel setting" {
        MessagingChannel.entries.forEach { channel ->
            channel.toDefaultChannelSetting().toMessagingChannel() shouldBe channel
        }
    }
})
