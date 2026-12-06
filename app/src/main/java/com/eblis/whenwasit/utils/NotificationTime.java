package com.eblis.whenwasit.utils;

import android.content.SharedPreferences;

import java.util.Calendar;
import java.util.TimeZone;

/**
 * Time of day when birthday notifications are shown, stored as minutes after midnight
 * so it stays the same local time when the device changes timezone.
 * <p>
 * Older versions stored a full timestamp (epoch millis); those are converted on first read.
 */
public final class NotificationTime {

    public static final int DEFAULT_MINUTES = 10 * 60;
    private static final int MINUTES_PER_DAY = 24 * 60;

    private NotificationTime() {
    }

    /**
     * Converts a stored value to minutes after midnight. Values below one day are already in
     * minutes; anything larger is a legacy timestamp, read in the given timezone.
     */
    public static int fromStoredValue(long value, TimeZone timeZone) {
        if (value >= 0 && value < MINUTES_PER_DAY) {
            return (int) value;
        }
        Calendar calendar = Calendar.getInstance(timeZone);
        calendar.setTimeInMillis(value);
        return calendar.get(Calendar.HOUR_OF_DAY) * 60 + calendar.get(Calendar.MINUTE);
    }

    /**
     * Reads the notification time, migrating a legacy timestamp to minutes if needed.
     */
    public static int get(SharedPreferences preferences) {
        if (!preferences.contains(Constants.NOTIFICATION_TIME_KEY)) {
            return DEFAULT_MINUTES;
        }
        try {
            long stored = preferences.getLong(Constants.NOTIFICATION_TIME_KEY, DEFAULT_MINUTES);
            int minutes = fromStoredValue(stored, TimeZone.getDefault());
            if (stored != minutes) {
                preferences.edit().putLong(Constants.NOTIFICATION_TIME_KEY, minutes).apply();
            }
            return minutes;
        } catch (ClassCastException ex) {
            return DEFAULT_MINUTES;
        }
    }

    public static int hour(int minutes) {
        return minutes / 60;
    }

    public static int minute(int minutes) {
        return minutes % 60;
    }
}
