package org.stypox.dicio.skills.telephone

private val NON_DIGITS = Regex("\\D")

private val MESSAGING_PREFERENCE = compareByDescending<ContactNumber> { it.isSuperPrimary }
    .thenByDescending { it.isPrimary }
    .thenByDescending { it.isMobile }

/**
 * A phone number of a contact, as stored in the contacts provider.
 *
 * @param isSuperPrimary whether the user chose this as the default number of the contact
 * @param isPrimary whether this is the default number in one of the accounts of the contact
 * @param isMobile whether this is a mobile number, which can receive SMS and chat messages
 */
data class ContactNumber(
    val number: String,
    val isSuperPrimary: Boolean,
    val isPrimary: Boolean,
    val isMobile: Boolean,
)

/**
 * The numbers in the order they are stored, each listed once even if stored with different
 * formatting (e.g. "+351 912 345 678" and "+351912345678").
 */
fun distinctNumbersInStoredOrder(numbers: List<ContactNumber>): List<String> =
    numbers.map { it.number }.distinctBy { it.replace(NON_DIGITS, "") }

/**
 * Like [distinctNumbersInStoredOrder], but the number to use when only one is picked without asking
 * the user comes first: the default number of the contact, then the default number of an account,
 * then mobile numbers.
 */
fun distinctNumbersPreferringMessaging(numbers: List<ContactNumber>): List<String> =
    distinctNumbersInStoredOrder(numbers.sortedWith(MESSAGING_PREFERENCE))
