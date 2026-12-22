package org.stypox.dicio.skills.messaging

private val FORMATTING_CHARACTERS = Regex("[\\s\\-().]")

/**
 * Turns phone numbers as stored in contacts into numbers in E.164 format (e.g. "+351912345678").
 *
 * @param countryIsos the ISO 3166-1 alpha-2 countries to try, in order, for numbers without a
 * country code; blank entries are skipped
 * @param formatToE164 formats a number for a country, returning null if it is not possible (on
 * Android this is `PhoneNumberUtils::formatNumberToE164`)
 */
class InternationalNumberFormatter(
    private val countryIsos: List<String>,
    private val formatToE164: (number: String, countryIso: String) -> String?,
) {
    /**
     * @return the number in E.164 format, or null if it has no country code and none of the
     * countries could be used to add one
     */
    fun format(number: String): String? {
        val withoutFormatting = number.replace(FORMATTING_CHARACTERS, "")
        val internationalNumber = if (withoutFormatting.startsWith("+")) {
            withoutFormatting
        } else {
            countryIsos
                .filter { it.isNotBlank() }
                .firstNotNullOfOrNull { formatToE164(number, it.trim().uppercase()) }
        }
        return internationalNumber?.takeIf(::isInternationalNumber)
    }
}
