package com.eblis.whenwasit.utils;

import android.content.Context;
import android.util.Log;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.provider.ContactsContract;
import android.widget.Toast;

import com.eblis.whenwasit.R;
import com.eblis.whenwasit.models.Person;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;


public class CommunicationHelper {

    private static final String TAG = "WhenWasIt::Communication";
    public static void sendEmail(Context context, String email) {
        context.startActivity(Intent.createChooser(new Intent(Intent.ACTION_SENDTO)
                .setType(Constants.TYPE_EMAIL)
                .putExtra(Intent.EXTRA_EMAIL, new String[]{email})
                .putExtra(Intent.EXTRA_SUBJECT, context.getString(R.string.happy_birthday))
                .setData(Uri.parse(Constants.MAILTO + email)), null));
    }

    public static void call(Context context, String phoneNumber) {
        context.startActivity(Intent.createChooser(new Intent(Intent.ACTION_DIAL,
                Uri.parse(Constants.TEL + phoneNumber)), null));

    }

    public static void sms(Context context, String phoneNumber) {
        context.startActivity(Intent.createChooser(new Intent(Intent.ACTION_VIEW)
                .setType(Constants.TYPE_SMS)
                .putExtra(Constants.ADDRESS, phoneNumber)
                .setData(Uri.parse(Constants.SMSTO + phoneNumber)), null));
    }

    /** contactId -> has a WhatsApp account; filled lazily, cleared after a contacts import. */
    private static final Map<Long, Boolean> WHATSAPP_CACHE = new ConcurrentHashMap<>();

    public static void clearCache() {
        WHATSAPP_CACHE.clear();
    }

    public static boolean hasWhatsapp(Context context, Person person) {
        final Long contactId = person.getContactId();
        if (contactId == null || contactId <= 0) {
            return false;
        }
        Boolean cached = WHATSAPP_CACHE.get(contactId);
        if (cached == null) {
            cached = queryHasWhatsapp(context, person);
            WHATSAPP_CACHE.put(contactId, cached);
        }
        return cached;
    }

    private static boolean queryHasWhatsapp(Context context, Person person) {
        try {
            String[] projection = new String[] { ContactsContract.RawContacts._ID };
            String selection = ContactsContract.Data.CONTACT_ID + " = ? AND account_type IN (?)";
            String[] selectionArgs = new String[] { person.getContactId().toString(), "com.whatsapp" };
            Cursor cursor = context.getContentResolver().query(ContactsContract.RawContacts.CONTENT_URI, projection, selection, selectionArgs, null);
            if (cursor != null) {
                boolean hasWhatsApp = cursor.moveToNext();
                cursor.close();
                return hasWhatsApp;
            }
        }
        catch (Exception ex) {
            //pass
        }

        return false;

    }

    /**
     * Returns the contact's WhatsApp number in international format without '+', taken from the
     * WhatsApp account data (DATA1 holds the id, e.g. "40712345678@s.whatsapp.net").
     * Falls back to the stored phone number.
     */
    public static String getWhatsappPhoneNumber(Context context, Person person) {
        if (person.getContactId() != null && person.getContactId() > 0) {
            String[] projection = new String[] { ContactsContract.Data.DATA1 };
            String selection = ContactsContract.Data.MIMETYPE + " LIKE ? AND " + ContactsContract.Data.CONTACT_ID + " = ?";
            String[] selectionArgs = new String[] { "%whatsapp%", person.getContactId().toString() };
            try (Cursor cursor = context.getContentResolver().query(ContactsContract.Data.CONTENT_URI, projection, selection, selectionArgs, null)) {
                while (cursor != null && cursor.moveToNext()) {
                    final String jid = cursor.getString(0);
                    if (jid != null && jid.contains("@")) {
                        return jid.substring(0, jid.indexOf('@'));
                    }
                }
            } catch (Exception ex) {
                Log.w(TAG, "Could not read WhatsApp number", ex);
            }
        }
        return person.getPhoneNumber();
    }

    /**
     * Opens a WhatsApp chat with the person through the official wa.me link.
     */
    public static void whatsapp(Context context, Person person) {
        final String number = getWhatsappPhoneNumber(context, person);
        final String digits = number == null ? "" : number.replaceAll("[^0-9]", "");
        final Uri uri = Uri.parse("https://wa.me/" + digits + "?text=" + Uri.encode(context.getString(R.string.happy_birthday)));
        try {
            context.startActivity(new Intent(Intent.ACTION_VIEW, uri));
        } catch (ActivityNotFoundException ex) {
            Toast.makeText(context, R.string.web_search_error, Toast.LENGTH_SHORT).show();
        }
    }

    public static void genericContact(Context context, Person person) {
        context.startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND)
                .putExtra(Intent.EXTRA_EMAIL, new String[] { person.getEmail() })
                .putExtra(Constants.ADDRESS, person.getPhoneNumber())
                .setData(Uri.parse(Constants.MAILTO + person.getEmail()))
                .setType("text/plain")
                .putExtra(Intent.EXTRA_TEXT, context.getString(R.string.happy_birthday)), null));
    }
}
