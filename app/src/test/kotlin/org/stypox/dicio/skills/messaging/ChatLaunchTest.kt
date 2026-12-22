package org.stypox.dicio.skills.messaging

import android.content.Intent
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class ChatLaunchTest : StringSpec({
    "a chat opened for tap to send keeps the app's task" {
        activityFlagsFor(ChatLaunch.TAP_TO_SEND) shouldBe Intent.FLAG_ACTIVITY_NEW_TASK
    }

    "a chat opened for automatic sending clears the app's task" {
        activityFlagsFor(ChatLaunch.AUTO_SEND) shouldBe
                (Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
    }
})
