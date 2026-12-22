package org.stypox.dicio.skills.messaging

import org.dicio.skill.standard.StandardRecognizerData
import org.dicio.skill.standard.StandardScore
import org.dicio.skill.standard.capture.StringCapture
import org.dicio.skill.standard.util.MatchHelper
import org.stypox.dicio.eval.SkillRanker
import org.stypox.dicio.sentences.Sentences.Messaging

private val WORD = Regex("[\\p{L}\\d]+")

// tolerates the rounding errors that accumulate when summing word weights
private const val WEIGHT_TOLERANCE = 0.01f

private const val WHO = "who"
private const val WHAT = "what"
private const val APP = "app"

/**
 * When the text of the message contains a separator (e.g. "send a message to john saying he keeps
 * saying hi"), the sentences match equally well with the contact ending before any of the
 * separators, and the matcher picks the last one. Contact names rarely contain a separator, so
 * this makes the contact end before the *first* separator, and everything after it the text.
 *
 * The earliest separator is found by matching ever longer prefixes of the input, which only
 * contain the earliest separators, so the separators are those that the sentences allow,
 * compared the way the matcher compares them, in any language.
 *
 * @param helper the match helper for the whole user input
 */
fun StandardRecognizerData<Messaging>.scoreWithTextAfterFirstSeparator(
    helper: MatchHelper,
): Pair<StandardScore, Messaging> {
    val (score, match) = score(helper, helper.userInput)
    // the prefixes are matched only for inputs that the skill ranker may choose this skill for
    if (score.scoreIn01Range() <= SkillRanker.lowestChoosableScore(specificity)) {
        return Pair(score, match)
    }
    val firstSplit = firstSeparatorSplit(helper, score) ?: return Pair(score, match)
    return Pair(score, firstSplit)
}

/**
 * The captures of a match that has both a contact and a text.
 */
private class Split(
    val score: StandardScore,
    val who: StringCapture,
    val what: StringCapture,
    val app: StringCapture?,
) {
    /**
     * Where the separator starts, i.e. after the contact, or after the app if it is said after
     * the contact.
     */
    val separatorStart: Int = maxOf(who.end, app?.end ?: who.end)

    /**
     * Whether this split of a prefix of the input explains its words at least as well as [other]
     * explains the whole input, i.e. whether no separator or word was left unmatched to obtain it.
     */
    fun isAsCompleteAs(other: Split): Boolean =
        score.userWeight - score.userMatched <=
                other.score.userWeight - other.score.userMatched + WEIGHT_TOLERANCE &&
        score.refWeight - score.refMatched <=
                other.score.refWeight - other.score.refMatched + WEIGHT_TOLERANCE
}

private fun splitOf(score: StandardScore): Split? {
    val who = score.capture(WHO) ?: return null
    val what = score.capture(WHAT) ?: return null
    return Split(score, who, what, score.capture(APP))
}

private fun StandardScore.capture(name: String): StringCapture? =
    exploreCapturingGroupsTree(capturingGroups, name) as StringCapture?

private fun StandardRecognizerData<Messaging>.firstSeparatorSplit(
    helper: MatchHelper,
    score: StandardScore,
): Messaging.Send? {
    val input = helper.userInput
    val fullSplit = splitOf(score) ?: return null

    // the prefixes end after each word, up to the first word of the text in the full match
    val firstWordOfTextEnd = WORD.find(input, fullSplit.what.start)?.range?.last?.plus(1)
        ?: input.length
    val prefixSplits = WORD.findAll(input, fullSplit.who.start)
        .map { it.range.last + 1 }
        .takeWhile { it <= firstWordOfTextEnd }
        .mapNotNull { prefixEnd -> splitOfPrefix(helper, input.substring(0, prefixEnd)) }
        .filter { it.isAsCompleteAs(fullSplit) }
        .toList()

    // the shortest prefix with a text ends right after the first separator, and longer prefixes
    // with the separator in the same place show how many of the following words still belong to
    // the separator (e.g. "saying" may be followed by "that")
    val separatorStart = prefixSplits.firstOrNull()?.separatorStart ?: return null
    val firstSplit = prefixSplits
        .filter { it.separatorStart == separatorStart }
        .maxBy { it.what.start }

    return Messaging.Send(
        who = input.substring(firstSplit.who.start, firstSplit.who.end),
        what = input.substring(firstSplit.what.start, fullSplit.what.end),
        app = firstSplit.app?.let { input.substring(it.start, it.end) },
    )
}

private fun StandardRecognizerData<Messaging>.splitOfPrefix(
    helper: MatchHelper,
    prefix: String,
): Split? = splitOf(score(MatchHelper(helper.parserFormatter, prefix), prefix).first)
