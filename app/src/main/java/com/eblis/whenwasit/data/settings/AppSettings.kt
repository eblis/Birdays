package com.eblis.whenwasit.data.settings

import android.content.Context
import androidx.datastore.core.DataMigration
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.SharedPreferencesMigration
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.eblis.whenwasit.data.model.DisplayedAge
import com.eblis.whenwasit.domain.BirthdayMath
import com.eblis.whenwasit.utils.NotificationTime
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.util.TimeZone

/** Value of Settings.System.DEFAULT_NOTIFICATION_URI. */
const val DEFAULT_RINGTONE = "content://settings/system/notification_sound"

enum class ThemeMode { SYSTEM, LIGHT, DARK }

enum class StartPage { MONTH, ALL, FAMOUS }

/** All user settings, read from DataStore. */
data class Settings(
    val notificationsEnabled: Boolean = true,
    /** Minutes after midnight. */
    val notificationMinutes: Int = NotificationTime.DEFAULT_MINUTES,
    /** Extra reminders, in days before the date (1, 2, 3, 7, 14, 28). */
    val additionalReminderDays: Set<Int> = emptySet(),
    /** Ringtone uri; empty means silent. Default: the device's notification sound. */
    val ringtone: String = DEFAULT_RINGTONE,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val startPage: StartPage = StartPage.ALL,
    val displayedAge: DisplayedAge = DisplayedAge.CURRENT,
    val automaticImport: Boolean = true,
    val bannerAds: Boolean = true,
    val interstitialAds: Boolean = true,
    val contactsImported: Boolean = false,
    val lastAlarmRun: LocalDate? = null,
    val lastInterstitialShown: LocalDate? = null,
    val hideBatteryOptimizationAlert: Boolean = false,
    val manufacturerHelpShown: Boolean = false,
)

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(
    name = "settings",
    // Copies everything from the old default SharedPreferences on first use (same keys and types),
    // then turns the old notification time format into minutes.
    produceMigrations = { context ->
        listOf(SharedPreferencesMigration(context, context.packageName + "_preferences"), LegacyNotificationTimeMigration)
    },
)

/**
 * Older versions stored the notification time as a full timestamp. Converts it once, in the
 * timezone of the upgrade, to minutes after midnight; after that the time doesn't change when the
 * device's timezone does.
 */
internal object LegacyNotificationTimeMigration : DataMigration<Preferences> {
    private fun legacyValue(prefs: Preferences): Long? =
        prefs[AppSettings.NOTIFICATION_TIME]?.takeIf { it !in 0 until 24 * 60 }

    override suspend fun shouldMigrate(currentData: Preferences) = legacyValue(currentData) != null

    override suspend fun migrate(currentData: Preferences): Preferences {
        val legacy = legacyValue(currentData) ?: return currentData
        return currentData.toMutablePreferences().apply {
            this[AppSettings.NOTIFICATION_TIME] = NotificationTime.fromStoredValue(legacy, TimeZone.getDefault()).toLong()
        }.toPreferences()
    }

    override suspend fun cleanUp() = Unit
}

/**
 * Typed access to settings. Keys are the ones the old preference screens used.
 */
class AppSettings(private val dataStore: DataStore<Preferences>) {

    constructor(context: Context) : this(context.applicationContext.dataStore)

    val settings: Flow<Settings> = dataStore.data.map(::toSettings)

    suspend fun current(): Settings = settings.first()

    suspend fun setNotificationsEnabled(value: Boolean) = edit { it[NOTIFICATIONS] = value }
    suspend fun setNotificationMinutes(minutes: Int) = edit { it[NOTIFICATION_TIME] = minutes.toLong() }
    suspend fun setAdditionalReminderDays(days: Set<Int>) = edit { it[ADDITIONAL] = days.map(Int::toString).toSet() }
    suspend fun setRingtone(uri: String) = edit { it[RINGTONE] = uri }
    suspend fun setThemeMode(mode: ThemeMode) = edit { it[THEME] = mode.name }
    suspend fun setStartPage(page: StartPage) = edit { it[START_PAGE] = page.ordinal.toString() }
    suspend fun setDisplayedAge(age: DisplayedAge) = edit { it[DISPLAYED_AGE] = age.name }
    suspend fun setAutomaticImport(value: Boolean) = edit { it[AUTO_IMPORT] = value }
    suspend fun setBannerAds(value: Boolean) = edit { it[BANNER_ADS] = value }
    suspend fun setInterstitialAds(value: Boolean) = edit { it[INTERSTITIAL_ADS] = value }
    suspend fun setContactsImported(value: Boolean) = edit { it[CONTACTS_IMPORTED] = value }
    suspend fun setLastAlarmRun(day: LocalDate) = edit { it[LAST_ALARM_RUN] = day.toString() }
    suspend fun setLastInterstitialShown(day: LocalDate) = edit { it[LAST_INTERSTITIAL] = day.toString() }
    suspend fun setHideBatteryOptimizationAlert(value: Boolean) = edit { it[HIDE_BATTERY_ALERT] = value }
    suspend fun setManufacturerHelpShown(value: Boolean) = edit { it[MANUFACTURER_HELP_SHOWN] = value }

    private suspend fun edit(block: (MutablePreferences) -> Unit) {
        dataStore.edit(block)
    }

    companion object {
        val NOTIFICATIONS = booleanPreferencesKey("notifications_key")
        val NOTIFICATION_TIME = longPreferencesKey("notification_time_key")
        val ADDITIONAL = stringSetPreferencesKey("additional_notification_key_multi")
        val RINGTONE = stringPreferencesKey("ringtone_key")
        val THEME = stringPreferencesKey("theme_mode_key")
        val NIGHT_MODE = booleanPreferencesKey("night_mode_key")
        val START_PAGE = stringPreferencesKey("start_page_key")
        val DISPLAYED_AGE = stringPreferencesKey("displayed_age_key")
        val AUTO_IMPORT = booleanPreferencesKey("import_contacts_automatically_key")
        val BANNER_ADS = booleanPreferencesKey("ad_banner_key")
        val INTERSTITIAL_ADS = booleanPreferencesKey("ad_interstitial_key")
        val CONTACTS_IMPORTED = booleanPreferencesKey("CONTACTS_UPLOADED")
        val LAST_ALARM_RUN = stringPreferencesKey("last_alarm_execution_date")
        val LAST_INTERSTITIAL = stringPreferencesKey("last_interstitial_date")
        val HIDE_BATTERY_ALERT = booleanPreferencesKey("DO_NOT_SHOW_OPTIMIZATION_ALERT")
        val MANUFACTURER_HELP_SHOWN = booleanPreferencesKey("ALERT_SHOWED")

        internal fun toSettings(prefs: Preferences): Settings {
            val defaults = Settings()
            return Settings(
                notificationsEnabled = prefs[NOTIFICATIONS] ?: defaults.notificationsEnabled,
                // older versions stored a full timestamp; normally converted by LegacyNotificationTimeMigration
                notificationMinutes = prefs[NOTIFICATION_TIME]
                    ?.let { NotificationTime.fromStoredValue(it, TimeZone.getDefault()) }
                    ?: defaults.notificationMinutes,
                additionalReminderDays = prefs[ADDITIONAL].orEmpty().mapNotNull(String::toIntOrNull).toSet(),
                ringtone = prefs[RINGTONE] ?: defaults.ringtone,
                themeMode = prefs[THEME]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
                    // the old switch forced light or dark; without it, follow the system
                    ?: prefs[NIGHT_MODE]?.let { if (it) ThemeMode.DARK else ThemeMode.LIGHT }
                    ?: defaults.themeMode,
                startPage = prefs[START_PAGE]?.toIntOrNull()?.let { StartPage.entries.getOrNull(it) } ?: defaults.startPage,
                displayedAge = BirthdayMath.parseDisplayedAge(prefs[DISPLAYED_AGE]),
                automaticImport = prefs[AUTO_IMPORT] ?: defaults.automaticImport,
                bannerAds = prefs[BANNER_ADS] ?: defaults.bannerAds,
                interstitialAds = prefs[INTERSTITIAL_ADS] ?: defaults.interstitialAds,
                contactsImported = prefs[CONTACTS_IMPORTED] ?: defaults.contactsImported,
                lastAlarmRun = prefs[LAST_ALARM_RUN]?.let { runCatching { LocalDate.parse(it) }.getOrNull() },
                lastInterstitialShown = prefs[LAST_INTERSTITIAL]?.let { runCatching { LocalDate.parse(it) }.getOrNull() },
                hideBatteryOptimizationAlert = prefs[HIDE_BATTERY_ALERT] ?: defaults.hideBatteryOptimizationAlert,
                manufacturerHelpShown = prefs[MANUFACTURER_HELP_SHOWN] ?: defaults.manufacturerHelpShown,
            )
        }
    }
}
