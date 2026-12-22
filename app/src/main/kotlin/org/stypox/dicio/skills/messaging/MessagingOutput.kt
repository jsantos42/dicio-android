package org.stypox.dicio.skills.messaging

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.dicio.skill.context.SkillContext
import org.dicio.skill.skill.InteractionPlan
import org.dicio.skill.skill.SkillOutput
import org.dicio.skill.standard.StandardRecognizerData
import org.stypox.dicio.R
import org.stypox.dicio.io.graphical.Body
import org.stypox.dicio.io.graphical.Headline
import org.stypox.dicio.io.graphical.HeadlineSpeechSkillOutput
import org.stypox.dicio.sentences.Sentences
import org.stypox.dicio.util.RecognizeEverythingSkill
import org.stypox.dicio.util.RecognizeYesNoSkill
import org.stypox.dicio.util.getString

sealed interface MessagingOutput : SkillOutput {
    data class UnknownApp(
        private val spokenApp: String,
    ) : MessagingOutput, HeadlineSpeechSkillOutput {
        override fun getSpeechOutput(ctx: SkillContext): String =
            ctx.getString(R.string.skill_messaging_unknown_app, spokenApp)
    }

    data class UnlockFirst(
        private val channel: MessagingChannel,
    ) : MessagingOutput, HeadlineSpeechSkillOutput {
        override fun getSpeechOutput(ctx: SkillContext): String =
            ctx.getString(R.string.skill_messaging_unlock_first, channel.displayName)
    }

    data class NoCountryCode(
        private val contactName: String,
        private val channel: MessagingChannel,
    ) : MessagingOutput, HeadlineSpeechSkillOutput {
        override fun getSpeechOutput(ctx: SkillContext): String = ctx.getString(
            R.string.skill_messaging_no_country_code, contactName, ctx.viaChannel(channel)
        )
    }

    /**
     * Asks for the text of the message and takes the whole answer as the text.
     */
    class AskForText(
        private val onText: (String) -> SkillOutput,
    ) : MessagingOutput, HeadlineSpeechSkillOutput {
        override fun getSpeechOutput(ctx: SkillContext): String =
            ctx.getString(R.string.skill_messaging_ask_text)

        fun withText(spokenText: String): SkillOutput {
            val text = spokenText.trim()
            return if (text.isEmpty()) Cancelled else onText(text)
        }

        override fun getInteractionPlan(ctx: SkillContext): InteractionPlan {
            val textSkill = object : RecognizeEverythingSkill(MessagingInfo) {
                override suspend fun generateOutput(
                    ctx: SkillContext,
                    inputData: String
                ): SkillOutput = withText(inputData)
            }

            return InteractionPlan.ReplaceSubInteraction(
                reopenMicrophone = true,
                nextSkills = listOf(textSkill),
            )
        }
    }

    class Confirm(
        private val message: OutgoingMessage,
        private val yesNoData: StandardRecognizerData<Sentences.UtilYesNo>,
        private val messageSender: MessageSender,
    ) : MessagingOutput {
        override fun getSpeechOutput(ctx: SkillContext): String = ctx.getString(
            R.string.skill_messaging_confirm,
            message.contactName,
            ctx.viaChannel(message.channel),
            message.text,
        )

        override fun getInteractionPlan(ctx: SkillContext): InteractionPlan {
            val confirmYesNoSkill = object : RecognizeYesNoSkill(MessagingInfo, yesNoData) {
                override suspend fun generateOutput(
                    ctx: SkillContext,
                    inputData: Boolean
                ): SkillOutput = if (inputData) {
                    Delivered(message, messageSender.send(ctx.android, message))
                } else {
                    Cancelled
                }
            }

            return InteractionPlan.ReplaceSubInteraction(
                reopenMicrophone = true,
                nextSkills = listOf(confirmYesNoSkill),
            )
        }

        @Composable
        override fun GraphicalOutput(ctx: SkillContext) {
            Column {
                Headline(
                    text = ctx.getString(
                        R.string.skill_messaging_confirm_title,
                        message.contactName,
                        ctx.viaChannel(message.channel),
                    )
                )
                Spacer(modifier = Modifier.height(4.dp))
                Body(text = message.text)
            }
        }
    }

    data object Cancelled : MessagingOutput, HeadlineSpeechSkillOutput {
        override fun getSpeechOutput(ctx: SkillContext): String =
            ctx.getString(R.string.skill_messaging_cancelled)
    }

    data class Delivered(
        private val message: OutgoingMessage,
        private val result: SendResult,
    ) : MessagingOutput, HeadlineSpeechSkillOutput {
        override fun getSpeechOutput(ctx: SkillContext): String = when (result) {
            SendResult.SENT ->
                ctx.getString(R.string.skill_messaging_sent, message.contactName)
            SendResult.CHAT_OPENED -> ctx.getString(
                R.string.skill_messaging_chat_opened,
                message.contactName,
                ctx.viaChannel(message.channel),
            )
            SendResult.CHAT_PICKER_OPENED -> ctx.getString(
                R.string.skill_messaging_chat_picker_opened,
                message.channel.displayName,
                message.contactName,
            )
            SendResult.APP_NOT_INSTALLED ->
                ctx.getString(R.string.skill_messaging_app_not_installed, message.channel.displayName)
        }
    }
}

private fun SkillContext.viaChannel(channel: MessagingChannel): String =
    if (channel == MessagingChannel.SMS) {
        getString(R.string.skill_messaging_via_sms)
    } else {
        getString(R.string.skill_messaging_via_app, channel.displayName)
    }
