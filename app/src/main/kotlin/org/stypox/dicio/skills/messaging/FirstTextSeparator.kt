package org.stypox.dicio.skills.messaging

import org.stypox.dicio.sentences.Sentences.Messaging

/**
 * When the text of the message contains the separator itself (e.g. "send a message to john saying
 * he keeps saying hi"), the sentences match equally well with the contact ending before any of the
 * separators, and the matcher picks the last one. Contact names rarely contain a separator, so
 * this moves everything after the *first* occurrence of the separator that was matched into the
 * text, regardless of the language.
 *
 * @param input the user input that produced this match; captures are substrings of it
 */
fun Messaging.Send.withTextAfterFirstSeparator(input: String): Messaging.Send {
    val who = who ?: return this
    val what = what ?: return this

    val whatStart = input.lastIndexOf(what)
    val whoStart = input.lastIndexOf(who, whatStart - who.length)
    if (whatStart < 0 || whoStart < 0) {
        return this
    }
    val whoEnd = whoStart + who.length

    // the app is only relevant if it was said between the contact and the text
    val appRange = app?.let { spokenApp ->
        input.lastIndexOf(spokenApp, whatStart - spokenApp.length)
            .takeIf { it >= whoEnd }
            ?.let { it until it + spokenApp.length }
    }
    val appStart = appRange?.first
    val separatorStart = appRange?.let { it.last + 1 } ?: whoEnd

    val separator = input.substring(separatorStart, whatStart).trim()
    if (separator.isEmpty()) {
        return this
    }
    val firstSeparator = wholeWordsRegex(separator)
        .find(input.substring(whoStart, separatorStart))
        ?: return this
    val splitStart = whoStart + firstSeparator.range.first
    val splitEnd = whoStart + firstSeparator.range.last + 1

    return Messaging.Send(
        who = if (splitStart < whoEnd) input.substring(whoStart, splitStart) else who,
        what = input.substring(splitEnd),
        app = when {
            appStart == null -> app
            splitStart < appStart -> null // the app was actually part of the text
            else -> input.substring(appStart, splitStart)
        },
    )
}

private fun wholeWordsRegex(words: String): Regex =
    Regex("(?<![\\p{L}\\d])" + Regex.escape(words) + "(?![\\p{L}\\d])")
