package org.stypox.dicio.skills.messaging

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe

private class FakeE164Formatter(private val formattedByCountry: Map<String, String>) {
    val requestedCountries = mutableListOf<String>()

    fun format(number: String, countryIso: String): String? {
        requestedCountries.add(countryIso)
        return formattedByCountry[countryIso]
    }
}

private fun formatterFor(
    countryIsos: List<String>,
    fake: FakeE164Formatter,
) = InternationalNumberFormatter(countryIsos, fake::format)

class InternationalNumberFormatterTest : StringSpec({
    "a number with a country code is formatted too" {
        val fake = FakeE164Formatter(mapOf("GB" to "+442079460958"))

        val number = formatterFor(listOf("gb"), fake).format("+44 (0)20 7946 0958")

        number shouldBe "+442079460958"
    }

    "a number with a country code that cannot be formatted is kept without formatting characters" {
        val fake = FakeE164Formatter(mapOf())

        val number = formatterFor(listOf("pt"), fake).format("+351 (912) 345-678")

        number shouldBe "+351912345678"
        fake.requestedCountries shouldContainExactly listOf("PT")
    }

    "a number with a country code is kept when there is no country to try" {
        formatterFor(listOf(), FakeE164Formatter(mapOf())).format("+351 912 345 678") shouldBe
                "+351912345678"
    }

    "a number with a country code and invalid characters is rejected" {
        formatterFor(listOf(), FakeE164Formatter(mapOf())).format("+351 912 abc") shouldBe null
    }

    "a formatted number that is not in E.164 format is rejected" {
        val fake = FakeE164Formatter(mapOf("PT" to "912345678"))

        formatterFor(listOf("pt"), fake).format("912 345 678") shouldBe null
    }

    "the sim country is tried first" {
        val fake = FakeE164Formatter(mapOf("PT" to "+351912345678", "IT" to "+39912345678"))

        val number = formatterFor(listOf("pt", "it"), fake).format("912 345 678")

        number shouldBe "+351912345678"
        fake.requestedCountries shouldContainExactly listOf("PT")
    }

    "the next country is tried when the previous one fails" {
        val fake = FakeE164Formatter(mapOf("IT" to "+39912345678"))

        val number = formatterFor(listOf("pt", "it"), fake).format("912 345 678")

        number shouldBe "+39912345678"
        fake.requestedCountries shouldContainExactly listOf("PT", "IT")
    }

    "blank countries are skipped" {
        val fake = FakeE164Formatter(mapOf("DE" to "+4930123456"))

        val number = formatterFor(listOf("", " ", "de"), fake).format("030 123456")

        number shouldBe "+4930123456"
        fake.requestedCountries shouldContainExactly listOf("DE")
    }

    "the last country is tried when all the others fail" {
        val fake = FakeE164Formatter(mapOf("FR" to "+33612345678"))

        val number = formatterFor(listOf("pt", "es", "fr"), fake).format("06 12 34 56 78")

        number shouldBe "+33612345678"
    }

    "no number is produced when every country fails" {
        val fake = FakeE164Formatter(mapOf())

        val number = formatterFor(listOf("pt", "it", "fr"), fake).format("912 345 678")

        number shouldBe null
        fake.requestedCountries shouldContainExactly listOf("PT", "IT", "FR")
    }

    "no number is produced when there is no country to try" {
        formatterFor(listOf(), FakeE164Formatter(mapOf())).format("912 345 678") shouldBe null
    }
})
