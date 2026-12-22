package org.stypox.dicio.skills.messaging

import android.content.Context
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Message
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.dataStore
import kotlinx.coroutines.launch
import org.dicio.skill.context.SkillContext
import org.dicio.skill.skill.Permission
import org.dicio.skill.skill.Skill
import org.dicio.skill.skill.SkillInfo
import org.stypox.dicio.R
import org.stypox.dicio.sentences.Sentences
import org.stypox.dicio.settings.ui.ListSetting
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

    override val neededPermissions: List<Permission>
            = listOf(PERMISSION_READ_CONTACTS, PERMISSION_SEND_SMS)

    override fun build(ctx: SkillContext): Skill<*>? {
        val data = Sentences.Messaging[ctx.sentencesLanguage] ?: return null
        val yesNoData = Sentences.UtilYesNo[ctx.sentencesLanguage] ?: return null
        return MessagingSkill(MessagingInfo, data, yesNoData, ChannelMessageSender)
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
    }
}
