package org.stypox.dicio.skills.messaging

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

private fun decision(
    channel: MessagingChannel = MessagingChannel.SMS,
    isDeviceLocked: Boolean = false,
    allowSmsWhenLocked: Boolean = false,
    elapsedMillis: Long = 0L,
) = decideSend(channel, isDeviceLocked, allowSmsWhenLocked, elapsedMillis)

class SendDecisionTest : StringSpec({
    "an unlocked phone sends within the timeout" {
        decision(elapsedMillis = CONFIRMATION_TIMEOUT_MILLIS) shouldBe SendDecision.SEND
    }

    "a confirmation older than the timeout expires" {
        decision(elapsedMillis = CONFIRMATION_TIMEOUT_MILLIS + 1) shouldBe SendDecision.EXPIRED
    }

    "an expired confirmation on a locked phone is reported as expired" {
        decision(isDeviceLocked = true, elapsedMillis = CONFIRMATION_TIMEOUT_MILLIS + 1) shouldBe
                SendDecision.EXPIRED
    }

    "a locked phone refuses every channel by default" {
        MessagingChannel.entries.forEach { channel ->
            decision(channel = channel, isDeviceLocked = true) shouldBe SendDecision.LOCKED
        }
    }

    "a locked phone sends sms when the user allows it" {
        decision(isDeviceLocked = true, allowSmsWhenLocked = true) shouldBe SendDecision.SEND
    }

    "a locked phone never opens chat apps" {
        decision(
            channel = MessagingChannel.TELEGRAM,
            isDeviceLocked = true,
            allowSmsWhenLocked = true,
        ) shouldBe SendDecision.LOCKED
    }
})
