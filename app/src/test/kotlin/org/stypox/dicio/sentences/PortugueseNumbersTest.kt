package org.stypox.dicio.sentences

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import org.dicio.numbers.ParserFormatter
import org.dicio.skill.standard.util.MatchHelper
import org.stypox.dicio.sentences.Sentences.Timer
import java.time.Duration
import java.util.Locale

private val PORTUGAL: Locale = Locale.forLanguageTag("pt-PT")
private const val PORTUGUESE = "pt"

/**
 * Whether the linked dicio-numbers supports Portuguese, which the commit pinned in the version
 * catalog does not yet: these tests run only with a local dicio-numbers that does (see
 * `useLocalDicioLibraries` in settings.gradle.kts), and are skipped otherwise.
 */
private val isPortugueseSupported: Boolean = try {
    ParserFormatter(PORTUGAL)
    true
} catch (e: IllegalArgumentException) {
    false
}

private fun durationIn(utterance: String): Duration? =
    ParserFormatter(PORTUGAL).extractDuration(utterance).parseFirst()?.toJavaDuration()

class PortugueseNumbersTest : StringSpec({
    "portuguese durations are extracted".config(enabled = isPortugueseSupported) {
        durationIn("dois minutos") shouldBe Duration.ofMinutes(2)
        durationIn("uma hora e meia") shouldBe Duration.ofMinutes(90)
    }

    "a portuguese timer captures a duration parsed by the numbers library"
        .config(enabled = isPortugueseSupported) {
            val input = "põe um temporizador de dois minutos"
            val helper = MatchHelper(ParserFormatter(PORTUGAL), input)

            val (_, timer) = Timer[PORTUGUESE]!!.score(helper, input)

            timer.shouldBeInstanceOf<Timer.Set>().duration?.toJavaDuration() shouldBe
                    Duration.ofMinutes(2)
        }
})
