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
import org.stypox.dicio.R
import org.stypox.dicio.io.graphical.Body
import org.stypox.dicio.io.graphical.Headline
import org.stypox.dicio.io.graphical.HeadlineSpeechSkillOutput
import org.stypox.dicio.util.RecognizeEverythingSkill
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
            ctx.getString(R.string.skill_messaging_unlock_first, ctx.viaChannel(channel))
    }

    data object SmsPermissionMissing : MessagingOutput, HeadlineSpeechSkillOutput {
        override fun getSpeechOutput(ctx: SkillContext): String =
            ctx.getString(R.string.skill_messaging_sms_permission_missing)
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

    /**
     * Asks to confirm [pending]'s message, or asks again after an unclear answer.
     */
    class Confirm(
        private val pending: PendingMessage,
        private val dispatcher: MessageDispatcher,
    ) : MessagingOutput {
        private val message = pending.message

        override fun getSpeechOutput(ctx: SkillContext): String = if (pending.unclearAnswers == 0) {
            ctx.getString(
                R.string.skill_messaging_confirm,
                message.contactName,
                ctx.viaChannel(message.channel),
                message.text,
            )
        } else {
            ctx.getString(R.string.skill_messaging_confirm_again)
        }

        override fun getInteractionPlan(ctx: SkillContext): InteractionPlan {
            val confirmationSkill = SendConfirmationSkill(
                yesNoData = dispatcher.yesNoData,
                isExpired = { dispatcher.isExpired(pending) },
                onAnswer = { answer -> dispatcher.onAnswer(pending, answer) },
            )

            return InteractionPlan.ReplaceSubInteraction(
                reopenMicrophone = true,
                nextSkills = listOf(confirmationSkill),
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
                Body(text = message.number)
                Spacer(modifier = Modifier.height(4.dp))
                Body(text = message.text)
            }
        }
    }

    data object Cancelled : MessagingOutput, HeadlineSpeechSkillOutput {
        override fun getSpeechOutput(ctx: SkillContext): String =
            ctx.getString(R.string.skill_messaging_cancelled)
    }

    data object Expired : MessagingOutput, HeadlineSpeechSkillOutput {
        override fun getSpeechOutput(ctx: SkillContext): String =
            ctx.getString(R.string.skill_messaging_expired)
    }

    data class Delivered(
        private val message: OutgoingMessage,
        private val result: SendResult,
    ) : MessagingOutput, HeadlineSpeechSkillOutput {
        // the message holds private data, keep it out of logs and crash reports
        override fun toString(): String = "Delivered(channel=${message.channel}, result=$result)"

        override fun getSpeechOutput(ctx: SkillContext): String = when (result) {
            SendResult.SMS_SENDING ->
                ctx.getString(R.string.skill_messaging_sending, message.contactName)
            SendResult.SMS_TOO_LONG ->
                ctx.getString(R.string.skill_messaging_sms_too_long)
            SendResult.SMS_UNAVAILABLE ->
                ctx.getString(R.string.skill_messaging_sms_unavailable)
            SendResult.SMS_PERMISSION_MISSING ->
                ctx.getString(R.string.skill_messaging_sms_permission_missing)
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
            // the accessibility service may still not send, e.g. if another chat shows up
            SendResult.AUTO_SENDING -> ctx.getString(
                R.string.skill_messaging_auto_sending,
                message.channel.displayName,
                message.contactName,
            )
            SendResult.AUTO_SEND_SERVICE_DISABLED -> ctx.getString(
                R.string.skill_messaging_auto_send_service_disabled,
                message.channel.displayName,
            )
        }
    }
}

private fun SkillContext.viaChannel(channel: MessagingChannel): String =
    if (channel == MessagingChannel.SMS) {
        getString(R.string.skill_messaging_via_sms)
    } else {
        getString(R.string.skill_messaging_via_app, channel.displayName)
    }
