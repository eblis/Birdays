package com.eblis.whenwasit.data.contacts

import android.content.ActivityNotFoundException
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.ContactsContract
import android.widget.Toast
import com.eblis.whenwasit.R
import com.eblis.whenwasit.data.model.Person
import java.util.concurrent.ConcurrentHashMap

/** Ways to get in touch with a person, and other outgoing intents. */
object ContactActions {

    /** contactId -> has a WhatsApp account; cleared after a contacts import. */
    private val whatsappCache = ConcurrentHashMap<Long, Boolean>()

    fun clearCache() = whatsappCache.clear()

    fun call(context: Context, phone: String) =
        start(context, Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone")))

    fun sms(context: Context, phone: String) =
        start(context, Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$phone")))

    fun email(context: Context, address: String) =
        start(context, Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$address"))
            .putExtra(Intent.EXTRA_EMAIL, arrayOf(address))
            .putExtra(Intent.EXTRA_SUBJECT, context.getString(R.string.happy_birthday)))

    /** Lets the user pick any app to send the wishes. */
    fun share(context: Context) =
        start(context, Intent.createChooser(
            Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, context.getString(R.string.happy_birthday)),
            context.getString(R.string.generic_message),
        ))

    fun openContact(context: Context, contactId: Long) =
        start(context, Intent(Intent.ACTION_VIEW, ContentUris.withAppendedId(ContactsContract.Contacts.CONTENT_URI, contactId)))

    fun openBrowser(context: Context, url: String) = start(context, Intent(Intent.ACTION_VIEW, Uri.parse(url)), R.string.web_search_error)

    fun searchWeb(context: Context, text: String) =
        openBrowser(context, context.getString(R.string.google_search) + Uri.encode(text))

    /** True when the contact has a WhatsApp account. Queries the provider; call off the main thread. */
    fun hasWhatsapp(context: Context, person: Person): Boolean {
        val contactId = person.contactId?.takeIf { it > 0 } ?: return false
        return whatsappCache.getOrPut(contactId) {
            runCatching {
                context.contentResolver.query(
                    ContactsContract.RawContacts.CONTENT_URI, arrayOf(ContactsContract.RawContacts._ID),
                    "${ContactsContract.RawContacts.CONTACT_ID} = ? AND ${ContactsContract.RawContacts.ACCOUNT_TYPE} = ?",
                    arrayOf(contactId.toString(), "com.whatsapp"), null,
                )?.use { it.moveToFirst() } ?: false
            }.getOrDefault(false)
        }
    }

    /**
     * Opens a WhatsApp chat through the official wa.me link. The number comes from the contact's
     * WhatsApp account data (DATA1 is e.g. "40712345678@s.whatsapp.net"), else the stored phone.
     */
    fun whatsapp(context: Context, person: Person) {
        val number = whatsappNumber(context, person) ?: person.phoneNumber
        val digits = number.filter(Char::isDigit)
        start(context, Intent(Intent.ACTION_VIEW,
            Uri.parse("https://wa.me/$digits?text=" + Uri.encode(context.getString(R.string.happy_birthday)))))
    }

    private fun whatsappNumber(context: Context, person: Person): String? {
        val contactId = person.contactId?.takeIf { it > 0 } ?: return null
        return runCatching {
            context.contentResolver.query(
                ContactsContract.Data.CONTENT_URI, arrayOf(ContactsContract.Data.DATA1),
                "${ContactsContract.Data.MIMETYPE} LIKE ? AND ${ContactsContract.Data.CONTACT_ID} = ?",
                arrayOf("%whatsapp%", contactId.toString()), null,
            )?.use { cursor ->
                generateSequence { if (cursor.moveToNext()) cursor.getString(0) else null }
                    .firstOrNull { it.contains('@') }?.substringBefore('@')
            }
        }.getOrNull()
    }

    private fun start(context: Context, intent: Intent, errorRes: Int = R.string.open_contacts_error) {
        try {
            context.startActivity(intent)
        } catch (ex: ActivityNotFoundException) {
            Toast.makeText(context, errorRes, Toast.LENGTH_SHORT).show()
        } catch (ex: SecurityException) {
            Toast.makeText(context, errorRes, Toast.LENGTH_SHORT).show()
        }
    }
}
