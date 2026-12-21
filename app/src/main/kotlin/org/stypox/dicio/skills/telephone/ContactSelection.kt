package org.stypox.dicio.skills.telephone

private const val MAX_CONTACT_CHOICES = 5
private const val VERY_CLOSE_MATCH_DISTANCE = 3
private const val DISTANCE_TIE_MARGIN = 2

sealed interface ContactSelection {
    /**
     * A single contact and number was found, and it can be used directly.
     */
    data class Chosen(val name: String, val number: String) : ContactSelection

    /**
     * The user needs to choose among these contacts (name and numbers), which may be empty.
     */
    data class Choices(val contacts: List<Pair<String, List<String>>>) : ContactSelection
}

/**
 * Decides whether one of the [contacts] can be used directly or whether the user has to choose
 * among some of them.
 *
 * @param contacts the contacts matching the user's query, sorted by increasing distance
 * @param hasNumberParser whether the user can choose a number by index, i.e. whether a number
 * parser is available for the current language
 * @param getNumbers obtains the phone numbers of a contact; it is called lazily only for the
 * contacts that are actually examined
 */
fun selectContact(
    contacts: List<Contact>,
    hasNumberParser: Boolean,
    getNumbers: (Contact) -> List<String>,
): ContactSelection {
    val validContacts = ArrayList<Pair<String, List<String>>>()

    var i = 0
    while (validContacts.size < MAX_CONTACT_CHOICES && i < contacts.size) {
        val contact = contacts[i]
        val numbers = getNumbers(contact)
        if (numbers.isEmpty()) {
            ++i
            continue
        }
        if (validContacts.isEmpty()
            && contact.distance < VERY_CLOSE_MATCH_DISTANCE
            && numbers.size == 1 // it has just one number
            && (contacts.size <= i + 1 // the next contact has a distance higher by 3+
                    || contacts[i + 1].distance - DISTANCE_TIE_MARGIN > contact.distance)
        ) {
            // very close match with just one number and without distance ties: use it directly
            return ContactSelection.Chosen(contact.name, numbers[0])
        }
        validContacts.add(Pair(contact.name, numbers))
        ++i
    }

    if (validContacts.size == 1 // there is exactly one valid contact and ...
        // ... either it has exactly one number, or we would be forced (because no number parser
        // is available) to use ContactChooserName, which only uses the first phone number
        // anyway
        && (validContacts[0].second.size == 1 || !hasNumberParser)
    ) {
        // not a good enough match, but since we have only this, use it directly
        val contact = validContacts[0]
        return ContactSelection.Chosen(contact.first, contact.second[0])
    }

    return ContactSelection.Choices(validContacts)
}
