package org.stypox.dicio.skills.messaging

/**
 * The lowest score of a "yes" that sends the message. The "yes" has to cover essentially the whole
 * answer, so that a refusal that contains a "yes" phrase (e.g. "do not go for it") does not send.
 */
const val MIN_SEND_CONFIRMATION_SCORE = 0.9f

/**
 * The lowest score of a "no" that cancels the message. Refusing should be easy, so this is lower
 * than [MIN_SEND_CONFIRMATION_SCORE], but a lone "obrigado" (half of "não obrigado") is unclear.
 */
const val MIN_REFUSAL_SCORE = 0.7f

/**
 * The lowest score of the best yes/no match at which an unclear answer is still taken as an
 * attempt to answer the confirmation, and so asked again; below it the answer is left to the other
 * skills (e.g. "what time is it"). It is not above the lowest threshold at which the skill ranker
 * picks a high specificity skill, so that an answer left to the other skills is never picked anyway.
 */
const val MIN_PLAUSIBLE_ANSWER_SCORE = 0.5f

// written in lowercase and without accents, as returned by normalizedWords()
private val NEGATION_WORDS_BY_LANGUAGE: Map<String, Set<String>> = mapOf(
    "en" to setOf("no", "not", "don", "dont", "never", "nope", "nah"),
    "pt" to setOf("nao", "nunca", "nem", "jamais"),
)

enum class ConfirmationAnswer {
    SEND,
    CANCEL,

    /**
     * Neither clearly yes nor clearly no: the user is asked again.
     */
    UNCLEAR,
}

/**
 * @param isYes whether the best yes/no match for the answer is "yes"
 * @param score the score in the range [0, 1] of the best yes/no match
 * @param hasNegation whether the answer contains a negation word, see [hasNegationWord]
 */
fun classifyConfirmationAnswer(
    isYes: Boolean,
    score: Float,
    hasNegation: Boolean,
): ConfirmationAnswer = when {
    hasNegation -> ConfirmationAnswer.CANCEL
    isYes && score >= MIN_SEND_CONFIRMATION_SCORE -> ConfirmationAnswer.SEND
    !isYes && score >= MIN_REFUSAL_SCORE -> ConfirmationAnswer.CANCEL
    else -> ConfirmationAnswer.UNCLEAR
}

/**
 * Whether the confirmation takes [answer] for itself instead of leaving it to the other skills:
 * clear answers and negations always, unclear ones only if they plausibly answer it.
 *
 * @param score the score in the range [0, 1] of the best yes/no match
 */
fun isClaimedAnswer(answer: ConfirmationAnswer, score: Float): Boolean =
    answer != ConfirmationAnswer.UNCLEAR || score >= MIN_PLAUSIBLE_ANSWER_SCORE

/**
 * @param language the sentences language; languages without known negation words never have one
 */
fun hasNegationWord(answer: String, language: String): Boolean {
    val negationWords = NEGATION_WORDS_BY_LANGUAGE[language] ?: return false
    return normalizedWords(answer).any { it in negationWords }
}
