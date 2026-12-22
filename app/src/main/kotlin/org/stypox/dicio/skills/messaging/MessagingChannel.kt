package org.stypox.dicio.skills.messaging

/**
 * @param displayName the brand name of the channel, which is not translated
 * @param opensAnotherApp whether sending requires opening another app, which Android does not
 * allow over the lock screen
 * @param needsInternationalNumber whether the chat is addressed by the number in E.164 format
 */
enum class MessagingChannel(
    val displayName: String,
    val opensAnotherApp: Boolean,
    val needsInternationalNumber: Boolean,
) {
    SMS("SMS", opensAnotherApp = false, needsInternationalNumber = false),
    WHATSAPP("WhatsApp", opensAnotherApp = true, needsInternationalNumber = true),
    TELEGRAM("Telegram", opensAnotherApp = true, needsInternationalNumber = true),

    // Signal accepts no prefilled text for a given number, so the user picks the chat in Signal
    SIGNAL("Signal", opensAnotherApp = true, needsInternationalNumber = false),
}

/**
 * Whether [channel] can be used now. A locked phone may be in someone else's hands, so it sends
 * nothing unless the user allowed SMS on the lock screen; it can never open another app anyway.
 */
fun isChannelAvailable(
    isDeviceLocked: Boolean,
    channel: MessagingChannel,
    allowSmsWhenLocked: Boolean,
): Boolean =
    !isDeviceLocked || (allowSmsWhenLocked && !channel.opensAnotherApp)

fun MessagingDefaultChannel.toMessagingChannel(): MessagingChannel = when (this) {
    MessagingDefaultChannel.DEFAULT_CHANNEL_SMS,
    MessagingDefaultChannel.UNRECOGNIZED -> MessagingChannel.SMS
    MessagingDefaultChannel.DEFAULT_CHANNEL_WHATSAPP -> MessagingChannel.WHATSAPP
    MessagingDefaultChannel.DEFAULT_CHANNEL_TELEGRAM -> MessagingChannel.TELEGRAM
    MessagingDefaultChannel.DEFAULT_CHANNEL_SIGNAL -> MessagingChannel.SIGNAL
}

fun MessagingChannel.toDefaultChannelSetting(): MessagingDefaultChannel = when (this) {
    MessagingChannel.SMS -> MessagingDefaultChannel.DEFAULT_CHANNEL_SMS
    MessagingChannel.WHATSAPP -> MessagingDefaultChannel.DEFAULT_CHANNEL_WHATSAPP
    MessagingChannel.TELEGRAM -> MessagingDefaultChannel.DEFAULT_CHANNEL_TELEGRAM
    MessagingChannel.SIGNAL -> MessagingDefaultChannel.DEFAULT_CHANNEL_SIGNAL
}
