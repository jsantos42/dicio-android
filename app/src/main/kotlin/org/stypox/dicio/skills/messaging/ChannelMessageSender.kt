package org.stypox.dicio.skills.messaging

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.telephony.SmsManager
import androidx.core.net.toUri

private const val WHATSAPP_PACKAGE = "com.whatsapp"
private const val TELEGRAM_PACKAGE = "org.telegram.messenger"
private const val SIGNAL_PACKAGE = "org.thoughtcrime.securesms"
private const val PLAIN_TEXT_MIME_TYPE = "text/plain"

/**
 * Sends SMS directly and opens the chat apps with the text already typed in, leaving the user to
 * tap send there.
 */
object ChannelMessageSender : MessageSender {
    override fun send(context: Context, message: OutgoingMessage): SendResult =
        when (message.channel) {
            MessagingChannel.SMS -> sendSms(context, message)
            MessagingChannel.WHATSAPP,
            MessagingChannel.TELEGRAM -> startChatApp(
                context,
                prefilledChatIntent(message),
                SendResult.CHAT_OPENED,
                ChatLaunch.TAP_TO_SEND,
            )
            MessagingChannel.SIGNAL -> startChatApp(
                context,
                shareTextIntent(message.text, SIGNAL_PACKAGE),
                SendResult.CHAT_PICKER_OPENED,
                ChatLaunch.TAP_TO_SEND,
            )
        }

    /**
     * Opens the chat of [message]'s E.164 number in a cleared task, for the accessibility service
     * to tap send: WhatsApp and Telegram with the text typed in, Signal with an empty input field,
     * since Signal accepts no text in the link.
     *
     * @throws IllegalArgumentException for SMS, which has no chat app
     */
    fun openChatForAutoSend(context: Context, message: OutgoingMessage): SendResult {
        val intent = if (message.channel == MessagingChannel.SIGNAL) {
            viewIntent(signalChatLink(message.number), SIGNAL_PACKAGE)
        } else {
            prefilledChatIntent(message)
        }
        return startChatApp(context, intent, SendResult.CHAT_OPENED, ChatLaunch.AUTO_SEND)
    }

    private fun prefilledChatIntent(message: OutgoingMessage): Intent = when (message.channel) {
        MessagingChannel.WHATSAPP ->
            viewIntent(whatsAppChatLink(message.number, message.text), WHATSAPP_PACKAGE)
        MessagingChannel.TELEGRAM ->
            viewIntent(telegramChatLink(message.number, message.text), TELEGRAM_PACKAGE)
        MessagingChannel.SMS,
        MessagingChannel.SIGNAL ->
            throw IllegalArgumentException("${message.channel} cannot open a chat with a text")
    }

    private fun sendSms(context: Context, message: OutgoingMessage): SendResult {
        val smsManager = smsManagerOf(context) ?: return SendResult.SMS_UNAVAILABLE
        val parts = smsManager.divideMessage(message.text)
        if (isTooLongForSms(parts.size)) {
            return SendResult.SMS_TOO_LONG
        }

        return try {
            // no sentIntent: the result arrives later and the user is only told it is being sent
            smsManager.sendMultipartTextMessage(message.number, null, parts, null, null)
            SendResult.SMS_SENDING
        } catch (e: SecurityException) {
            SendResult.SMS_PERMISSION_MISSING
        } catch (e: UnsupportedOperationException) {
            SendResult.SMS_UNAVAILABLE
        }
    }

    private fun smsManagerOf(context: Context): SmsManager? = when {
        !context.packageManager.hasSystemFeature(PackageManager.FEATURE_TELEPHONY) -> null
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            context.getSystemService(SmsManager::class.java)
        else -> @Suppress("DEPRECATION") SmsManager.getDefault()
    }

    private fun viewIntent(link: String, packageName: String): Intent =
        Intent(Intent.ACTION_VIEW, link.toUri()).setPackage(packageName)

    private fun shareTextIntent(text: String, packageName: String): Intent =
        Intent(Intent.ACTION_SEND)
            .setType(PLAIN_TEXT_MIME_TYPE)
            .putExtra(Intent.EXTRA_TEXT, text)
            .setPackage(packageName)

    private fun startChatApp(
        context: Context,
        intent: Intent,
        result: SendResult,
        launch: ChatLaunch,
    ): SendResult =
        try {
            context.startActivity(intent.addFlags(activityFlagsFor(launch)))
            result
        } catch (e: ActivityNotFoundException) {
            SendResult.APP_NOT_INSTALLED
        }
}
