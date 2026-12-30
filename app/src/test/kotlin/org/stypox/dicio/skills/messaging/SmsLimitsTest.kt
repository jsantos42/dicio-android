package org.stypox.dicio.skills.messaging

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class SmsLimitsTest : StringSpec({
    "a message split in up to the maximum number of parts can be sent" {
        isTooLongForSms(partCount = 1) shouldBe false
        isTooLongForSms(partCount = MAX_SMS_PARTS) shouldBe false
    }

    "a message split in more parts is too long" {
        isTooLongForSms(partCount = MAX_SMS_PARTS + 1) shouldBe true
    }
})
