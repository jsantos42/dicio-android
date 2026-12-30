package org.stypox.dicio.skills.messaging

import java.net.URLEncoder

// WhatsApp's "click to chat" link, which expects the number without "+"
private const val WHATSAPP_CHAT_LINK = "https://wa.me/%s?text=%s"

// https://core.telegram.org/api/links#phone-number-links
private const val TELEGRAM_CHAT_LINK = "tg://resolve?phone=%s&text=%s"

// Signal's link to the chat of a number, which takes no text; the "+" is part of the link
private const val SIGNAL_CHAT_LINK = "sgnl://signal.me/#p/+%s"

private val INTERNATIONAL_NUMBER = Regex("\\+([0-9]{1,15})")

/**
 * @param internationalNumber the number in E.164 format, i.e. "+" followed by up to 15 digits
 * @throws IllegalArgumentException if [internationalNumber] is not in E.164 format
 */
fun whatsAppChatLink(internationalNumber: String, text: String): String =
    WHATSAPP_CHAT_LINK.format(digitsOf(internationalNumber), encodeQueryValue(text))

/**
 * @param internationalNumber the number in E.164 format, i.e. "+" followed by up to 15 digits
 * @throws IllegalArgumentException if [internationalNumber] is not in E.164 format
 */
fun telegramChatLink(internationalNumber: String, text: String): String =
    TELEGRAM_CHAT_LINK.format(digitsOf(internationalNumber), encodeQueryValue(text))

/**
 * @param internationalNumber the number in E.164 format, i.e. "+" followed by up to 15 digits
 * @throws IllegalArgumentException if [internationalNumber] is not in E.164 format
 */
fun signalChatLink(internationalNumber: String): String =
    SIGNAL_CHAT_LINK.format(digitsOf(internationalNumber))

fun isInternationalNumber(number: String): Boolean =
    INTERNATIONAL_NUMBER.matches(number)

/**
 * Percent-encodes [value] as UTF-8 so that it can be safely put in a URI query. Spaces become
 * "%20", since not every app decodes "+" as a space.
 */
fun encodeQueryValue(value: String): String =
    // URLEncoder encodes a literal "+" as "%2B", so any "+" left over is an encoded space
    URLEncoder.encode(value, Charsets.UTF_8.name()).replace("+", "%20")

private fun digitsOf(internationalNumber: String): String =
    INTERNATIONAL_NUMBER.matchEntire(internationalNumber)?.groupValues?.get(1)
        // the number is private, keep it out of logs and crash reports
        ?: throw IllegalArgumentException("Not a number in E.164 format")
