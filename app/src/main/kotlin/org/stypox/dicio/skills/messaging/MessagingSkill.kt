package org.stypox.dicio.skills.messaging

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

class MessagingSkill(
    correspondingSkillInfo: SkillInfo,
    data: StandardRecognizerData<Messaging>,
    private val yesNoData: StandardRecognizerData<Sentences.UtilYesNo>,
    private val messageSender: MessageSender,
) : StandardRecognizerSkill<Messaging>(correspondingSkillInfo, data) {

    override fun score(ctx: SkillContext, input: String): Pair<Score, Messaging> {
        val (score, match) = super.score(ctx, input)
        val request = when (match) {
            is Messaging.Send -> match.withTextAfterFirstSeparator(input)
        }
        return Pair(score, request)
    }

    override suspend fun generateOutput(ctx: SkillContext, inputData: Messaging): SkillOutput {
        val request = when (inputData) {
            is Messaging.Send -> inputData
        }

        val defaultChannel = ctx.android.messagingDataStore.data.first()
            .defaultChannel.toMessagingChannel()
        val channel = when (val resolution = resolveChannel(request.app, defaultChannel)) {
            is ChannelResolution.Unknown -> return MessagingOutput.UnknownApp(resolution.spokenApp)
            is ChannelResolution.Resolved -> resolution.channel
        }

        // checked before asking anything else, so the user does not answer questions in vain
        if (!isChannelAvailable(isDeviceLocked(ctx.android), channel)) {
            return MessagingOutput.UnlockFirst(channel)
        }

        val composer = MessageComposer(
            channel = channel,
            text = request.what?.trim().orEmpty(),
            numberFormatter = InternationalNumberFormatter(
                countryIsoCandidates(ctx.android),
                PhoneNumberUtils::formatNumberToE164,
            ),
        ) { message -> MessagingOutput.Confirm(message, yesNoData, messageSender) }

        return chooseContact(ctx, request.who?.trim().orEmpty(), composer)
    }

    private fun chooseContact(
        ctx: SkillContext,
        userContactName: String,
        composer: MessageComposer,
    ): SkillOutput {
        val contentResolver = ctx.android.contentResolver
        val contacts = Contact.getFilteredSortedContacts(contentResolver, userContactName)

        val selection = selectContact(contacts, ctx.parserFormatter != null) { contact ->
            contact.getNumbers(contentResolver)
        }

        return when (selection) {
            is ContactSelection.Chosen ->
                composer.compose(selection.name, selection.number)
            is ContactSelection.Choices -> ContactChooserOutput(
                correspondingSkillInfo,
                selection.contacts,
                R.string.skill_messaging_found_contacts,
                composer::compose,
            )
        }
    }
}
