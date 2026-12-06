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

import android.content.Context;
import android.net.Uri;
import android.text.TextUtils;
import android.util.Log;
import android.widget.Toast;

import com.eblis.whenwasit.R;
import com.eblis.whenwasit.database.DbHelper;
import com.eblis.whenwasit.models.AnniversaryType;
import com.eblis.whenwasit.models.Person;
import com.eblis.whenwasit.utils.Utils;

import org.joda.time.DateTimeZone;
import org.joda.time.LocalDate;
import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;
import org.xmlpull.v1.XmlPullParserFactory;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Reads records from an XML backup (written by {@link ExportHelper}) picked with ACTION_OPEN_DOCUMENT.
 * Older backups may lack the label, type, category and timestamp fields; those get defaults.
 */
public class RecoverHelper {

    private static final String TAG = "WhenWasIt::Recover";

    /** Backups are XML, but file managers and cloud drives report them with different MIME types. */
    public static final String[] MIME_TYPES = {"text/xml", "application/xml", "application/octet-stream"};

    // XML constants, must stay in sync with ExportHelper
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

    private final Context context;

    public RecoverHelper(Context context) {
        this.context = context;
    }

    public void recoverRecords(Uri uri) {
        final List<Person> persons;
        try (InputStream inputStream = context.getContentResolver().openInputStream(uri)) {
            if (inputStream == null) {
                throw new IOException("No input stream for " + uri);
            }
            XmlPullParserFactory factory = XmlPullParserFactory.newInstance();
            factory.setNamespaceAware(true);
            XmlPullParser parser = factory.newPullParser();
            parser.setInput(new InputStreamReader(inputStream, StandardCharsets.UTF_8));
            persons = parseXml(parser);
        } catch (Exception ex) {
            Log.e(TAG, "Could not read backup " + uri, ex);
            Toast.makeText(context, R.string.recover_failed, Toast.LENGTH_LONG).show();
            return;
        }

        final DbHelper dbHelper = DbHelper.getInstance(context);
        final List<Person> dbPersons = dbHelper.query().getPersons();
        for (Person person : persons) {
            if (Utils.getPersonAlreadyInDb(person, dbPersons) == null) {
                dbHelper.addRecord(person);
                dbPersons.add(person);
            }
        }
        Utils.notifyWidget(context);
        Toast.makeText(context, R.string.records_recovered, Toast.LENGTH_LONG).show();
    }

    private List<Person> parseXml(XmlPullParser parser) throws XmlPullParserException, IOException {
        final List<Person> persons = new ArrayList<>();
        Person person = null;
        int index = 1;

        int eventType = parser.getEventType();
        while (eventType != XmlPullParser.END_DOCUMENT) {
            if (eventType == XmlPullParser.START_TAG) {
                final String name = parser.getName();
                if (PERSON.equals(name)) {
                    person = new Person();
                } else if (person != null) {
                    readField(person, name, parser.nextText());
                }
            } else if (eventType == XmlPullParser.END_TAG && PERSON.equals(parser.getName())) {
                if (person != null && person.getDate() != null && !TextUtils.isEmpty(person.getName())) {
                    applyDefaults(person, index++);
                    persons.add(person);
                } else {
                    Log.w(TAG, "Skipping incomplete record " + person);
                }
                person = null;
            }
            eventType = parser.next();
        }
        return persons;
    }

    private void readField(Person person, String tag, String value) {
        try {
            switch (tag) {
                case NAME:
                    person.setName(value);
                    break;
                case DATE:
                    person.setDate(new LocalDate(value, DateTimeZone.UTC));
                    break;
                case YEAR_UNKNOWN:
                    person.setYearUnknown(Boolean.parseBoolean(value));
                    break;
                case PHONE_NUMBER:
                    person.setPhoneNumber(value);
                    break;
                case EMAIL:
                    person.setEmail(value);
                    break;
                case CATEGORY:
                    person.setContactCategory(value);
                    break;
                case ANNIVERSARY_LABEL:
                    person.setAnniversaryLabel(value);
                    break;
                case ANNIVERSARY_TYPE:
                    person.setAnniversaryType(AnniversaryType.valueOf(value));
                    break;
                case TIMESTAMP:
                    person.setTimeStamp(Long.parseLong(value));
                    break;
            }
        } catch (IllegalArgumentException ex) {
            // covers NumberFormatException and unknown enum values; the field keeps its default
            Log.w(TAG, "Ignoring invalid value '" + value + "' for <" + tag + ">", ex);
        }
    }

    private void applyDefaults(Person person, int index) {
        if (person.getAnniversaryType() == null) {
            person.setAnniversaryType(AnniversaryType.BIRTHDAY);
        }
        if (TextUtils.isEmpty(person.getAnniversaryLabel())) {
            person.setAnniversaryLabel(context.getString(R.string.birthday));
        }
        if (TextUtils.isEmpty(person.getContactCategory())) {
            person.setContactCategory(context.getString(R.string.friends));
        }
        if (person.getTimeStamp() == 0) {
            person.setTimeStamp(System.currentTimeMillis() + index);
        }
    }
}
