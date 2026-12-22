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
            MessagingChannel.WHATSAPP -> startChatApp(
                context,
                viewIntent(whatsAppChatLink(message.number, message.text), WHATSAPP_PACKAGE),
                SendResult.CHAT_OPENED,
            )
            MessagingChannel.TELEGRAM -> startChatApp(
                context,
                viewIntent(telegramChatLink(message.number, message.text), TELEGRAM_PACKAGE),
                SendResult.CHAT_OPENED,
            )
            MessagingChannel.SIGNAL -> startChatApp(
                context,
                shareTextIntent(message.text, SIGNAL_PACKAGE),
                SendResult.CHAT_PICKER_OPENED,
            )
        }

    /**
     * Opens the Signal chat of [internationalNumber] with an empty input field, since Signal
     * accepts no text in the link.
     */
    fun openEmptySignalChat(context: Context, internationalNumber: String): SendResult =
        startChatApp(
            context,
            viewIntent(signalChatLink(internationalNumber), SIGNAL_PACKAGE),
            SendResult.CHAT_OPENED,
        )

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

    private fun startChatApp(context: Context, intent: Intent, result: SendResult): SendResult =
        try {
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            result
        } catch (e: ActivityNotFoundException) {
            SendResult.APP_NOT_INSTALLED
        }
}
