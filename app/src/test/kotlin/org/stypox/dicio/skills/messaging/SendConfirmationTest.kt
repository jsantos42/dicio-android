package org.stypox.dicio.skills.messaging

import io.kotest.assertions.withClue
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.kotest.matchers.types.shouldBeInstanceOf
import org.dicio.skill.skill.InteractionPlan
import org.dicio.skill.skill.SkillOutput
import org.dicio.skill.skill.Specificity
import org.dicio.skill.standard.util.MatchHelper
import org.stypox.dicio.MockSkill
import org.stypox.dicio.eval.SkillRanker
import org.stypox.dicio.eval.SkillWithResult
import org.stypox.dicio.sentences.Sentences.CurrentTime
import org.stypox.dicio.skills.current_time.CurrentTimeInfo
import org.stypox.dicio.skills.current_time.CurrentTimeSkill

private const val ENGLISH = "en"
private const val PORTUGUESE = "pt"

private enum class Expected { SEND, CANCEL, REASK, NOT_CLAIMED }

/**
 * Ranks [answer] like SkillEvaluator does, through the real ranker, among the skills that [output]
 * leaves for the next user input on top of a default batch holding the current time skill.
 *
 * @return the chosen skill with its result, or null if no skill took the answer
 */
private fun rankAnswerTo(
    output: SkillOutput,
    ctx: AnswerSkillContext,
    answer: String,
): SkillWithResult<*>? {
    val timeSkill = CurrentTimeSkill(CurrentTimeInfo, CurrentTime[ctx.sentencesLanguage]!!)
    val ranker = SkillRanker(listOf(timeSkill), MockSkill(Specificity.LOW, 0.0f))
    val plan = output.getInteractionPlan(ctx)
        .shouldBeInstanceOf<InteractionPlan.ReplaceSubInteraction>()
    ranker.addBatchToTop(plan.nextSkills)

    ctx.standardMatchHelper = MatchHelper(null, answer)
    return ranker.getBest(ctx, answer)
}

/**
 * Feeds [answer] to the send confirmation in [output], which must claim it, and returns the
 * output of the confirmation.
 */
private suspend fun answerTo(output: SkillOutput, language: String, answer: String): SkillOutput {
    val ctx = AnswerSkillContext(language)
    val chosen = rankAnswerTo(output, ctx, answer).shouldNotBeNull()
    chosen.skill.shouldBeInstanceOf<SendConfirmationSkill>()
    return chosen.generateOutput(ctx)
}

private suspend fun outcomeOf(language: String, answer: String): Expected {
    val sender = RecordingSender()
    val confirm = dispatcherFor(language, sender).confirm(smsTo("João", "olá"))
    val ctx = AnswerSkillContext(language)

    val chosen = rankAnswerTo(confirm, ctx, answer)
    if (chosen?.skill !is SendConfirmationSkill) {
        return Expected.NOT_CLAIMED.also { sender.sentMessages.shouldBeEmpty() }
    }

    return when (val output = chosen.generateOutput(ctx)) {
        is MessagingOutput.Delivered -> Expected.SEND.also { sender.sentMessages.size shouldBe 1 }
        MessagingOutput.Cancelled -> Expected.CANCEL.also { sender.sentMessages.shouldBeEmpty() }
        is MessagingOutput.Confirm -> Expected.REASK.also { sender.sentMessages.shouldBeEmpty() }
        else -> throw AssertionError("Unexpected output $output")
    }
}

private val PORTUGUESE_ANSWERS = listOf(
    "sim" to Expected.SEND,
    "envia" to Expected.SEND,
    "manda" to Expected.SEND,
    "confirmo" to Expected.SEND,
    "pode enviar" to Expected.SEND,
    "está bem" to Expected.SEND,
    "ok" to Expected.SEND,
    "sim por favor" to Expected.SEND,
    "Sim" to Expected.SEND,
    "sim envia" to Expected.SEND,
    "sim manda" to Expected.SEND,
    "sim pode enviar" to Expected.SEND,
    "sim podes enviar" to Expected.SEND,
    "ok envia" to Expected.SEND,
    "ok manda" to Expected.SEND,
    "envia lá" to Expected.SEND,
    "manda lá" to Expected.SEND,
    "pode ser" to Expected.SEND,
    "isso mesmo" to Expected.SEND,
    "não" to Expected.CANCEL,
    "não está bem" to Expected.CANCEL,
    "não pode ser" to Expected.CANCEL,
    "agora não" to Expected.CANCEL,
    "não envies" to Expected.CANCEL,
    "nao mandes" to Expected.CANCEL,
    "nem pensar" to Expected.CANCEL,
    "cancela" to Expected.CANCEL,
    "está mal" to Expected.CANCEL,
    "sim, não" to Expected.CANCEL,
    "não obrigado" to Expected.CANCEL,
    "obrigado" to Expected.REASK,
    "obrigada" to Expected.REASK,
    "por favor" to Expected.REASK,
    "talvez" to Expected.NOT_CLAIMED,
    "que horas são" to Expected.NOT_CLAIMED,
    "liga ao pedro" to Expected.NOT_CLAIMED,
)

private val ENGLISH_ANSWERS = listOf(
    "yes" to Expected.SEND,
    "go for it" to Expected.SEND,
    "certainly" to Expected.SEND,
    "yes please" to Expected.SEND,
    "yes send it" to Expected.SEND,
    "send it" to Expected.SEND,
    "ok" to Expected.SEND,
    "okay" to Expected.SEND,
    "sure" to Expected.SEND,
    "yeah" to Expected.SEND,
    "yep" to Expected.SEND,
    "go ahead" to Expected.SEND,
    "no" to Expected.CANCEL,
    "do not go for it" to Expected.CANCEL,
    "don't" to Expected.CANCEL,
    "don't send it" to Expected.CANCEL,
    "do not send it" to Expected.CANCEL,
    "not now" to Expected.CANCEL,
    "no thanks" to Expected.CANCEL,
    "stop" to Expected.CANCEL,
    "maybe" to Expected.NOT_CLAIMED,
    "what time is it" to Expected.NOT_CLAIMED,
)

// polite words alone are not a "yes", whatever else happens to them
private val NON_YES_ANSWERS = listOf(
    PORTUGUESE to "obrigado",
    PORTUGUESE to "por favor",
    ENGLISH to "thanks",
    ENGLISH to "please",
)

class SendConfirmationTest : StringSpec({
    "portuguese answers to the send confirmation" {
        PORTUGUESE_ANSWERS.forEach { (answer, expected) ->
            withClue("answer \"$answer\"") { outcomeOf(PORTUGUESE, answer) shouldBe expected }
        }
    }

    "english answers to the send confirmation" {
        ENGLISH_ANSWERS.forEach { (answer, expected) ->
            withClue("answer \"$answer\"") { outcomeOf(ENGLISH, answer) shouldBe expected }
        }
    }

    "polite words alone never send" {
        NON_YES_ANSWERS.forEach { (language, answer) ->
            withClue("answer \"$answer\"") { outcomeOf(language, answer) shouldNotBe Expected.SEND }
        }
    }

    "an unrelated command after the confirmation is handled by its own skill" {
        listOf(PORTUGUESE to "que horas são", ENGLISH to "what time is it").forEach { (language, command) ->
            val confirm = dispatcherFor(language).confirm(smsTo("João", "olá"))

            val chosen = rankAnswerTo(confirm, AnswerSkillContext(language), command)

            withClue("command \"$command\"") {
                chosen.shouldNotBeNull().skill.shouldBeInstanceOf<CurrentTimeSkill>()
            }
        }
    }

    "the confirmation stays pending after an unclear answer" {
        val sender = RecordingSender()
        val confirm = dispatcherFor(PORTUGUESE, sender).confirm(smsTo("João", "olá"))

        val reask = answerTo(confirm, PORTUGUESE, "obrigado")
        answerTo(reask, PORTUGUESE, "sim").shouldBeInstanceOf<MessagingOutput.Delivered>()

        sender.sentMessages shouldContainExactly listOf(smsTo("João", "olá"))
    }

    "too many unclear answers cancel the message" {
        val sender = RecordingSender()
        var output: SkillOutput = dispatcherFor(PORTUGUESE, sender).confirm(smsTo("João", "olá"))

        repeat(MAX_UNCLEAR_CONFIRMATION_ANSWERS) {
            output = answerTo(output, PORTUGUESE, "por favor")
            output.shouldBeInstanceOf<MessagingOutput.Confirm>()
        }

        answerTo(output, PORTUGUESE, "por favor") shouldBe MessagingOutput.Cancelled
        sender.sentMessages.shouldBeEmpty()
    }

    "after the timeout the confirmation claims no answer" {
        val sender = RecordingSender()
        val device = FakeDevice(elapsedMillis = 1_000L)
        val confirm = dispatcherFor(ENGLISH, sender, device).confirm(smsTo("John", "hi"))

        device.elapsedMillis += CONFIRMATION_TIMEOUT_MILLIS + 1

        listOf("yes", "no").forEach { answer ->
            rankAnswerTo(confirm, AnswerSkillContext(ENGLISH), answer).shouldBeNull()
        }
        sender.sentMessages.shouldBeEmpty()
    }

    "a send confirmed just before the timeout and handled after it expires" {
        val sender = RecordingSender()
        val device = FakeDevice(elapsedMillis = 1_000L)
        val dispatcher = dispatcherFor(ENGLISH, sender, device)
        val pending = PendingMessage(smsTo("John", "hi"), askedAtMillis = device.elapsedMillis)

        device.elapsedMillis += CONFIRMATION_TIMEOUT_MILLIS + 1

        dispatcher.onAnswer(pending, ConfirmationAnswer.SEND) shouldBe MessagingOutput.Expired
        sender.sentMessages.shouldBeEmpty()
    }

    "a confirmation answered after locking the phone is refused" {
        val sender = RecordingSender()
        val device = FakeDevice()
        val confirm = dispatcherFor(ENGLISH, sender, device).confirm(smsTo("John", "hi"))

        device.isLocked = true
        answerTo(confirm, ENGLISH, "yes") shouldBe MessagingOutput.UnlockFirst(MessagingChannel.SMS)

        sender.sentMessages.shouldBeEmpty()
    }

    "sms can be confirmed on a locked phone when the user allows it" {
        val sender = RecordingSender()
        val device = FakeDevice(isLocked = true)
        val dispatcher = dispatcherFor(ENGLISH, sender, device, allowSmsWhenLocked = true)

        answerTo(dispatcher.confirm(smsTo("John", "hi")), ENGLISH, "yes")
            .shouldBeInstanceOf<MessagingOutput.Delivered>()

        sender.sentMessages shouldContainExactly listOf(smsTo("John", "hi"))
    }
})
