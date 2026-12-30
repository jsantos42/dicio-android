package org.stypox.dicio.skills.messaging

import java.text.Normalizer

private val DIACRITICS = Regex("\\p{Mn}+")
private val WORD_SEPARATORS = Regex("[^\\p{L}\\d]+")

/**
 * The words of [text] in lowercase and without accents, so that what the user typed or the speech
 * recognizer wrote compares equal to the reference words (e.g. "Não" and "nao").
 */
fun normalizedWords(text: String): List<String> =
    Normalizer.normalize(text, Normalizer.Form.NFD)
        .replace(DIACRITICS, "")
        .lowercase()
        .split(WORD_SEPARATORS)
        .filter { it.isNotEmpty() }
