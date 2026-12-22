package org.stypox.dicio.skills.messaging

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import org.stypox.dicio.eval.SkillRanker

class ConfirmationAnswerTest : StringSpec({
    "a yes covering the whole answer sends" {
        classifyConfirmationAnswer(isYes = true, score = 1.0f, hasNegation = false) shouldBe
                ConfirmationAnswer.SEND
        classifyConfirmationAnswer(
            isYes = true, score = MIN_SEND_CONFIRMATION_SCORE, hasNegation = false
        ) shouldBe ConfirmationAnswer.SEND
    }

    "a yes covering only part of the answer is unclear" {
        classifyConfirmationAnswer(isYes = true, score = 0.8f, hasNegation = false) shouldBe
                ConfirmationAnswer.UNCLEAR
    }

    "a negation cancels even a full yes" {
        classifyConfirmationAnswer(isYes = true, score = 1.0f, hasNegation = true) shouldBe
                ConfirmationAnswer.CANCEL
    }

    "a no cancels even when it covers only part of the answer" {
        classifyConfirmationAnswer(
            isYes = false, score = MIN_REFUSAL_SCORE, hasNegation = false
        ) shouldBe ConfirmationAnswer.CANCEL
    }

    "a weak no is unclear" {
        classifyConfirmationAnswer(isYes = false, score = 0.3f, hasNegation = false) shouldBe
                ConfirmationAnswer.UNCLEAR
    }

    "negation words are found ignoring case, accents and punctuation" {
        hasNegationWord("Sim, NAO envies", "pt") shouldBe true
        hasNegationWord("não", "pt") shouldBe true
        hasNegationWord("don't", "en") shouldBe true
        hasNegationWord("do not", "en") shouldBe true
    }

    "words merely containing a negation are not negations" {
        hasNegationWord("nota", "pt") shouldBe false
        hasNegationWord("nothing", "en") shouldBe false
    }

    "languages without negation words never find one" {
        hasNegationWord("nein", "de") shouldBe false
    }

    "clear answers are always claimed by the confirmation" {
        isClaimedAnswer(ConfirmationAnswer.SEND, score = MIN_SEND_CONFIRMATION_SCORE) shouldBe true
        isClaimedAnswer(ConfirmationAnswer.CANCEL, score = 0.0f) shouldBe true
    }

    "an unclear answer is claimed only when it plausibly answers the confirmation" {
        isClaimedAnswer(ConfirmationAnswer.UNCLEAR, score = MIN_PLAUSIBLE_ANSWER_SCORE) shouldBe
                true
        isClaimedAnswer(ConfirmationAnswer.UNCLEAR, score = 0.3f) shouldBe false
    }

    "an unclaimed answer can never be chosen by the ranker" {
        (MIN_PLAUSIBLE_ANSWER_SCORE <= SkillRanker.HIGH_THRESHOLD_3) shouldBe true
    }
})
