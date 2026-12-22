package org.stypox.dicio.sentences

import io.kotest.assertions.withClue
import io.kotest.matchers.floats.shouldBeGreaterThan
import io.kotest.matchers.floats.shouldBeLessThanOrEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.types.shouldBeInstanceOf
import org.dicio.skill.skill.Specificity
import org.dicio.skill.standard.StandardRecognizerData
import org.dicio.skill.standard.StandardScore
import org.dicio.skill.standard.util.MatchHelper
import org.stypox.dicio.eval.SkillRanker

/**
 * The threshold above which [SkillRanker] accepts a skill in the first round in which skills of
 * this specificity are considered, i.e. even if a skill with a lower specificity matches better.
 */
private val Specificity.firstRoundThreshold: Float
    get() = when (this) {
        Specificity.HIGH -> SkillRanker.HIGH_THRESHOLD_1
        Specificity.MEDIUM -> SkillRanker.MEDIUM_THRESHOLD_2
        Specificity.LOW -> SkillRanker.LOW_THRESHOLD_3
    }

/**
 * The threshold above which [SkillRanker] accepts a skill of this specificity in the last round,
 * when no skill scored well enough in the previous rounds.
 */
private val Specificity.lastRoundThreshold: Float
    get() = when (this) {
        Specificity.HIGH -> SkillRanker.HIGH_THRESHOLD_3
        Specificity.MEDIUM -> SkillRanker.MEDIUM_THRESHOLD_3
        Specificity.LOW -> SkillRanker.LOW_THRESHOLD_3
    }

fun <T> StandardRecognizerData<T>?.bestMatch(input: String): Pair<StandardScore, T> {
    val data = this.shouldNotBeNull()
    // no ParserFormatter: dicio-numbers has no Portuguese support yet
    return data.score(MatchHelper(null, input), input)
}

fun <T> StandardRecognizerData<T>?.shouldMatch(input: String): T {
    val (score, result) = bestMatch(input)
    withClue("score of \"$input\" for result $result") {
        score.scoreIn01Range() shouldBeGreaterThan this!!.specificity.firstRoundThreshold
    }
    return result
}

inline fun <reified R : Any> StandardRecognizerData<*>?.shouldMatchAs(input: String): R =
    shouldMatch(input).shouldBeInstanceOf<R>()

// the matcher keeps the whitespace around captures, the skills trim it
fun String?.trimmedCapture() = this?.trim()

/**
 * Asserts that the ranker would not accept [input] for [this] in any round, i.e. not even when no
 * other skill matches.
 */
fun <T> StandardRecognizerData<T>?.shouldNotMatch(input: String) {
    val (score, result) = bestMatch(input)
    withClue("score of \"$input\" for unrelated result $result") {
        score.scoreIn01Range() shouldBeLessThanOrEqual this!!.specificity.lastRoundThreshold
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
