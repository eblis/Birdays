package com.eblis.whenwasit.utils;

import org.junit.Test;

import java.util.TimeZone;

import static org.junit.Assert.assertEquals;

public class NotificationTimeTest {

    @Test
    public void minutesAreKeptAsIs() {
        assertEquals(0, NotificationTime.fromStoredValue(0, TimeZone.getTimeZone("UTC")));
        assertEquals(600, NotificationTime.fromStoredValue(600, TimeZone.getTimeZone("UTC")));
        assertEquals(1439, NotificationTime.fromStoredValue(1439, TimeZone.getTimeZone("UTC")));
    }

    @Test
    public void legacyTimestampIsReadInGivenZone() {
        // 1990-06-18 10:00 UTC, the old built-in default
        final long legacy = 645703200000L;
        assertEquals(10 * 60, NotificationTime.fromStoredValue(legacy, TimeZone.getTimeZone("UTC")));
        assertEquals(13 * 60, NotificationTime.fromStoredValue(legacy, TimeZone.getTimeZone("GMT+03:00")));
        assertEquals(5 * 60 + 30, NotificationTime.fromStoredValue(legacy, TimeZone.getTimeZone("GMT-04:30")));
    }

    @Test
    public void hourAndMinuteSplit() {
        assertEquals(9, NotificationTime.hour(9 * 60 + 45));
        assertEquals(45, NotificationTime.minute(9 * 60 + 45));
    }
}
