package org.stypox.dicio.skills.messaging

import android.content.Intent

/**
 * Why a chat app is started, which decides what happens to the app's task.
 */
enum class ChatLaunch {
    /**
     * For the user to tap send: the app is brought up as it was left.
     */
    TAP_TO_SEND,

    /**
     * For the accessibility service to tap send: the app's task is cleared first, so that no chat
     * left open earlier is shown, typed into or sent to while the requested chat opens.
     */
    AUTO_SEND,
}

fun activityFlagsFor(launch: ChatLaunch): Int = when (launch) {
    ChatLaunch.TAP_TO_SEND -> Intent.FLAG_ACTIVITY_NEW_TASK
    ChatLaunch.AUTO_SEND -> Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
}
