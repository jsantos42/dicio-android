package org.stypox.dicio.sentences

import io.kotest.assertions.withClue
import io.kotest.matchers.floats.shouldBeGreaterThan
import io.kotest.matchers.floats.shouldBeLessThan
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.types.shouldBeInstanceOf
import org.dicio.skill.skill.Specificity
import org.dicio.skill.standard.StandardRecognizerData
import org.dicio.skill.standard.StandardScore
import org.dicio.skill.standard.util.MatchHelper

// mirror the thresholds SkillRanker uses to accept a skill without falling back
private const val HIGH_SPECIFICITY_THRESHOLD = 0.85f
private const val OTHER_SPECIFICITY_THRESHOLD = 0.90f

fun <T> StandardRecognizerData<T>?.bestMatch(input: String): Pair<StandardScore, T> {
    val data = this.shouldNotBeNull()
    // no ParserFormatter: dicio-numbers has no Portuguese support yet
    return data.score(MatchHelper(null, input), input)
}

fun <T> StandardRecognizerData<T>?.shouldMatch(input: String): T {
    val (score, result) = bestMatch(input)
    val threshold = if (this!!.specificity == Specificity.HIGH)
        HIGH_SPECIFICITY_THRESHOLD
    else
        OTHER_SPECIFICITY_THRESHOLD
    withClue("score of \"$input\" for result $result") {
        score.scoreIn01Range() shouldBeGreaterThan threshold
    }
    return result
}

inline fun <reified R : Any> StandardRecognizerData<*>?.shouldMatchAs(input: String): R =
    shouldMatch(input).shouldBeInstanceOf<R>()

// the matcher keeps the whitespace around captures, the skills trim it
fun String?.trimmedCapture() = this?.trim()

fun <T> StandardRecognizerData<T>?.shouldNotMatch(input: String) {
    val (score, result) = bestMatch(input)
    withClue("score of \"$input\" for unrelated result $result") {
        score.scoreIn01Range() shouldBeLessThan HIGH_SPECIFICITY_THRESHOLD
    }
}

/**
 * Asserts that [input] scores higher for [this] than for [other], i.e. that [other] does not steal
 * an utterance that belongs to [this].
 */
fun StandardRecognizerData<*>?.shouldOutrank(other: StandardRecognizerData<*>?, input: String) {
    val ownScore = bestMatch(input).first.scoreIn01Range()
    val otherScore = other.bestMatch(input).first.scoreIn01Range()
    withClue("score of \"$input\" compared to the score of another skill") {
        ownScore shouldBeGreaterThan otherScore
    }
}
