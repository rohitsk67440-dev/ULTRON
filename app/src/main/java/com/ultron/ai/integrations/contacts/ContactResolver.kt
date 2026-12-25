package com.ultron.ai.integrations.contacts

import android.content.Context
import android.provider.ContactsContract

data class ContactMatch(
    val name: String,
    val phoneNumber: String
)

class ContactResolver(private val context: Context) {

    fun findContactByNameOrNumber(query: String): ContactMatch? {
        val cleaned = query.trim()
        if (cleaned.isEmpty()) return null

        // If the user spoke digits directly, return as dialable number
        val digitsOnly = cleaned.filter { it.isDigit() || it == '+' }
        if (digitsOnly.length >= 6 && digitsOnly.count { it.isDigit() } >= 6) {
            return ContactMatch(name = cleaned, phoneNumber = digitsOnly)
        }

        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER
        )

        val selection = "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ?"
        val selectionArgs = arrayOf("%$cleaned%")

        context.contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            projection,
            selection,
            selectionArgs,
            "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC"
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                val numIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.NUMBER)
                val name = cursor.getString(nameIdx) ?: cleaned
                val number = cursor.getString(numIdx) ?: return null
                return ContactMatch(name = name, phoneNumber = number)
            }
        }
        return null
    }
}
