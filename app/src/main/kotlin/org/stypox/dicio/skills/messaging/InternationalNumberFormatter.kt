package org.stypox.dicio.skills.messaging

private val FORMATTING_CHARACTERS = Regex("[\\s\\-().]")
private const val INTERNATIONAL_PREFIX = "+"

/**
 * The region passed to the formatter for numbers that already have a country code when the
 * device's country is unknown: libphonenumber's "unknown region", which it accepts only for
 * numbers starting with "+", whose own country code it uses.
 */
const val UNKNOWN_REGION = "ZZ"

/**
 * Turns phone numbers as stored in contacts into numbers in E.164 format (e.g. "+351912345678").
 *
 * @param countryIso the ISO 3166-1 alpha-2 country of numbers without a country code (see
 * [deviceCountryIso]), or null or blank if it is unknown
 * @param formatToE164 formats a number for a country, returning null if it is not possible (on
 * Android this is `PhoneNumberUtils::formatNumberToE164`)
 */
class InternationalNumberFormatter(
    private val countryIso: String?,
    private val formatToE164: (number: String, countryIso: String) -> String?,
) {
    /**
     * Numbers with a country code go through [formatToE164] too, even when the country is
     * unknown, so that e.g. the trunk prefix in "+44 (0)20 7946 0958" is removed; if it fails
     * they are only stripped of formatting.
     *
     * @return the number in E.164 format, or null if it has no country code and the country could
     * not be used to add one
     */
    fun format(number: String): String? {
        val withoutFormatting = number.replace(FORMATTING_CHARACTERS, "")
        val hasCountryCode = withoutFormatting.startsWith(INTERNATIONAL_PREFIX)
        val region = countryIso?.takeIf { it.isNotBlank() }?.trim()?.uppercase()
            ?: UNKNOWN_REGION.takeIf { hasCountryCode }
            ?: return null
        val internationalNumber = formatToE164(number, region)
            ?: withoutFormatting.takeIf { hasCountryCode }
        return internationalNumber?.takeIf(::isInternationalNumber)
    }
}
