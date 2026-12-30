package org.stypox.dicio.skills.messaging

import android.content.Context
import android.os.SystemClock
import android.telephony.PhoneNumberUtils
import kotlinx.coroutines.flow.first
import org.dicio.skill.context.SkillContext
import org.dicio.skill.skill.Score
import org.dicio.skill.skill.SkillInfo
import org.dicio.skill.skill.SkillOutput
import org.dicio.skill.standard.StandardRecognizerData
import org.dicio.skill.standard.StandardRecognizerSkill
import org.stypox.dicio.R
import org.stypox.dicio.sentences.Sentences
import org.stypox.dicio.sentences.Sentences.Messaging
import org.stypox.dicio.skills.messaging.MessagingInfo.messagingDataStore
import org.stypox.dicio.skills.telephone.Contact
import org.stypox.dicio.skills.telephone.ContactChooserOutput
import org.stypox.dicio.skills.telephone.ContactSelection
import org.stypox.dicio.skills.telephone.selectContact
import org.stypox.dicio.util.PERMISSION_SEND_SMS
import org.stypox.dicio.util.checkPermissions

class MessagingSkill(
    correspondingSkillInfo: SkillInfo,
    private val data: StandardRecognizerData<Messaging>,
    private val yesNoData: StandardRecognizerData<Sentences.UtilYesNo>,
    private val messageSenderFor: (SkillSettingsMessaging) -> MessageSender,
) : StandardRecognizerSkill<Messaging>(correspondingSkillInfo, data) {

    override fun score(ctx: SkillContext, input: String): Pair<Score, Messaging> =
        data.scoreWithTextAfterFirstSeparator(ctx.standardMatchHelper!!)

    override suspend fun generateOutput(ctx: SkillContext, inputData: Messaging): SkillOutput {
        val request = when (inputData) {
            is Messaging.Send -> inputData
        }

        val android = ctx.android
        val settings = android.messagingDataStore.data.first()
        val defaultChannel = settings.defaultChannel.toMessagingChannel()
        val channel = when (val resolution = resolveChannel(request.app, defaultChannel)) {
            is ChannelResolution.Unknown -> return MessagingOutput.UnknownApp(resolution.spokenApp)
            is ChannelResolution.Resolved -> resolution.channel
        }

        // checked before asking anything else, so the user does not answer questions in vain
        if (!isChannelAvailable(isDeviceLocked(android), channel, settings.allowSmsWhenLocked)) {
            return MessagingOutput.UnlockFirst(channel)
        }
        // only SMS needs this permission, so it is not among MessagingInfo.neededPermissions
        if (channel == MessagingChannel.SMS
            && !checkPermissions(android, PERMISSION_SEND_SMS.id)
        ) {
            return MessagingOutput.SmsPermissionMissing
        }

        val dispatcher = MessageDispatcher(
            yesNoData = yesNoData,
            sendMessage = { message -> sendWithCurrentSettings(android, message) },
            isDeviceLocked = { isDeviceLocked(android) },
            allowSmsWhenLocked = settings.allowSmsWhenLocked,
            clock = SystemClock::elapsedRealtime,
        )
        val composer = MessageComposer(
            channel = channel,
            text = request.what?.trim().orEmpty(),
            numberFormatter = InternationalNumberFormatter(
                deviceCountryIso(android),
                PhoneNumberUtils::formatNumberToE164,
            ),
            isAutoSendOn = settings.autoSend,
            confirm = dispatcher::confirm,
        )

        return chooseContact(ctx, request.who?.trim().orEmpty(), composer)
    }

    // the settings are read again, since the user may have changed them while confirming
    private suspend fun sendWithCurrentSettings(android: Context, message: OutgoingMessage) =
        messageSenderFor(android.messagingDataStore.data.first()).send(android, message)

    private fun chooseContact(
        ctx: SkillContext,
        userContactName: String,
        composer: MessageComposer,
    ): SkillOutput {
        val contentResolver = ctx.android.contentResolver
        val contacts = Contact.getFilteredSortedContacts(contentResolver, userContactName)

        val selection = selectContact(contacts, ctx.parserFormatter != null) { contact ->
            contact.getNumbersPreferringMessaging(contentResolver)
        }
        // contacts with the same name match the user's request equally, so all of them are here
        val contactNames = contacts.map { it.name }
        val compose = { name: String, number: String ->
            composer.compose(name, number, hasNamesake(name, contactNames))
        }

        return when (selection) {
            is ContactSelection.Chosen -> compose(selection.name, selection.number)
            is ContactSelection.Choices -> ContactChooserOutput(
                correspondingSkillInfo,
                selection.contacts,
                R.string.skill_messaging_found_contacts,
                compose,
            )
        }
    }
}
