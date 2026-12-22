package org.stypox.dicio.skills.messaging.autosend

import org.stypox.dicio.skills.messaging.MessagingChannel

/**
 * The chat apps in which the accessibility service may tap send. Their packages must match
 * `android:packageNames` in `res/xml/messaging_accessibility_service.xml`.
 *
 * @param typesTextItself whether the app opens the chat with an empty input field, into which the
 * accessibility service types the confirmed text before tapping send
 */
enum class ChatApp(
    val channel: MessagingChannel,
    val packageName: String,
    val typesTextItself: Boolean,
) {
    WHATSAPP(MessagingChannel.WHATSAPP, "com.whatsapp", typesTextItself = false),
    TELEGRAM(MessagingChannel.TELEGRAM, "org.telegram.messenger", typesTextItself = false),
    SIGNAL(MessagingChannel.SIGNAL, "org.thoughtcrime.securesms", typesTextItself = true);

    companion object {
        fun of(channel: MessagingChannel): ChatApp? =
            entries.firstOrNull { it.channel == channel }
    }
}
