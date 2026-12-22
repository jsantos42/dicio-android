package org.stypox.dicio.skills.messaging

import org.stypox.dicio.util.StringUtils
import java.text.Normalizer

sealed interface ChannelResolution {
    data class Resolved(val channel: MessagingChannel) : ChannelResolution

    /**
     * The user named an app that cannot be used to send messages, or that was misrecognized.
     */
    data class Unknown(val spokenApp: String) : ChannelResolution
}

private val DIACRITICS = Regex("\\p{Mn}+")
private val WORD_SEPARATORS = Regex("[^\\p{L}\\d]+")

// articles that the user may say before the app name ("app" is not one, see "whats app")
private val FILLER_WORDS = setOf("the", "o", "a")

// keys are the spoken words joined without spaces, so that e.g. "whats app" equals "whatsapp"
private val CHANNEL_BY_SPOKEN_NAME: Map<String, MessagingChannel> = mapOf(
    MessagingChannel.WHATSAPP to listOf(
        "whatsapp", "whatsap", "watsapp", "watsap", "wattsapp", "whatsup", "uatsap", "uatsapp",
        "uotsap", "uotsapp", "otsap", "zap", "zapzap",
    ),
    MessagingChannel.TELEGRAM to listOf("telegram", "telegrama", "telegrame", "telegran"),
    MessagingChannel.SIGNAL to listOf("signal", "sinal", "signau"),
    MessagingChannel.SMS to listOf(
        "sms", "esemes", "text", "texts", "texto", "textmessage", "textmessages",
        "mensagemdetexto", "mensagensdetexto",
    ),
).flatMap { (channel, spokenNames) -> spokenNames.map { it to channel } }.toMap()

/**
 * @param spokenApp the app name captured from the user's sentence, if any
 * @param defaultChannel the channel to use when the user did not name an app
 */
fun resolveChannel(spokenApp: String?, defaultChannel: MessagingChannel): ChannelResolution {
    val trimmedApp = spokenApp?.trim()
    if (trimmedApp.isNullOrEmpty()) {
        return ChannelResolution.Resolved(defaultChannel)
    }

    return CHANNEL_BY_SPOKEN_NAME[spokenNameKey(trimmedApp)]
        ?.let { ChannelResolution.Resolved(it) }
        ?: ChannelResolution.Unknown(trimmedApp)
}

private fun spokenNameKey(spokenApp: String): String =
    Normalizer.normalize(StringUtils.removePunctuation(spokenApp), Normalizer.Form.NFD)
        .replace(DIACRITICS, "")
        .lowercase()
        .split(WORD_SEPARATORS)
        .filter { it.isNotEmpty() && it !in FILLER_WORDS }
        .joinToString("")
