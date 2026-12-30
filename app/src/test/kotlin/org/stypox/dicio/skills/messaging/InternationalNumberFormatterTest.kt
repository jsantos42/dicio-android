package org.stypox.dicio.skills.messaging

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe

private class FakeE164Formatter(private val formattedByCountry: Map<String, String>) {
    val requestedCountries = mutableListOf<String>()

    fun format(number: String, countryIso: String): String? {
        requestedCountries.add(countryIso)
        return formattedByCountry[countryIso]
    }
}

private fun formatterFor(
    countryIso: String?,
    fake: FakeE164Formatter,
) = InternationalNumberFormatter(countryIso, fake::format)

class InternationalNumberFormatterTest : StringSpec({
    "a number with a country code is formatted too" {
        val fake = FakeE164Formatter(mapOf("GB" to "+442079460958"))

        val number = formatterFor("gb", fake).format("+44 (0)20 7946 0958")

        number shouldBe "+442079460958"
    }

    "a number with a country code that cannot be formatted is kept without formatting characters" {
        val fake = FakeE164Formatter(mapOf())

        val number = formatterFor("pt", fake).format("+351 (912) 345-678")

        number shouldBe "+351912345678"
        fake.requestedCountries shouldContainExactly listOf("PT")
    }

    "a number with a country code is formatted even without a country" {
        listOf(null, "", " ").forEach { countryIso ->
            val fake = FakeE164Formatter(mapOf(UNKNOWN_REGION to "+442079460958"))

            val number = formatterFor(countryIso, fake).format("+44 (0)20 7946 0958")

            number shouldBe "+442079460958"
            fake.requestedCountries shouldContainExactly listOf(UNKNOWN_REGION)
        }
    }

    "a number with a country code is kept when it cannot be formatted without a country" {
        formatterFor(null, FakeE164Formatter(mapOf())).format("+351 912 345 678") shouldBe
                "+351912345678"
    }

    "a number with a country code and invalid characters is rejected" {
        formatterFor(null, FakeE164Formatter(mapOf())).format("+351 912 abc") shouldBe null
    }

    "a formatted number that is not in E.164 format is rejected" {
        val fake = FakeE164Formatter(mapOf("PT" to "912345678"))

        formatterFor("pt", fake).format("912 345 678") shouldBe null
    }

    "a number without a country code gets the country's code" {
        val fake = FakeE164Formatter(mapOf("PT" to "+351912345678"))

        formatterFor(" pt ", fake).format("912 345 678") shouldBe "+351912345678"
    }

    "no number is produced when the country cannot be used" {
        val fake = FakeE164Formatter(mapOf())

        formatterFor("pt", fake).format("912 345 678") shouldBe null
        fake.requestedCountries shouldContainExactly listOf("PT")
    }

    "no number without a country code is produced when there is no country" {
        val fake = FakeE164Formatter(mapOf(UNKNOWN_REGION to "+351912345678"))

        formatterFor(null, fake).format("912 345 678") shouldBe null
        fake.requestedCountries.shouldBeEmpty()
    }

    "the sim country is used when known" {
        deviceCountryIso(simCountryIso = "pt", networkCountryIso = "es") shouldBe "pt"
    }

    "the network country is used only when the sim country is blank" {
        listOf(null, "", " ").forEach { simCountryIso ->
            deviceCountryIso(simCountryIso, networkCountryIso = "es") shouldBe "es"
        }
    }

    "no country is known when both are blank" {
        deviceCountryIso(simCountryIso = "", networkCountryIso = null).shouldBeNull()
    }
})
