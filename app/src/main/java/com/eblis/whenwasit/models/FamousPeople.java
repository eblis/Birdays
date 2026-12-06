package com.eblis.whenwasit.models;

import android.content.Context;
import android.content.res.XmlResourceParser;
import android.util.Log;

import com.eblis.whenwasit.R;

import org.joda.time.LocalDate;
import org.xmlpull.v1.XmlPullParser;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Famous people born on a given day, read from {@code res/xml/famous.xml}.
 * <p>
 * Names are stored as string resource ids and resolved on every lookup,
 * so they always follow the current app language.
 */
public final class FamousPeople {

    private static final String TAG = "FamousPeople";

    private static final class Entry {
        final LocalDate date;
        final int nameRes;

        Entry(LocalDate date, int nameRes) {
            this.date = date;
            this.nameRes = nameRes;
        }
    }

    /** Entries grouped by {@link #key(int, int)}, in file order. Loaded on first use. */
    private static Map<Integer, List<Entry>> byDay;

    private FamousPeople() {
    }

    public static List<Person> getBornOn(Context context, LocalDate day) {
        final List<Entry> entries = load(context).get(key(day.getMonthOfYear(), day.getDayOfMonth()));
        if (entries == null) {
            return Collections.emptyList();
        }
        final List<Person> persons = new ArrayList<>(entries.size());
        for (Entry entry : entries) {
            persons.add(new Person(context.getString(entry.nameRes), entry.date));
        }
        return persons;
    }

    private static int key(int month, int day) {
        return month * 100 + day;
    }

    private static synchronized Map<Integer, List<Entry>> load(Context context) {
        if (byDay != null) {
            return byDay;
        }
        final Map<Integer, List<Entry>> result = new HashMap<>();
        try (XmlResourceParser parser = context.getResources().getXml(R.xml.famous)) {
            int event;
            while ((event = parser.next()) != XmlPullParser.END_DOCUMENT) {
                if (event != XmlPullParser.START_TAG || !"person".equals(parser.getName())) {
                    continue;
                }
                final String date = parser.getAttributeValue(null, "date");
                final int nameRes = parser.getAttributeResourceValue(null, "name", 0);
                try {
                    final LocalDate birthDate = LocalDate.parse(date);
                    final int key = key(birthDate.getMonthOfYear(), birthDate.getDayOfMonth());
                    List<Entry> list = result.get(key);
                    if (list == null) {
                        list = new ArrayList<>();
                        result.put(key, list);
                    }
                    list.add(new Entry(birthDate, nameRes));
                } catch (IllegalArgumentException ex) {
                    Log.w(TAG, "Skipping famous person with invalid date '" + date + "' at line " + parser.getLineNumber(), ex);
                }
            }
        } catch (Exception ex) {
            Log.e(TAG, "Could not load famous people", ex);
        }
        byDay = result;
        return byDay;
    }
}
