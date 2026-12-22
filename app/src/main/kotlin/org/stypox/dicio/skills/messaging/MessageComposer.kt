package org.stypox.dicio.skills.messaging

import org.dicio.skill.skill.SkillOutput

/**
 * Prepares the message for the contact the user chose, asking for the text if it is missing, and
 * hands it to [confirm].
 *
 * @param text the text of the message, or an empty string if the user has not said it yet
 */
class MessageComposer(
    private val channel: MessagingChannel,
    private val text: String,
    private val numberFormatter: InternationalNumberFormatter,
    private val confirm: (OutgoingMessage) -> SkillOutput,
) {
    fun compose(contactName: String, number: String): SkillOutput {
        val address = if (channel.needsInternationalNumber) {
            numberFormatter.format(number)
                ?: return MessagingOutput.NoCountryCode(contactName, channel)
        } else {
            number
        }

        val message = OutgoingMessage(contactName, address, channel, text)
        return if (text.isEmpty()) {
            MessagingOutput.AskForText { spokenText -> confirm(message.copy(text = spokenText)) }
        } else {
            confirm(message)
        }
    }
}
