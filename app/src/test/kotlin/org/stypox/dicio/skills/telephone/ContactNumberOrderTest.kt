package org.stypox.dicio.skills.telephone

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.collections.shouldContainExactly

private fun number(
    number: String,
    isSuperPrimary: Boolean = false,
    isPrimary: Boolean = false,
    isMobile: Boolean = false,
) = ContactNumber(number, isSuperPrimary, isPrimary, isMobile)

class ContactNumberOrderTest : StringSpec({
    "the stored order is kept when no number is preferred" {
        val numbers = listOf(number("1"), number("2"), number("3"))

        distinctNumbersInStoredOrder(numbers) shouldContainExactly listOf("1", "2", "3")
    }

    "the stored order ignores preferences, as for calls" {
        distinctNumbersInStoredOrder(
            listOf(number("1"), number("2", isSuperPrimary = true, isMobile = true))
        ) shouldContainExactly listOf("1", "2")
    }

    "the super primary number comes first, then the primary one, then mobiles" {
        val landline = number("211")
        val mobile = number("912", isMobile = true)
        val primary = number("213", isPrimary = true)
        val superPrimary = number("214", isSuperPrimary = true, isPrimary = true)
        val otherMobile = number("915", isMobile = true)

        distinctNumbersPreferringMessaging(
            listOf(landline, mobile, primary, superPrimary, otherMobile)
        ) shouldContainExactly listOf("214", "213", "912", "915", "211")
    }

    "duplicate numbers differing only in formatting are listed once" {
        distinctNumbersInStoredOrder(
            listOf(number("+351 912 345 678"), number("+351912345678"), number("2"))
        ) shouldContainExactly listOf("+351 912 345 678", "2")
    }

    "the preferred copy of a duplicate number is kept for messaging" {
        distinctNumbersPreferringMessaging(
            listOf(number("1"), number("912-345"), number("912 345", isMobile = true))
        ) shouldContainExactly listOf("912 345", "1")
    }
})
