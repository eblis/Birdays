package com.eblis.whenwasit.data

import androidx.datastore.preferences.core.mutablePreferencesOf
import com.eblis.whenwasit.data.model.DisplayedAge
import com.eblis.whenwasit.data.settings.AppSettings
import com.eblis.whenwasit.data.settings.LegacyNotificationTimeMigration
import com.eblis.whenwasit.data.settings.StartPage
import com.eblis.whenwasit.data.settings.ThemeMode
import com.eblis.whenwasit.utils.NotificationTime
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.util.TimeZone

class NotificationTimeTest {

    @Test
    fun minutesAreKeptAsIs() {
        val utc = TimeZone.getTimeZone("UTC")
        assertEquals(0, NotificationTime.fromStoredValue(0, utc))
        assertEquals(600, NotificationTime.fromStoredValue(600, utc))
        assertEquals(1439, NotificationTime.fromStoredValue(1439, utc))
    }

    @Test
    fun legacyTimestampIsReadInGivenZone() {
        // 1990-06-18 10:00 UTC, the old built-in default
        val legacy = 645703200000L
        assertEquals(10 * 60, NotificationTime.fromStoredValue(legacy, TimeZone.getTimeZone("UTC")))
        assertEquals(13 * 60, NotificationTime.fromStoredValue(legacy, TimeZone.getTimeZone("GMT+03:00")))
        assertEquals(5 * 60 + 30, NotificationTime.fromStoredValue(legacy, TimeZone.getTimeZone("GMT-04:30")))
    }

    @Test
    fun hourAndMinute() {
        assertEquals(9, NotificationTime.hour(9 * 60 + 45))
        assertEquals(45, NotificationTime.minute(9 * 60 + 45))
    }
}

/** Values as earlier versions stored them in SharedPreferences (copied to DataStore unchanged). */
class AppSettingsMappingTest {

    @Test
    fun legacyNotificationTimeIsConvertedOnceInTheUpgradeTimezone() = runBlocking {
        val original = TimeZone.getDefault()
        try {
            // 10:00 UTC stored by an old version, upgraded while in GMT+3
            TimeZone.setDefault(TimeZone.getTimeZone("GMT+03:00"))
            val legacy = mutablePreferencesOf(AppSettings.NOTIFICATION_TIME to 645703200000L)
            assertTrue(LegacyNotificationTimeMigration.shouldMigrate(legacy))
            val migrated = LegacyNotificationTimeMigration.migrate(legacy)
            assertFalse(LegacyNotificationTimeMigration.shouldMigrate(migrated))

            // later the user travels: the time stays 13:00
            TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
            assertEquals(13 * 60, AppSettings.toSettings(migrated).notificationMinutes)
        } finally {
            TimeZone.setDefault(original)
        }
    }

    @Test
    fun notificationTimeInMinutesIsNotMigrated() = runBlocking {
        assertFalse(LegacyNotificationTimeMigration.shouldMigrate(mutablePreferencesOf(AppSettings.NOTIFICATION_TIME to 600L)))
        assertFalse(LegacyNotificationTimeMigration.shouldMigrate(mutablePreferencesOf()))
    }

    @Test
    fun defaultsWhenNothingIsStored() {
        val settings = AppSettings.toSettings(mutablePreferencesOf())
        assertTrue(settings.notificationsEnabled)
        assertEquals(NotificationTime.DEFAULT_MINUTES, settings.notificationMinutes)
        assertEquals(ThemeMode.SYSTEM, settings.themeMode)
        assertEquals(StartPage.ALL, settings.startPage)
        assertEquals(DisplayedAge.CURRENT, settings.displayedAge)
        assertTrue(settings.additionalReminderDays.isEmpty())
    }

    @Test
    fun legacyValues() {
        val settings = AppSettings.toSettings(
            mutablePreferencesOf(
                AppSettings.NOTIFICATIONS to false,
                AppSettings.NOTIFICATION_TIME to 9 * 60L + 30,
                AppSettings.ADDITIONAL to setOf("1", "7", "not a number"),
                AppSettings.NIGHT_MODE to true,
                AppSettings.START_PAGE to "0",
                AppSettings.DISPLAYED_AGE to "1",
                AppSettings.LAST_ALARM_RUN to "2026-12-06",
            ),
        )
        assertEquals(false, settings.notificationsEnabled)
        assertEquals(9 * 60 + 30, settings.notificationMinutes)
        assertEquals(setOf(1, 7), settings.additionalReminderDays)
        assertEquals(ThemeMode.DARK, settings.themeMode)
        assertEquals(StartPage.MONTH, settings.startPage)
        assertEquals(DisplayedAge.FUTURE, settings.displayedAge)
        assertEquals(LocalDate.of(2026, 12, 6), settings.lastAlarmRun)
    }

    @Test
    fun nightModeOffMeansLightAndNewThemeWins() {
        assertEquals(ThemeMode.LIGHT, AppSettings.toSettings(mutablePreferencesOf(AppSettings.NIGHT_MODE to false)).themeMode)
        assertEquals(
            ThemeMode.SYSTEM,
            AppSettings.toSettings(mutablePreferencesOf(AppSettings.NIGHT_MODE to true, AppSettings.THEME to "SYSTEM")).themeMode,
        )
    }
}
