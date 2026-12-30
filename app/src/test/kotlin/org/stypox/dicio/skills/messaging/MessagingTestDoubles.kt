package org.stypox.dicio.skills.messaging

import android.content.Context
import org.dicio.numbers.ParserFormatter
import org.dicio.skill.context.SkillContext
import org.dicio.skill.context.SpeechOutputDevice
import org.dicio.skill.skill.SkillOutput
import org.dicio.skill.standard.util.MatchHelper
import org.stypox.dicio.mocked
import org.stypox.dicio.sentences.Sentences.UtilYesNo
import java.util.Locale

/**
 * A context that only provides what scoring user answers needs, like SkillEvaluator does.
 */
class AnswerSkillContext(override val sentencesLanguage: String) : SkillContext {
    override val android: Context get() = mocked()
    override val locale: Locale get() = mocked()
    override val parserFormatter: ParserFormatter? = null
    override val speechOutputDevice: SpeechOutputDevice get() = mocked()
    override val previousOutput: SkillOutput get() = mocked()
    override var standardMatchHelper: MatchHelper? = null
}

class RecordingSender(private val result: SendResult = SendResult.SMS_SENDING) {
    val sentMessages = mutableListOf<OutgoingMessage>()

    fun send(message: OutgoingMessage): SendResult {
        sentMessages.add(message)
        return result
    }
}

class FakeDevice(
    var isLocked: Boolean = false,
    var elapsedMillis: Long = 0L,
)

fun dispatcherFor(
    language: String,
    sender: RecordingSender = RecordingSender(),
    device: FakeDevice = FakeDevice(),
    allowSmsWhenLocked: Boolean = false,
) = MessageDispatcher(
    yesNoData = UtilYesNo[language]!!,
    sendMessage = sender::send,
    isDeviceLocked = { device.isLocked },
    allowSmsWhenLocked = allowSmsWhenLocked,
    clock = { device.elapsedMillis },
)

fun smsTo(contactName: String, text: String) =
    OutgoingMessage(contactName, "912 345 678", MessagingChannel.SMS, text)
