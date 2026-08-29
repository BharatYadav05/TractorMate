package com.example.utils

import android.content.Context
import android.provider.ContactsContract
import android.database.Cursor
import android.util.Log

data class DeviceContact(
    val name: String,
    val phone: String
)

fun fetchContacts(context: Context, query: String, searchByPhone: Boolean = false): List<DeviceContact> {
    if (query.trim().isEmpty()) return emptyList()
    val cleanQuery = query.trim()
    val contactsList = mutableListOf<DeviceContact>()
    val resolver = context.contentResolver
    
    val uri = ContactsContract.CommonDataKinds.Phone.CONTENT_URI
    val projection = arrayOf(
        ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
        ContactsContract.CommonDataKinds.Phone.NUMBER
    )
    
    val selection = "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ? OR ${ContactsContract.CommonDataKinds.Phone.NUMBER} LIKE ?"
    val selectionArgs = arrayOf("%$cleanQuery%", "%$cleanQuery%")
    
    var cursor: Cursor? = null
    try {
        cursor = resolver.query(
            uri,
            projection,
            selection,
            selectionArgs,
            null
        )
        
        cursor?.let {
            val nameIndex = it.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
            val numberIndex = it.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
            
            while (it.moveToNext()) {
                val name = if (nameIndex >= 0) it.getString(nameIndex) ?: "" else ""
                val rawNumber = if (numberIndex >= 0) it.getString(numberIndex) ?: "" else ""
                val cleanNumber = rawNumber.replace(Regex("[\\s\\-\\(\\)]"), "")
                if (name.isNotBlank() && cleanNumber.isNotBlank()) {
                    val contact = DeviceContact(name.trim(), cleanNumber.trim())
                    if (!contactsList.contains(contact)) {
                        contactsList.add(contact)
                    }
                }
            }
        }
    } catch (e: Exception) {
        Log.e("ContactUtils", "Error querying contacts", e)
    } finally {
        cursor?.close()
    }

    val sortedContacts = if (searchByPhone) {
        contactsList.sortedWith(
            compareByDescending<DeviceContact> { it.phone.startsWith(cleanQuery) }
                .thenBy { it.phone }
                .thenBy { it.name.lowercase() }
        )
    } else {
        contactsList.sortedWith(
            compareByDescending<DeviceContact> { it.name.startsWith(cleanQuery, ignoreCase = true) }
                .thenBy { it.name.lowercase() }
                .thenBy { it.phone }
        )
    }
    
    return sortedContacts.take(3)
}

