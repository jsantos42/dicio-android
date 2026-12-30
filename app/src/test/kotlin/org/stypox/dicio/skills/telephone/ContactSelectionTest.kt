package org.stypox.dicio.skills.telephone

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf

private data class Entry(val name: String, val distance: Int, val numbers: List<String>)

private class ContactBook(vararg entries: Entry) {
    val contacts = entries.map { Contact(it.name, it.distance, it.name) }
    private val numbersByName = entries.associate { it.name to it.numbers }
    private val resolved = mutableListOf<String>()
    val resolvedNames: List<String> get() = resolved

    fun getNumbers(contact: Contact): List<String> {
        resolved.add(contact.name)
        return numbersByName.getValue(contact.name)
    }

    fun select(hasNumberParser: Boolean = true): ContactSelection =
        selectContact(contacts, hasNumberParser, ::getNumbers)
}

private fun entry(name: String, distance: Int, vararg numbers: String) =
    Entry(name, distance, numbers.toList())

class ContactSelectionTest : StringSpec({
    "no contacts produces an empty list of choices" {
        ContactBook().select() shouldBe ContactSelection.Choices(listOf())
    }

    "contacts without numbers are skipped" {
        val book = ContactBook(
            entry("Alice", -20),
            entry("Bob", -15, "1", "2"),
            entry("Carl", -10),
            entry("Dave", -5, "3"),
        )

        book.select() shouldBe ContactSelection.Choices(
            listOf(Pair("Bob", listOf("1", "2")), Pair("Dave", listOf("3")))
        )
    }

    "very close match with a single number is chosen directly" {
        val book = ContactBook(entry("Alice", -30, "1"), entry("Bob", -27, "2"))

        book.select() shouldBe ContactSelection.Chosen("Alice", "1")
    }

    "very close match without a following contact is chosen directly" {
        val book = ContactBook(entry("Alice", -30, "1"))

        book.select() shouldBe ContactSelection.Chosen("Alice", "1")
    }

    "very close match tied with the next contact produces a list" {
        val book = ContactBook(entry("Alice", -30, "1"), entry("Bob", -28, "2"))

        book.select() shouldBe ContactSelection.Choices(
            listOf(Pair("Alice", listOf("1")), Pair("Bob", listOf("2")))
        )
    }

    "very close match with two numbers produces a list" {
        val book = ContactBook(entry("Alice", -30, "1", "2"), entry("Bob", -10, "3"))

        book.select() shouldBe ContactSelection.Choices(
            listOf(Pair("Alice", listOf("1", "2")), Pair("Bob", listOf("3")))
        )
    }

    "match that is not very close is not chosen by the shortcut" {
        val book = ContactBook(entry("Alice", 3, "1"), entry("Bob", 10, "2"))

        book.select() shouldBe ContactSelection.Choices(
            listOf(Pair("Alice", listOf("1")), Pair("Bob", listOf("2")))
        )
    }

    "single valid contact with one number is chosen directly even when a tie blocks the shortcut" {
        val book = ContactBook(entry("Alice", -30, "1"), entry("Bob", -29))

        book.select() shouldBe ContactSelection.Chosen("Alice", "1")
    }

    "single valid contact with several numbers produces a list with a number parser" {
        val book = ContactBook(entry("Alice", -30, "1", "2"))

        book.select(hasNumberParser = true) shouldBe ContactSelection.Choices(
            listOf(Pair("Alice", listOf("1", "2")))
        )
    }

    "single valid contact with several numbers is chosen directly without a number parser" {
        val book = ContactBook(entry("Alice", -30, "1", "2"))

        book.select(hasNumberParser = false) shouldBe ContactSelection.Chosen("Alice", "1")
    }

    "list of choices is capped at five contacts" {
        val book = ContactBook(*Array(7) { entry("Contact$it", -30 + it, "$it") })

        val selection = book.select().shouldBeInstanceOf<ContactSelection.Choices>()

        selection.contacts.map { it.first } shouldContainExactly
                listOf("Contact0", "Contact1", "Contact2", "Contact3", "Contact4")
    }

    "numbers are resolved only for the contacts that were examined" {
        val book = ContactBook(*Array(7) { entry("Contact$it", -30 + it, "$it") })

        book.select()

        book.resolvedNames shouldContainExactly
                listOf("Contact0", "Contact1", "Contact2", "Contact3", "Contact4")
    }

    "numbers are not resolved after a very close match" {
        val book = ContactBook(entry("Alice", -30, "1"), entry("Bob", -10, "2"))

        book.select()

        book.resolvedNames shouldContainExactly listOf("Alice")
    }
})
