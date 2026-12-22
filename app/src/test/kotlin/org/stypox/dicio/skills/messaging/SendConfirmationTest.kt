package org.stypox.dicio.skills.messaging

import io.kotest.assertions.withClue
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import org.dicio.skill.skill.InteractionPlan
import org.dicio.skill.skill.SkillOutput
import org.dicio.skill.skill.Specificity
import org.dicio.skill.standard.util.MatchHelper
import org.stypox.dicio.MockSkill
import org.stypox.dicio.eval.SkillRanker

private const val ENGLISH = "en"
private const val PORTUGUESE = "pt"

private enum class Expected { SEND, CANCEL, REASK }

/**
 * Feeds [answer] to the skills that [output] leaves for the next user input, through the real
 * ranker like SkillEvaluator does, and returns the output of the chosen skill.
 */
private suspend fun answerTo(output: SkillOutput, language: String, answer: String): SkillOutput {
    val ctx = AnswerSkillContext(language)
    val ranker = SkillRanker(listOf(), MockSkill(Specificity.LOW, 0.0f))
    val plan = output.getInteractionPlan(ctx)
        .shouldBeInstanceOf<InteractionPlan.ReplaceSubInteraction>()
    ranker.addBatchToTop(plan.nextSkills)

    ctx.standardMatchHelper = MatchHelper(null, answer)
    val chosen = ranker.getBest(ctx, answer).shouldNotBeNull()
    return chosen.generateOutput(ctx)
}

private suspend fun outcomeOf(language: String, answer: String): Expected {
    val sender = RecordingSender()
    val confirm = dispatcherFor(language, sender).confirm(smsTo("João", "olá"))

    val output = answerTo(confirm, language, answer)

    return when (output) {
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
    "obrigado" to Expected.REASK,
    "obrigada" to Expected.REASK,
    "por favor" to Expected.REASK,
    "talvez" to Expected.REASK,
    "que horas são" to Expected.REASK,
)

private val ENGLISH_ANSWERS = listOf(
    "yes" to Expected.SEND,
    "go for it" to Expected.SEND,
    "certainly" to Expected.SEND,
    "no" to Expected.CANCEL,
    "do not go for it" to Expected.CANCEL,
    "don't" to Expected.CANCEL,
    "not now" to Expected.CANCEL,
    "stop" to Expected.CANCEL,
    "maybe" to Expected.REASK,
    "what time is it" to Expected.REASK,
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

    "the confirmation stays pending after an unclear answer" {
        val sender = RecordingSender()
        val confirm = dispatcherFor(PORTUGUESE, sender).confirm(smsTo("João", "olá"))

        val reask = answerTo(confirm, PORTUGUESE, "talvez")
        answerTo(reask, PORTUGUESE, "sim").shouldBeInstanceOf<MessagingOutput.Delivered>()

        sender.sentMessages shouldContainExactly listOf(smsTo("João", "olá"))
    }

    "too many unclear answers cancel the message" {
        val sender = RecordingSender()
        var output: SkillOutput = dispatcherFor(ENGLISH, sender).confirm(smsTo("John", "hi"))

        repeat(MAX_UNCLEAR_CONFIRMATION_ANSWERS) {
            output = answerTo(output, ENGLISH, "maybe")
            output.shouldBeInstanceOf<MessagingOutput.Confirm>()
        }

        answerTo(output, ENGLISH, "maybe") shouldBe MessagingOutput.Cancelled
        sender.sentMessages.shouldBeEmpty()
    }

    "a confirmation answered after the timeout expires" {
        val sender = RecordingSender()
        val device = FakeDevice(elapsedMillis = 1_000L)
        val confirm = dispatcherFor(ENGLISH, sender, device).confirm(smsTo("John", "hi"))

        device.elapsedMillis += CONFIRMATION_TIMEOUT_MILLIS + 1
        answerTo(confirm, ENGLISH, "yes") shouldBe MessagingOutput.Expired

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
