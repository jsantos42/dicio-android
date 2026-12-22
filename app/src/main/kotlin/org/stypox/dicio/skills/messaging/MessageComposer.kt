package org.stypox.dicio.skills.messaging

import org.dicio.skill.skill.SkillOutput

/**
 * Prepares the message for the contact the user chose, asking for the text if it is missing, and
 * hands it to [confirm]. Every number that may be used to send it is known before the
 * confirmation, where the user sees it.
 *
 * @param text the text of the message, or an empty string if the user has not said it yet
 * @param isAutoSendOn whether the user turned automatic sending on, so that Signal, which is
 * otherwise shared without a number, needs the E.164 number of the contact
 */
class MessageComposer(
    private val channel: MessagingChannel,
    private val text: String,
    private val numberFormatter: InternationalNumberFormatter,
    private val isAutoSendOn: Boolean,
    private val confirm: (OutgoingMessage) -> SkillOutput,
) {
    /**
     * @param hasNamesake whether another contact has the same name (see [hasNamesake]), so that
     * Signal's chat title cannot tell them apart and Signal is not sent automatically
     */
    fun compose(contactName: String, number: String, hasNamesake: Boolean): SkillOutput {
        val message = if (channel.needsInternationalNumber) {
            val internationalNumber = numberFormatter.format(number)
                ?: return MessagingOutput.NoCountryCode(contactName, channel)
            OutgoingMessage(contactName, internationalNumber, channel, text, canAutoSend = true)
        } else {
            autoSendSignalMessage(contactName, number, hasNamesake)
                ?: OutgoingMessage(contactName, number, channel, text)
        }

        return if (text.isEmpty()) {
            MessagingOutput.AskForText { spokenText -> confirm(message.copy(text = spokenText)) }
        } else {
            confirm(message)
        }
    }

    /**
     * @return the Signal message addressed to the E.164 number of the contact, or null if it may
     * not be sent automatically, in which case the user picks the chat in Signal
     */
    private fun autoSendSignalMessage(
        contactName: String,
        number: String,
        hasNamesake: Boolean,
    ): OutgoingMessage? {
        if (channel != MessagingChannel.SIGNAL || !isAutoSendOn || hasNamesake) {
            return null
        }
        val internationalNumber = numberFormatter.format(number) ?: return null
        return OutgoingMessage(contactName, internationalNumber, channel, text, canAutoSend = true)
    }
}

/**
 * Whether more than one of [contactNames], which include [contactName], equals [contactName]
 * ignoring case, accents and punctuation, as chat titles cannot tell such contacts apart.
 */
fun hasNamesake(contactName: String, contactNames: List<String>): Boolean {
    val words = normalizedWords(contactName)
    return contactNames.count { normalizedWords(it) == words } > 1
}
