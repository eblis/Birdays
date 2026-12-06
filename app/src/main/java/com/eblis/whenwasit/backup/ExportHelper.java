/*
 * Copyright 2017 Evgeny Timofeev
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *    http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.eblis.whenwasit.backup;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.database.Cursor;
import android.net.Uri;
import android.os.AsyncTask;
import android.provider.OpenableColumns;
import android.util.Log;
import android.util.Xml;

import androidx.appcompat.app.AlertDialog;

import com.eblis.whenwasit.R;
import com.eblis.whenwasit.database.DbHelper;
import com.eblis.whenwasit.models.Person;
import com.eblis.whenwasit.utils.ProgressDialogHelper;

import org.joda.time.LocalDate;
import org.xmlpull.v1.XmlSerializer;

import java.io.IOException;
import java.io.OutputStream;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Writes all records as XML into a document the user picked with ACTION_CREATE_DOCUMENT.
 */
public class ExportHelper {

    private static final String TAG = "WhenWasIt::Export";

    public static final String MIME_TYPE = "text/xml";

    // XML constants, must stay in sync with RecoverHelper
    private static final String RECORDS = "records";
    private static final String PERSON = "person";
    private static final String NAME = "name";
    private static final String DATE = "date";
    private static final String YEAR_UNKNOWN = "year_unknown";
    private static final String PHONE_NUMBER = "phone_number";
    private static final String EMAIL = "email";
    private static final String CATEGORY = "category";
    private static final String ANNIVERSARY_LABEL = "anniversary_label";
    private static final String ANNIVERSARY_TYPE = "anniversary_type";
    private static final String TIMESTAMP = "timestamp";

    private final Activity activity;

    public ExportHelper(Activity activity) {
        this.activity = activity;
    }

    /**
     * Suggested name for the backup file, e.g. whenwasit_backup_2026-12-06.xml
     */
    public static String getBackupFileName() {
        return "whenwasit_backup_" + new LocalDate() + ".xml";
    }

    public void exportRecords(Uri destination) {
        new ExportAsyncTask(destination).execute();
    }

    private static void writeTag(String tag, String value, XmlSerializer xmlSerializer) throws IOException {
        xmlSerializer.startTag(null, tag);
        xmlSerializer.text(value == null ? "" : value);
        xmlSerializer.endTag(null, tag);
    }

    static String writeXml(List<Person> persons) throws IOException {
        XmlSerializer xmlSerializer = Xml.newSerializer();
        StringWriter stringWriter = new StringWriter();
        xmlSerializer.setOutput(stringWriter);
        xmlSerializer.startDocument("UTF-8", true);
        xmlSerializer.startTag(null, RECORDS);
        for (Person person : persons) {
            xmlSerializer.startTag(null, PERSON);
            writeTag(NAME, person.getName(), xmlSerializer);
            writeTag(DATE, String.valueOf(person.getDate()), xmlSerializer);
            writeTag(YEAR_UNKNOWN, String.valueOf(person.isYearUnknown()), xmlSerializer);
            writeTag(PHONE_NUMBER, person.getPhoneNumber(), xmlSerializer);
            writeTag(EMAIL, person.getEmail(), xmlSerializer);
            writeTag(CATEGORY, person.getContactCategory(), xmlSerializer);
            writeTag(ANNIVERSARY_LABEL, person.getAnniversaryLabel(), xmlSerializer);
            writeTag(ANNIVERSARY_TYPE, person.getAnniversaryType() == null ? null : person.getAnniversaryType().name(), xmlSerializer);
            writeTag(TIMESTAMP, Long.toString(person.getTimeStamp()), xmlSerializer);
            xmlSerializer.endTag(null, PERSON);
        }
        xmlSerializer.endTag(null, RECORDS);
        xmlSerializer.endDocument();
        xmlSerializer.flush();
        return stringWriter.toString();
    }

    private String getDisplayName(Uri uri) {
        try (Cursor cursor = activity.getContentResolver().query(uri, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                return cursor.getString(0);
            }
        } catch (Exception ex) {
            Log.w(TAG, "Could not read backup file name", ex);
        }
        return uri.getLastPathSegment();
    }

    private void showAlertDialog(String text) {
        if (activity.isFinishing() || activity.isDestroyed()) {
            return;
        }
        new AlertDialog.Builder(activity)
                .setMessage(text)
                .setPositiveButton(R.string.ok_button, (dialog, which) -> dialog.dismiss())
                .show();
    }

    @SuppressLint("StaticFieldLeak")
    private class ExportAsyncTask extends AsyncTask<Void, Void, Boolean> {

        private final Uri destination;
        private final ProgressDialogHelper progressDialogHelper = new ProgressDialogHelper(activity);

        ExportAsyncTask(Uri destination) {
            this.destination = destination;
        }

        @Override
        protected void onPreExecute() {
            progressDialogHelper.startProgressDialog(activity.getString(R.string.exporting_records));
        }

        @Override
        protected Boolean doInBackground(Void... params) {
            // "wt" truncates the file if the user picked an existing one
            try (OutputStream outputStream = activity.getContentResolver().openOutputStream(destination, "wt")) {
                if (outputStream == null) {
                    return false;
                }
                List<Person> persons = DbHelper.getInstance(activity).query().getPersons();
                outputStream.write(writeXml(persons).getBytes(StandardCharsets.UTF_8));
                return true;
            } catch (Exception ex) {
                Log.e(TAG, "Export failed", ex);
                return false;
            }
        }

        @Override
        protected void onPostExecute(Boolean success) {
            progressDialogHelper.dismissProgressDialog();
            if (success) {
                showAlertDialog(activity.getString(R.string.backup_saved, getDisplayName(destination)));
            } else {
                showAlertDialog(activity.getString(R.string.backup_failed));
            }
        }
    }
}
