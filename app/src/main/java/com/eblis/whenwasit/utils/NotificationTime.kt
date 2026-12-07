package com.eblis.whenwasit.utils

import java.util.Calendar
import java.util.TimeZone

/**
 * Time of day when birthday notifications are shown, stored as minutes after midnight
 * so it stays the same local time when the device changes timezone.
 *
 * Older versions stored a full timestamp (epoch millis); those are converted on first read.
 */
object NotificationTime {

    const val DEFAULT_MINUTES = 10 * 60
    private const val MINUTES_PER_DAY = 24 * 60

    /**
     * Converts a stored value to minutes after midnight. Values below one day are already in
     * minutes; anything larger is a legacy timestamp, read in the given timezone.
     */
    @JvmStatic
    fun fromStoredValue(value: Long, timeZone: TimeZone): Int {
        if (value in 0 until MINUTES_PER_DAY) {
            return value.toInt()
        }
        val calendar = Calendar.getInstance(timeZone).apply { timeInMillis = value }
        return calendar.get(Calendar.HOUR_OF_DAY) * 60 + calendar.get(Calendar.MINUTE)
    }

    @JvmStatic
    fun hour(minutes: Int): Int = minutes / 60

    @JvmStatic
    fun minute(minutes: Int): Int = minutes % 60
}
