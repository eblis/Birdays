package com.eblis.whenwasit.data.contacts

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import android.provider.ContactsContract.CommonDataKinds.Email
import android.provider.ContactsContract.CommonDataKinds.Event
import android.provider.ContactsContract.CommonDataKinds.Phone
import android.util.Log
import androidx.core.content.ContextCompat
import com.eblis.whenwasit.R
import com.eblis.whenwasit.data.BirthdayRepository
import com.eblis.whenwasit.data.model.AnniversaryType
import com.eblis.whenwasit.data.model.Person
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Reads birthdays and anniversaries from the device Contacts. Needs READ_CONTACTS. */
class ContactsImporter(private val context: Context, private val repository: BirthdayRepository) {

    fun hasPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED

    /** Imports all contacts' events; returns null without permission. */
    suspend fun importAll(): BirthdayRepository.MergeResult? {
        if (!hasPermission()) return null
        val contacts = withContext(Dispatchers.IO) { readEvents() }
        return repository.mergeContacts(contacts).also {
            ContactPhotos.clear()
            ContactActions.clearCache()
        }
    }

    /** Name, phone and email of one contact, e.g. picked with ACTION_PICK. */
    suspend fun details(contactUri: Uri): ContactDetails? = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val (id, name) = resolver.query(
            contactUri, arrayOf(ContactsContract.Contacts._ID, ContactsContract.Contacts.DISPLAY_NAME), null, null, null,
        )?.use { cursor ->
            if (!cursor.moveToFirst()) return@use null
            cursor.getLong(0) to cursor.getString(1).orEmpty()
        } ?: return@withContext null
        val phone = if (hasPermission()) firstValues(Phone.CONTENT_URI, Phone.CONTACT_ID, Phone.NUMBER, id)[id] else null
        val email = if (hasPermission()) firstValues(Email.CONTENT_URI, Email.CONTACT_ID, Email.ADDRESS, id)[id] else null
        ContactDetails(id, name, phone.orEmpty(), email.orEmpty())
    }

    data class ContactDetails(val contactId: Long, val name: String, val phone: String, val email: String)

    private fun readEvents(): List<Person> {
        val resolver = context.contentResolver
        val phones = firstValues(Phone.CONTENT_URI, Phone.CONTACT_ID, Phone.NUMBER)
        val emails = firstValues(Email.CONTENT_URI, Email.CONTACT_ID, Email.ADDRESS)
        val category = context.getString(R.string.friends)
        val projection = arrayOf(Event.CONTACT_ID, ContactsContract.Contacts.DISPLAY_NAME, Event.START_DATE, Event.TYPE, Event.LABEL)
        val persons = mutableListOf<Person>()
        resolver.query(
            ContactsContract.Data.CONTENT_URI, projection,
            "${ContactsContract.Data.MIMETYPE} = ?", arrayOf(Event.CONTENT_ITEM_TYPE), null,
        )?.use { cursor ->
            while (cursor.moveToNext()) {
                val contactId = cursor.getLong(0)
                val name = cursor.getString(1) ?: continue
                val rawDate = cursor.getString(2)
                val parsed = ContactDates.parse(rawDate)
                if (parsed == null) {
                    Log.w(TAG, "Skipping $name: unsupported date '$rawDate'")
                    continue
                }
                val type = if (cursor.isNull(3)) Event.TYPE_OTHER else cursor.getInt(3)
                persons += Person(
                    contactId = contactId,
                    name = name,
                    date = parsed.date,
                    yearUnknown = parsed.yearUnknown,
                    phoneNumber = phones[contactId].orEmpty(),
                    email = emails[contactId].orEmpty(),
                    anniversaryLabel = typeLabel(type, cursor.getString(4)),
                    anniversaryType = if (type == Event.TYPE_BIRTHDAY) AnniversaryType.BIRTHDAY else AnniversaryType.ANNIVERSARY,
                    category = category,
                )
            }
        }
        return persons
    }

    private fun typeLabel(type: Int, label: String?): String =
        if (type == Event.TYPE_CUSTOM && !label.isNullOrEmpty()) label
        else context.getString(Event.getTypeResource(type))

    /** First value per contact id from a data table (phones, emails). */
    private fun firstValues(uri: Uri, idColumn: String, valueColumn: String, onlyContact: Long? = null): Map<Long, String> {
        val result = mutableMapOf<Long, String>()
        context.contentResolver.query(
            uri, arrayOf(idColumn, valueColumn),
            onlyContact?.let { "$idColumn = ?" }, onlyContact?.let { arrayOf(it.toString()) }, null,
        )?.use { cursor ->
            while (cursor.moveToNext()) {
                val value = cursor.getString(1)
                if (!value.isNullOrBlank()) result.putIfAbsent(cursor.getLong(0), value)
            }
        }
        return result
    }

    companion object {
        private const val TAG = "WhenWasIt::Contacts"
    }
}
