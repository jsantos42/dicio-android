package org.stypox.dicio.skills.messaging

import org.dicio.skill.context.SkillContext
import org.dicio.skill.skill.AlwaysBestScore
import org.dicio.skill.skill.AlwaysWorstScore
import org.dicio.skill.skill.Score
import org.dicio.skill.skill.Skill
import org.dicio.skill.skill.SkillOutput
import org.dicio.skill.skill.Specificity
import org.dicio.skill.standard.StandardRecognizerData
import org.stypox.dicio.sentences.Sentences.UtilYesNo

/**
 * Recognizes the answer to "shall I send it?" more strictly than
 * [org.stypox.dicio.util.RecognizeYesNoSkill], see [classifyConfirmationAnswer]. It claims clear
 * answers, negations and unclear answers that plausibly answer it (see [isClaimedAnswer]), so that
 * these are asked again instead of being handled by another skill; anything else, and every answer
 * once the confirmation has expired, is left to the other skills. A refusal never sends.
 *
 * @param isExpired whether the confirmation has expired, see [CONFIRMATION_TIMEOUT_MILLIS]
 */
class SendConfirmationSkill(
    private val yesNoData: StandardRecognizerData<UtilYesNo>,
    private val isExpired: () -> Boolean,
    private val onAnswer: suspend (ConfirmationAnswer) -> SkillOutput,
) : Skill<ConfirmationAnswer>(MessagingInfo, Specificity.HIGH) {

    override fun score(ctx: SkillContext, input: String): Pair<Score, ConfirmationAnswer> {
        if (isExpired()) {
            return Pair(AlwaysWorstScore, ConfirmationAnswer.UNCLEAR)
        }

        val (score, result) = yesNoData.score(ctx, input)
        val answer = classifyConfirmationAnswer(
            isYes = result is UtilYesNo.Yes,
            score = score.scoreIn01Range(),
            hasNegation = hasNegationWord(input, ctx.sentencesLanguage),
        )
        val claim = if (isClaimedAnswer(answer, score.scoreIn01Range())) AlwaysBestScore else score
        return Pair(claim, answer)
    }

    override suspend fun generateOutput(ctx: SkillContext, inputData: ConfirmationAnswer) =
        onAnswer(inputData)
}
