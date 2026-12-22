package org.stypox.dicio.sentences

import io.kotest.assertions.withClue
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.floats.shouldBeGreaterThan
import io.kotest.matchers.floats.shouldBeLessThan
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import org.dicio.skill.skill.Specificity
import org.dicio.skill.standard.StandardRecognizerData
import org.dicio.skill.standard.StandardScore
import org.dicio.skill.standard.util.MatchHelper
import org.stypox.dicio.sentences.Sentences.Calculator
import org.stypox.dicio.sentences.Sentences.CalculatorOperators
import org.stypox.dicio.sentences.Sentences.CurrentTime
import org.stypox.dicio.sentences.Sentences.Flashlight
import org.stypox.dicio.sentences.Sentences.Joke
import org.stypox.dicio.sentences.Sentences.Listening
import org.stypox.dicio.sentences.Sentences.Lyrics
import org.stypox.dicio.sentences.Sentences.Media
import org.stypox.dicio.sentences.Sentences.Navigation
import org.stypox.dicio.sentences.Sentences.Notify
import org.stypox.dicio.sentences.Sentences.Open
import org.stypox.dicio.sentences.Sentences.Search
import org.stypox.dicio.sentences.Sentences.Telephone
import org.stypox.dicio.sentences.Sentences.Timer
import org.stypox.dicio.sentences.Sentences.Translation
import org.stypox.dicio.sentences.Sentences.UtilYesNo
import org.stypox.dicio.sentences.Sentences.Weather

private const val PORTUGUESE = "pt"

// mirror the thresholds SkillRanker uses to accept a skill without falling back
private const val HIGH_SPECIFICITY_THRESHOLD = 0.85f
private const val OTHER_SPECIFICITY_THRESHOLD = 0.90f

private fun <T> StandardRecognizerData<T>?.bestMatch(input: String): Pair<StandardScore, T> {
    val data = this.shouldNotBeNull()
    // no ParserFormatter: dicio-numbers has no Portuguese support yet
    return data.score(MatchHelper(null, input), input)
}

private fun <T> StandardRecognizerData<T>?.shouldMatch(input: String): T {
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

private inline fun <reified R : Any> StandardRecognizerData<*>?.shouldMatchAs(input: String): R =
    shouldMatch(input).shouldBeInstanceOf<R>()

// the matcher keeps the whitespace around captures, the skills trim it
private fun String?.trimmedCapture() = this?.trim()

private fun <T> StandardRecognizerData<T>?.shouldNotMatch(input: String) {
    val (score, result) = bestMatch(input)
    withClue("score of \"$input\" for unrelated result $result") {
        score.scoreIn01Range() shouldBeLessThan HIGH_SPECIFICITY_THRESHOLD
    }
}

class PortugueseSentencesTest : StringSpec({
    "portuguese is a supported sentences language" {
        Sentences.languages shouldContain PORTUGUESE
    }

    "every skill has portuguese sentences" {
        listOf(
            CurrentTime[PORTUGUESE], Calculator[PORTUGUESE], CalculatorOperators[PORTUGUESE],
            Lyrics[PORTUGUESE], Navigation[PORTUGUESE], Media[PORTUGUESE], Joke[PORTUGUESE],
            Open[PORTUGUESE], Listening[PORTUGUESE], Notify[PORTUGUESE],
            Flashlight[PORTUGUESE], Search[PORTUGUESE], Telephone[PORTUGUESE],
            Timer[PORTUGUESE], UtilYesNo[PORTUGUESE], Weather[PORTUGUESE],
            Translation[PORTUGUESE],
        ).forEachIndexed { index, data ->
            withClue("sentences at index $index") { data.shouldNotBeNull() }
        }
    }

    "telephone captures the contact without the preposition and article" {
        val telephone = Telephone[PORTUGUESE]
        fun whoOf(input: String) = telephone.shouldMatchAs<Telephone.Dial>(input).who.trimmedCapture()
        whoOf("liga ao joão") shouldBe "joão"
        whoOf("liga à maria") shouldBe "maria"
        whoOf("telefona para o pedro silva") shouldBe "pedro silva"
        whoOf("liga para o joão") shouldBe "joão"
        whoOf("liga joão") shouldBe "joão"
        whoOf("ligar para joão") shouldBe "joão"
        whoOf("ligue à mãe") shouldBe "mãe"
    }

    "timer set captures the name" {
        val set = Timer[PORTUGUESE].shouldMatchAs<Timer.Set>("põe um temporizador chamado massa")
        set.name.trimmedCapture() shouldBe "massa"
        set.duration shouldBe null
    }

    "timer set is recognized with a duration" {
        Timer[PORTUGUESE].bestMatch("põe um temporizador de dois minutos").second
            .shouldBeInstanceOf<Timer.Set>()
        Timer[PORTUGUESE].bestMatch("alarme para daqui a cinco minutos").second
            .shouldBeInstanceOf<Timer.Set>()
    }

    "timer cancel and query" {
        val timer = Timer[PORTUGUESE]
        timer.shouldMatch("cancela o temporizador") shouldBe Timer.Cancel(name = null)
        timer.shouldMatchAs<Timer.Cancel>("cancela o temporizador da massa")
            .name.trimmedCapture() shouldBe "massa"
        timer.shouldMatch("quanto tempo falta no temporizador") shouldBe Timer.Query(name = null)
        timer.shouldMatchAs<Timer.Query>("quanto tempo falta no temporizador do bolo")
            .name.trimmedCapture() shouldBe "bolo"
    }

    "weather with and without a place" {
        val weather = Weather[PORTUGUESE]
        fun whereOf(input: String) = weather.shouldMatchAs<Weather.Current>(input).where.trimmedCapture()
        whereOf("como está o tempo em lisboa") shouldBe "lisboa"
        whereOf("como está o tempo no porto") shouldBe "porto"
        whereOf("que tempo faz em coimbra") shouldBe "coimbra"
        whereOf("como está o tempo") shouldBe null
        whereOf("está a chover") shouldBe null
    }

    "current time" {
        val currentTime = CurrentTime[PORTUGUESE]
        currentTime.shouldMatch("que horas são") shouldBe CurrentTime.Query
        currentTime.shouldMatch("diz-me as horas") shouldBe CurrentTime.Query
        currentTime.shouldMatch("podes dizer-me que horas são") shouldBe CurrentTime.Query
    }

    "open app" {
        val open = Open[PORTUGUESE]
        fun whatOf(input: String) = open.shouldMatchAs<Open.Query>(input).what.trimmedCapture()
        whatOf("abre o whatsapp") shouldBe "whatsapp"
        whatOf("abrir newpipe") shouldBe "newpipe"
        whatOf("abre a aplicação do spotify") shouldBe "spotify"
    }

    "search" {
        val search = Search[PORTUGUESE]
        fun whatOf(input: String) = search.shouldMatchAs<Search.Query>(input).what.trimmedCapture()
        whatOf("pesquisa por receitas de bacalhau") shouldBe "receitas de bacalhau"
        whatOf("pesquisar como alimentar um gato") shouldBe "como alimentar um gato"
        whatOf("procura gatos na internet") shouldBe "gatos"
    }

    "navigation" {
        val navigation = Navigation[PORTUGUESE]
        fun whereOf(input: String) =
            navigation.shouldMatchAs<Navigation.Query>(input).where.trimmedCapture()
        whereOf("leva-me a lisboa") shouldBe "lisboa"
        whereOf("leva-me até ao porto") shouldBe "porto"
        whereOf("navegue ao aeroporto de faro") shouldBe "aeroporto de faro"
        whereOf("como chego à estação de santa apolónia") shouldBe "estação de santa apolónia"
        whereOf("onde fica o castelo de são jorge") shouldBe "castelo de são jorge"
    }

    "media play, pause, previous and next" {
        val media = Media[PORTUGUESE]
        media.shouldMatch("toca a música") shouldBe Media.Play
        media.shouldMatch("retoma a reprodução") shouldBe Media.Play
        media.shouldMatch("pausa a música") shouldBe Media.Pause
        media.shouldMatch("põe a música em pausa") shouldBe Media.Pause
        media.shouldMatch("música anterior") shouldBe Media.Previous
        media.shouldMatch("volta à música anterior") shouldBe Media.Previous
        media.shouldMatch("próxima música") shouldBe Media.Next
        media.shouldMatch("passa à música seguinte") shouldBe Media.Next
        media.shouldMatch("salta esta música") shouldBe Media.Next
    }

    "translation with source and target" {
        val translation = Translation[PORTUGUESE]
        translation.shouldMatchAs<Translation.Translate>("traduz olá para inglês").also {
            it.query.trimmedCapture() shouldBe "olá"
            it.source shouldBe null
            it.target.trimmedCapture() shouldBe "inglês"
        }
        translation.shouldMatchAs<Translation.Translate>("traduzir hola do espanhol para o inglês")
            .also {
                it.query.trimmedCapture() shouldBe "hola"
                it.source.trimmedCapture() shouldBe "espanhol"
                it.target.trimmedCapture() shouldBe "inglês"
            }
        translation.shouldMatchAs<Translation.Translate>("como se diz bom dia em francês").also {
            it.query.trimmedCapture() shouldBe "bom dia"
            it.source shouldBe null
            it.target.trimmedCapture() shouldBe "francês"
        }
    }

    "flashlight on and off" {
        val flashlight = Flashlight[PORTUGUESE]
        flashlight.shouldMatch("acende a lanterna") shouldBe Flashlight.TurnOn
        flashlight.shouldMatch("liga a lanterna") shouldBe Flashlight.TurnOn
        flashlight.shouldMatch("apaga a lanterna") shouldBe Flashlight.TurnOff
        flashlight.shouldMatch("desliga a lanterna") shouldBe Flashlight.TurnOff
    }

    "joke" {
        val joke = Joke[PORTUGUESE]
        joke.shouldMatch("conta-me uma piada") shouldBe Joke.Command
        joke.shouldMatch("conte-me uma piada") shouldBe Joke.Command
        joke.shouldMatch("sabes alguma anedota") shouldBe Joke.Command
        joke.shouldMatch("faz-me rir") shouldBe Joke.Command
    }

    "notifications" {
        val notify = Notify[PORTUGUESE]
        notify.shouldMatch("lê as notificações") shouldBe Notify.Notifications
        notify.shouldMatch("lê-me as minhas notificações") shouldBe Notify.Notifications
        notify.shouldMatch("quais são as minhas notificações") shouldBe Notify.Notifications
    }

    "listening" {
        val listening = Listening[PORTUGUESE]
        listening.shouldMatch("para de ouvir") shouldBe Listening.Stop
        listening.shouldMatch("parar de escutar") shouldBe Listening.Stop
        listening.shouldMatch("desliga o microfone") shouldBe Listening.Stop
        listening.shouldMatch("começa a ouvir") shouldBe Listening.Start
        listening.shouldMatch("liga o microfone") shouldBe Listening.Start
    }

    "lyrics" {
        val lyrics = Lyrics[PORTUGUESE]
        fun songOf(input: String) = lyrics.shouldMatchAs<Lyrics.Query>(input).song.trimmedCapture()
        songOf("mostra a letra de bohemian rhapsody") shouldBe "bohemian rhapsody"
        songOf("letra da música grândola vila morena") shouldBe "grândola vila morena"
        songOf("qual é a música que diz eu prefiro ser") shouldBe "eu prefiro ser"
    }

    "calculator" {
        val calculator = Calculator[PORTUGUESE]
        fun calculationOf(input: String) =
            calculator.shouldMatchAs<Calculator.Calculate>(input).calculation.trimmedCapture()
        calculationOf("quanto é cinco vezes quatro") shouldBe "cinco vezes quatro"
        calculationOf("calcula dois mais dois") shouldBe "dois mais dois"
    }

    "calculator operators" {
        val operators = CalculatorOperators[PORTUGUESE]
        operators.shouldMatch("mais") shouldBe CalculatorOperators.Addition
        operators.shouldMatch("menos") shouldBe CalculatorOperators.Subtraction
        operators.shouldMatch("vezes") shouldBe CalculatorOperators.Multiplication
        operators.shouldMatch("a dividir por") shouldBe CalculatorOperators.Division
        operators.shouldMatch("elevado a") shouldBe CalculatorOperators.Power
        operators.shouldMatch("raiz quadrada de") shouldBe CalculatorOperators.SquareRoot
    }

    "yes and no" {
        val yesNo = UtilYesNo[PORTUGUESE]
        yesNo.shouldMatch("sim") shouldBe UtilYesNo.Yes
        yesNo.shouldMatch("claro") shouldBe UtilYesNo.Yes
        yesNo.shouldMatch("pode ser") shouldBe UtilYesNo.Yes
        yesNo.shouldMatch("isso") shouldBe UtilYesNo.Yes
        yesNo.shouldMatch("não") shouldBe UtilYesNo.No
        yesNo.shouldMatch("não obrigado") shouldBe UtilYesNo.No
        yesNo.shouldMatch("nem pensar") shouldBe UtilYesNo.No
        yesNo.shouldMatch("cancela") shouldBe UtilYesNo.No
    }

    "matching ignores missing accents in typed input" {
        CurrentTime[PORTUGUESE].shouldMatch("que horas sao") shouldBe CurrentTime.Query
        Media[PORTUGUESE].shouldMatch("proxima musica") shouldBe Media.Next
    }

    "utterances for one skill do not match unrelated skills" {
        Weather[PORTUGUESE].shouldNotMatch("que horas são")
        Timer[PORTUGUESE].shouldNotMatch("como está o tempo em lisboa")
        Flashlight[PORTUGUESE].shouldNotMatch("liga ao joão")
        Joke[PORTUGUESE].shouldNotMatch("abre o whatsapp")
        Notify[PORTUGUESE].shouldNotMatch("toca a música")
    }
})
