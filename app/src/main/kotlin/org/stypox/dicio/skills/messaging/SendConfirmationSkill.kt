package org.stypox.dicio.skills.messaging

import org.dicio.skill.context.SkillContext
import org.dicio.skill.skill.AlwaysBestScore
import org.dicio.skill.skill.Score
import org.dicio.skill.skill.Skill
import org.dicio.skill.skill.SkillOutput
import org.dicio.skill.skill.Specificity
import org.dicio.skill.standard.StandardRecognizerData
import org.stypox.dicio.sentences.Sentences.UtilYesNo

/**
 * Recognizes the answer to "shall I send it?" more strictly than
 * [org.stypox.dicio.util.RecognizeYesNoSkill], see [classifyConfirmationAnswer]. It claims every
 * answer, so that an unclear one is asked again instead of being handled by another skill.
 */
class SendConfirmationSkill(
    private val yesNoData: StandardRecognizerData<UtilYesNo>,
    private val onAnswer: (ConfirmationAnswer) -> SkillOutput,
) : Skill<ConfirmationAnswer>(MessagingInfo, Specificity.HIGH) {

    override fun score(ctx: SkillContext, input: String): Pair<Score, ConfirmationAnswer> {
        val (score, result) = yesNoData.score(ctx, input)
        val answer = classifyConfirmationAnswer(
            isYes = result is UtilYesNo.Yes,
            score = score.scoreIn01Range(),
            hasNegation = hasNegationWord(input, ctx.sentencesLanguage),
        )
        return Pair(AlwaysBestScore, answer)
    }

    override suspend fun generateOutput(ctx: SkillContext, inputData: ConfirmationAnswer) =
        onAnswer(inputData)
}
