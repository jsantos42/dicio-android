package org.stypox.dicio.skills.messaging

import androidx.compose.runtime.Composable
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import org.dicio.skill.context.SkillContext
import org.dicio.skill.skill.SkillOutput
import org.stypox.dicio.mocked

private const val STORED_NUMBER = "912 345 678"
private const val INTERNATIONAL_NUMBER = "+351912345678"

private data class ConfirmationRequested(val message: OutgoingMessage) : SkillOutput {
    override fun getSpeechOutput(ctx: SkillContext): String = mocked()

    @Composable
    override fun GraphicalOutput(ctx: SkillContext) {
        mocked()
    }
}

private val workingFormatter =
    InternationalNumberFormatter(listOf("pt")) { _, _ -> INTERNATIONAL_NUMBER }
private val failingFormatter =
    InternationalNumberFormatter(listOf("pt")) { _, _ -> null }

private fun composer(
    channel: MessagingChannel,
    text: String,
    numberFormatter: InternationalNumberFormatter = workingFormatter,
) = MessageComposer(channel, text, numberFormatter, ::ConfirmationRequested)

class MessageComposerTest : StringSpec({
    "sms uses the number as stored in the contact" {
        composer(MessagingChannel.SMS, "olá").compose("João", STORED_NUMBER) shouldBe
                ConfirmationRequested(
                    OutgoingMessage("João", STORED_NUMBER, MessagingChannel.SMS, "olá")
                )
    }

    "sms does not need a country code" {
        composer(MessagingChannel.SMS, "olá", failingFormatter)
            .compose("João", STORED_NUMBER)
            .shouldBeInstanceOf<ConfirmationRequested>()
    }

    "chat apps use the international number" {
        composer(MessagingChannel.WHATSAPP, "olá").compose("João", STORED_NUMBER) shouldBe
                ConfirmationRequested(
                    OutgoingMessage("João", INTERNATIONAL_NUMBER, MessagingChannel.WHATSAPP, "olá")
                )
    }

    "chat apps stop when the number has no country code" {
        composer(MessagingChannel.TELEGRAM, "olá", failingFormatter)
            .compose("João", STORED_NUMBER) shouldBe
                MessagingOutput.NoCountryCode("João", MessagingChannel.TELEGRAM)
    }

    "signal does not need a country code because the user picks the chat" {
        composer(MessagingChannel.SIGNAL, "olá", failingFormatter)
            .compose("João", STORED_NUMBER)
            .shouldBeInstanceOf<ConfirmationRequested>()
    }

    "a missing text is asked for before confirming" {
        val askForText = composer(MessagingChannel.SMS, "").compose("João", STORED_NUMBER)
            .shouldBeInstanceOf<MessagingOutput.AskForText>()

        askForText.withText("  estou atrasado ") shouldBe ConfirmationRequested(
            OutgoingMessage("João", STORED_NUMBER, MessagingChannel.SMS, "estou atrasado")
        )
    }

    "a blank answer to the text question cancels the message" {
        val askForText = composer(MessagingChannel.SMS, "").compose("João", STORED_NUMBER)
            .shouldBeInstanceOf<MessagingOutput.AskForText>()

        askForText.withText("   ") shouldBe MessagingOutput.Cancelled
    }
})
