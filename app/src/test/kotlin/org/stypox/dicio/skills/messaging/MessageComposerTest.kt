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
    InternationalNumberFormatter("pt") { _, _ -> INTERNATIONAL_NUMBER }
private val failingFormatter =
    InternationalNumberFormatter("pt") { _, _ -> null }

private fun composer(
    channel: MessagingChannel,
    text: String,
    numberFormatter: InternationalNumberFormatter = workingFormatter,
    isAutoSendOn: Boolean = false,
) = MessageComposer(channel, text, numberFormatter, isAutoSendOn, ::ConfirmationRequested)

private fun MessageComposer.compose(contactName: String, number: String) =
    compose(contactName, number, hasNamesake = false)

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

    "chat apps use the international number and may be sent automatically" {
        composer(MessagingChannel.WHATSAPP, "olá").compose("João", STORED_NUMBER) shouldBe
                ConfirmationRequested(
                    OutgoingMessage(
                        "João", INTERNATIONAL_NUMBER, MessagingChannel.WHATSAPP, "olá",
                        canAutoSend = true,
                    )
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

    "signal with automatic sending confirms the international number it will open" {
        composer(MessagingChannel.SIGNAL, "olá", isAutoSendOn = true)
            .compose("João", STORED_NUMBER) shouldBe ConfirmationRequested(
                OutgoingMessage(
                    "João", INTERNATIONAL_NUMBER, MessagingChannel.SIGNAL, "olá",
                    canAutoSend = true,
                )
            )
    }

    "signal without automatic sending is shared for the user to pick the chat" {
        composer(MessagingChannel.SIGNAL, "olá").compose("João", STORED_NUMBER) shouldBe
                ConfirmationRequested(
                    OutgoingMessage("João", STORED_NUMBER, MessagingChannel.SIGNAL, "olá")
                )
    }

    "signal is not sent automatically when the number has no country code" {
        composer(MessagingChannel.SIGNAL, "olá", failingFormatter, isAutoSendOn = true)
            .compose("João", STORED_NUMBER) shouldBe ConfirmationRequested(
                OutgoingMessage("João", STORED_NUMBER, MessagingChannel.SIGNAL, "olá")
            )
    }

    "signal is not sent automatically to a contact whose name another contact has" {
        composer(MessagingChannel.SIGNAL, "olá", isAutoSendOn = true)
            .compose("João", STORED_NUMBER, hasNamesake = true) shouldBe ConfirmationRequested(
                OutgoingMessage("João", STORED_NUMBER, MessagingChannel.SIGNAL, "olá")
            )
    }

    "a contact has a namesake when another contact has the same normalized name" {
        hasNamesake("João Silva", listOf("João Silva", "joao  SILVA")) shouldBe true
    }

    "a contact alone with its name has no namesake" {
        hasNamesake("João", listOf("João", "João Silva", "Joana")) shouldBe false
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
