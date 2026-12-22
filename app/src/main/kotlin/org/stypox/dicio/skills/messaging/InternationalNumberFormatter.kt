package org.stypox.dicio.skills.messaging

private val FORMATTING_CHARACTERS = Regex("[\\s\\-().]")
private const val INTERNATIONAL_PREFIX = "+"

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
     * Numbers with a country code go through [formatToE164] too, so that e.g. the trunk prefix in
     * "+44 (0)20 7946 0958" is removed; if it fails they are only stripped of formatting.
     *
     * @return the number in E.164 format, or null if it has no country code and none of the
     * countries could be used to add one
     */
    fun format(number: String): String? {
        val formatted = countryIsos
            .filter { it.isNotBlank() }
            .firstNotNullOfOrNull { formatToE164(number, it.trim().uppercase()) }
        val withoutFormatting = number.replace(FORMATTING_CHARACTERS, "")
        val internationalNumber = formatted
            ?: withoutFormatting.takeIf { it.startsWith(INTERNATIONAL_PREFIX) }
        return internationalNumber?.takeIf(::isInternationalNumber)
    }
}
