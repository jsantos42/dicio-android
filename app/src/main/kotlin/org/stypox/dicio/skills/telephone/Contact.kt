package org.stypox.dicio.skills.telephone

import android.content.ContentResolver
import android.provider.ContactsContract
import android.provider.ContactsContract.CommonDataKinds.Phone
import android.util.Log
import org.stypox.dicio.util.StringUtils

class Contact(val name: String, val distance: Int, private val id: String) {
    fun getNumbers(contentResolver: ContentResolver): List<String> =
        distinctNumbersInStoredOrder(queryNumbers(contentResolver))

    /**
     * Like [getNumbers], but the number most suitable for messages comes first, see
     * [distinctNumbersPreferringMessaging].
     */
    fun getNumbersPreferringMessaging(contentResolver: ContentResolver): List<String> =
        distinctNumbersPreferringMessaging(queryNumbers(contentResolver))

    private fun queryNumbers(contentResolver: ContentResolver): List<ContactNumber> {
        val numbers: MutableList<ContactNumber> = ArrayList()
        try {
            contentResolver.query(
                Phone.CONTENT_URI,
                NUMBER_COLUMNS, NUMBERS_QUERY, arrayOf(id), null
            )?.use { phoneNumberCursor ->
                val numberColumnIndex = phoneNumberCursor.getColumnIndex(Phone.NUMBER)
                val typeColumnIndex = phoneNumberCursor.getColumnIndex(Phone.TYPE)
                val isPrimaryColumnIndex = phoneNumberCursor.getColumnIndex(Phone.IS_PRIMARY)
                val isSuperPrimaryColumnIndex =
                    phoneNumberCursor.getColumnIndex(Phone.IS_SUPER_PRIMARY)
                while (phoneNumberCursor.moveToNext()) {
                    val number = phoneNumberCursor.getString(numberColumnIndex)
                    if (!number.isNullOrEmpty()) {
                        numbers.add(
                            ContactNumber(
                                number = number,
                                isSuperPrimary =
                                    phoneNumberCursor.getInt(isSuperPrimaryColumnIndex) != 0,
                                isPrimary = phoneNumberCursor.getInt(isPrimaryColumnIndex) != 0,
                                isMobile = phoneNumberCursor.getInt(typeColumnIndex) ==
                                        Phone.TYPE_MOBILE,
                            )
                        )
                    }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Could not get numbers for contact $name", e)
        }
        return numbers
    }

    companion object {
        private val TAG = Contact::class.java.simpleName
        private const val NUMBERS_QUERY = (Phone.NUMBER
                + " IS NOT NULL AND " + Phone.CONTACT_ID + " = ?")
        private val NUMBER_COLUMNS = arrayOf(
            Phone.NUMBER, Phone.TYPE, Phone.IS_PRIMARY, Phone.IS_SUPER_PRIMARY
        )

        fun getFilteredSortedContacts(
            contentResolver: ContentResolver,
            userContactName: String
        ): List<Contact> {
            val contacts: MutableList<Contact> = ArrayList()
            contentResolver.query(
                ContactsContract.Contacts.CONTENT_URI,
                null, null, null, null
            )?.use { contactCursor ->
                val contactNameColumnIndex =
                    contactCursor.getColumnIndex(ContactsContract.Contacts.DISPLAY_NAME)
                val contactIdColumnIndex =
                    contactCursor.getColumnIndex(ContactsContract.Contacts._ID)
                while (contactCursor.moveToNext()) {
                    val name = contactCursor.getString(contactNameColumnIndex)
                    val id = contactCursor.getString(contactIdColumnIndex)
                    if (name != null) {
                        val distance = StringUtils.contactStringDistance(name, userContactName)
                        if (distance < 0) {
                            contacts.add(Contact(name, distance, id))
                        }
                    }
                }
            }
            contacts.sortWith { c1, c2 -> c1.distance.compareTo(c2.distance) }
            return contacts
        }
    }
}
