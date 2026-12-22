package org.stypox.dicio.sentences

import io.kotest.assertions.throwables.shouldNotThrowAny
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import org.dicio.numbers.ParserFormatter
import org.dicio.skill.standard.util.MatchHelper
import org.stypox.dicio.sentences.Sentences.Timer
import java.time.Duration
import java.util.Locale

// requires a dicio-numbers version with Portuguese support
private val PORTUGAL: Locale = Locale.forLanguageTag("pt-PT")
private const val PORTUGUESE = "pt"

private fun durationIn(utterance: String): Duration? =
    ParserFormatter(PORTUGAL).extractDuration(utterance).parseFirst()?.toJavaDuration()

class PortugueseNumbersTest : StringSpec({
    "a parser formatter exists for european portuguese, as built by the skill context" {
        shouldNotThrowAny { ParserFormatter(PORTUGAL) }
    }

    "portuguese durations are extracted" {
        durationIn("dois minutos") shouldBe Duration.ofMinutes(2)
        durationIn("uma hora e meia") shouldBe Duration.ofMinutes(90)
    }

    "a portuguese timer captures a duration parsed by the numbers library" {
        val input = "põe um temporizador de dois minutos"
        val helper = MatchHelper(ParserFormatter(PORTUGAL), input)

        val (_, timer) = Timer[PORTUGUESE]!!.score(helper, input)

        timer.shouldBeInstanceOf<Timer.Set>().duration?.toJavaDuration() shouldBe
                Duration.ofMinutes(2)
    }
})
