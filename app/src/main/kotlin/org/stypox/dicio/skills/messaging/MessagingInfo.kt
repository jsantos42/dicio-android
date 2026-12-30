package org.stypox.dicio.skills.messaging

import android.content.Context
import android.os.SystemClock
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Message
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.dataStore
import kotlinx.coroutines.launch
import org.dicio.skill.context.SkillContext
import org.dicio.skill.skill.Permission
import org.dicio.skill.skill.Skill
import org.dicio.skill.skill.SkillInfo
import org.stypox.dicio.R
import org.stypox.dicio.sentences.Sentences
import org.stypox.dicio.settings.PermissionLine
import org.stypox.dicio.settings.ui.BooleanSetting
import org.stypox.dicio.settings.ui.ListSetting
import org.stypox.dicio.skills.messaging.autosend.AccessibilityServiceLine
import org.stypox.dicio.skills.messaging.autosend.AndroidAutoSendPhone
import org.stypox.dicio.skills.messaging.autosend.AutoSendMessageSender
import org.stypox.dicio.util.PERMISSION_READ_CONTACTS
import org.stypox.dicio.util.PERMISSION_SEND_SMS

object MessagingInfo : SkillInfo("messaging") {
    override fun name(context: Context) =
        context.getString(R.string.skill_name_messaging)

    override fun sentenceExample(context: Context) =
        context.getString(R.string.skill_sentence_example_messaging)

    @Composable
    override fun icon() =
        rememberVectorPainter(Icons.AutoMirrored.Filled.Message)

    // SEND_SMS is not needed for chat apps: it is checked when sending an SMS, and the user can
    // grant it from the settings below; the same goes for the accessibility service used only for
    // automatic sending
    override val neededPermissions: List<Permission>
            = listOf(PERMISSION_READ_CONTACTS)

    override fun build(ctx: SkillContext): Skill<*>? {
        val data = Sentences.Messaging[ctx.sentencesLanguage] ?: return null
        val yesNoData = Sentences.UtilYesNo[ctx.sentencesLanguage] ?: return null
        return MessagingSkill(MessagingInfo, data, yesNoData) { settings ->
            AutoSendMessageSender(
                isAutoSendOn = settings.autoSend,
                phoneOf = ::AndroidAutoSendPhone,
                clock = SystemClock::elapsedRealtime,
            )
        }
    }

    // no need to use Hilt injection here, let DataStore take care of handling the singleton itself
    internal val Context.messagingDataStore by dataStore(
        fileName = "skill_settings_messaging.pb",
        serializer = SkillSettingsMessagingSerializer,
        corruptionHandler = ReplaceFileCorruptionHandler {
            SkillSettingsMessagingSerializer.defaultValue
        },
    )

    override val renderSettings: @Composable () -> Unit get() = @Composable {
        val dataStore = LocalContext.current.messagingDataStore
        val data by dataStore.data.collectAsState(SkillSettingsMessagingSerializer.defaultValue)
        val scope = rememberCoroutineScope()

        ListSetting(
            title = stringResource(R.string.pref_messaging_default_channel),
            possibleValues = MessagingChannel.entries.map { channel ->
                ListSetting.Value(value = channel, name = channel.displayName)
            },
        ).Render(
            value = data.defaultChannel.toMessagingChannel(),
            onValueChange = { channel ->
                scope.launch {
                    dataStore.updateData { skillSettingsMessaging ->
                        skillSettingsMessaging.toBuilder()
                            .setDefaultChannel(channel.toDefaultChannelSetting())
                            .build()
                    }
                }
            },
        )

        BooleanSetting(
            title = stringResource(R.string.pref_messaging_allow_sms_when_locked),
            descriptionOff =
                stringResource(R.string.pref_messaging_allow_sms_when_locked_summary_off),
            descriptionOn =
                stringResource(R.string.pref_messaging_allow_sms_when_locked_summary_on),
        ).Render(
            value = data.allowSmsWhenLocked,
            onValueChange = { allowSmsWhenLocked ->
                scope.launch {
                    dataStore.updateData { skillSettingsMessaging ->
                        skillSettingsMessaging.toBuilder()
                            .setAllowSmsWhenLocked(allowSmsWhenLocked)
                            .build()
                    }
                }
            },
        )

        BooleanSetting(
            title = stringResource(R.string.pref_messaging_auto_send),
            descriptionOff = stringResource(R.string.pref_messaging_auto_send_summary_off),
            descriptionOn = stringResource(R.string.pref_messaging_auto_send_summary_on),
        ).Render(
            value = data.autoSend,
            onValueChange = { autoSend ->
                scope.launch {
                    dataStore.updateData { skillSettingsMessaging ->
                        skillSettingsMessaging.toBuilder()
                            .setAutoSend(autoSend)
                            .build()
                    }
                }
            },
        )

        if (data.autoSend) {
            AccessibilityServiceLine(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
            )
        }

        PermissionLine(
            permissions = listOf(PERMISSION_SEND_SMS),
            description = R.string.pref_messaging_sms_permission,
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
        )
    }
}
