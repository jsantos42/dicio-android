package org.stypox.dicio.skills.messaging

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import org.dicio.skill.standard.util.MatchHelper
import org.stypox.dicio.sentences.Sentences.CurrentTime
import org.stypox.dicio.sentences.Sentences.Messaging
import org.stypox.dicio.sentences.Sentences.Notify
import org.stypox.dicio.sentences.Sentences.Telephone
import org.stypox.dicio.sentences.shouldMatchAs
import org.stypox.dicio.sentences.shouldNotMatch
import org.stypox.dicio.sentences.shouldOutrank
import org.stypox.dicio.sentences.trimmedCapture

private const val ENGLISH = "en"
private const val PORTUGUESE = "pt"

private data class Captured(val who: String?, val what: String?, val app: String?)

// splits the text at the first separator like MessagingSkill.score
private fun captured(language: String, input: String): Captured {
    val data = Messaging[language]
    data.shouldMatchAs<Messaging.Send>(input)
    val send = data!!.scoreWithTextAfterFirstSeparator(MatchHelper(null, input)).second
        .shouldBeInstanceOf<Messaging.Send>()
    return Captured(
        who = send.who.trimmedCapture(),
        what = send.what.trimmedCapture(),
        app = send.app.trimmedCapture(),
    )
}

private fun english(input: String) = captured(ENGLISH, input)
private fun portuguese(input: String) = captured(PORTUGUESE, input)

class MessagingSentencesTest : StringSpec({
    "english message with a text" {
        english("send a message to john saying i am late") shouldBe
                Captured("john", "i am late", null)
    }

    "english text verb with that" {
        english("text mary that dinner is ready") shouldBe
                Captured("mary", "dinner is ready", null)
    }

    "english app before the contact" {
        english("send a whatsapp to john saying hello") shouldBe
                Captured("john", "hello", "whatsapp")
        english("send a whatsapp message to john saying hello") shouldBe
                Captured("john", "hello", "whatsapp")
    }

    "english app after the contact" {
        english("send john a message on telegram saying hello") shouldBe
                Captured("john", "hello", "telegram")
        english("send a message to john on signal saying hello") shouldBe
                Captured("john", "hello", "signal")
    }

    "english without a text" {
        english("message john on signal") shouldBe Captured("john", null, "signal")
        english("send a message to john") shouldBe Captured("john", null, null)
        english("send a whatsapp to john") shouldBe Captured("john", null, "whatsapp")
    }

    "english text can contain separators and app names" {
        english("send a message to john saying i am on the bus") shouldBe
                Captured("john", "i am on the bus", null)
        english("send a message to john saying he keeps saying hi") shouldBe
                Captured("john", "he keeps saying hi", null)
        english("text mary that i saw it on whatsapp") shouldBe
                Captured("mary", "i saw it on whatsapp", null)
        english("text mary that i said that it is fine") shouldBe
                Captured("mary", "i said that it is fine", null)
    }

    "english text keeps a repeated separator after the app" {
        english("send a message to john on telegram saying hi saying bye") shouldBe
                Captured("john", "hi saying bye", "telegram")
        english("send a whatsapp to john saying hi saying bye") shouldBe
                Captured("john", "hi saying bye", "whatsapp")
    }

    "portuguese message with a text" {
        portuguese("envia uma mensagem ao joão a dizer estou atrasado") shouldBe
                Captured("joão", "estou atrasado", null)
        portuguese("envia mensagem ao joão a dizer estou atrasado") shouldBe
                Captured("joão", "estou atrasado", null)
        portuguese("manda mensagem à maria a dizer que o jantar está pronto") shouldBe
                Captured("maria", "o jantar está pronto", null)
    }

    "portuguese app before the contact" {
        portuguese("envia uma mensagem no whatsapp ao joão a dizer olá") shouldBe
                Captured("joão", "olá", "whatsapp")
        portuguese("manda um whatsapp ao joão a dizer olá") shouldBe
                Captured("joão", "olá", "whatsapp")
    }

    "portuguese app after the contact" {
        portuguese("envia mensagem ao joão pelo telegram a dizer olá") shouldBe
                Captured("joão", "olá", "telegram")
    }

    "portuguese sms and other verbs" {
        portuguese("envia sms à maria a dizer chego às oito") shouldBe
                Captured("maria", "chego às oito", null)
        portuguese("escreve ao joão a dizer bom dia") shouldBe
                Captured("joão", "bom dia", null)
        portuguese("diz ao joão que chego tarde") shouldBe
                Captured("joão", "chego tarde", null)
    }

    "portuguese without a text" {
        portuguese("envia mensagem ao joão") shouldBe Captured("joão", null, null)
        portuguese("manda um whatsapp à maria") shouldBe Captured("maria", null, "whatsapp")
        portuguese("envia mensagem ao joão pelo signal") shouldBe Captured("joão", null, "signal")
    }

    "portuguese brazilian variants" {
        portuguese("manda mensagem para o joão dizendo estou chegando") shouldBe
                Captured("joão", "estou chegando", null)
        portuguese("manda uma mensagem pro joão falando oi") shouldBe
                Captured("joão", "oi", null)
    }

    "portuguese contractions leave a clean name" {
        portuguese("envia mensagem para o pedro silva a dizer olá").who shouldBe "pedro silva"
        portuguese("envia mensagem à mãe a dizer olá").who shouldBe "mãe"
        portuguese("envia mensagem aos avós a dizer olá").who shouldBe "avós"
    }

    "portuguese text can contain separators and app names" {
        portuguese("envia mensagem ao joão a dizer vi isso no whatsapp") shouldBe
                Captured("joão", "vi isso no whatsapp", null)
        portuguese("envia mensagem ao joão dizendo vi isso no whatsapp") shouldBe
                Captured("joão", "vi isso no whatsapp", null)
        portuguese("envia mensagem ao joão a dizer ele está sempre a dizer olá") shouldBe
                Captured("joão", "ele está sempre a dizer olá", null)
        portuguese("diz ao joão que o pedro diz que sim") shouldBe
                Captured("joão", "o pedro diz que sim", null)
        portuguese("envia mensagem ao joão pelo telegram dizendo ok dizendo adeus") shouldBe
                Captured("joão", "ok dizendo adeus", "telegram")
    }

    "portuguese text containing a longer separator keeps the first contact" {
        portuguese("envia mensagem ao joão a dizer olá, o pedro está a dizer que vem") shouldBe
                Captured("joão", "olá, o pedro está a dizer que vem", null)
    }

    "english text containing a longer separator keeps the first contact" {
        english("text mary that i will call and tell her that it is late") shouldBe
                Captured("mary", "i will call and tell her that it is late", null)
    }

    "english saying that is a single separator" {
        english("send a message to john saying that i am late") shouldBe
                Captured("john", "i am late", null)
    }

    "separators are compared ignoring case like the matcher" {
        portuguese("manda mensagem ao joão Dizendo oi dizendo tchau") shouldBe
                Captured("joão", "oi dizendo tchau", null)
    }

    "portuguese whatsapp message names the app" {
        val captured = portuguese("manda uma mensagem de whatsapp ao joão a dizer olá")

        Captured(captured.who, captured.what, null) shouldBe Captured("joão", "olá", null)
        resolveChannel(captured.app, MessagingChannel.SMS) shouldBe
                ChannelResolution.Resolved(MessagingChannel.WHATSAPP)
    }

    "english whatsapp message names the app" {
        val captured = english("send a whatsapp message to john saying hello")

        resolveChannel(captured.app, MessagingChannel.SMS) shouldBe
                ChannelResolution.Resolved(MessagingChannel.WHATSAPP)
    }

    "telephone and notify utterances stay with their skills" {
        Telephone[PORTUGUESE].shouldOutrank(Messaging[PORTUGUESE], "liga ao joão")
        Messaging[PORTUGUESE].shouldNotMatch("liga ao joão")
        Messaging[PORTUGUESE].shouldNotMatch("lê as notificações")
        Messaging[PORTUGUESE].shouldNotMatch("diz-me as horas")
        Messaging[ENGLISH].shouldNotMatch("call john")
        Messaging[ENGLISH].shouldNotMatch("read my notifications")
    }

    "messaging utterances stay with messaging" {
        Messaging[PORTUGUESE].shouldOutrank(Telephone[PORTUGUESE], "envia mensagem ao joão")
        Messaging[PORTUGUESE].shouldOutrank(Notify[PORTUGUESE], "diz ao joão que chego tarde")
        Messaging[PORTUGUESE].shouldOutrank(CurrentTime[PORTUGUESE], "diz ao joão que chego tarde")
        Messaging[ENGLISH].shouldOutrank(Telephone[ENGLISH], "send a message to john")
        Telephone[PORTUGUESE].shouldNotMatch("envia mensagem ao joão a dizer olá")
    }
})
