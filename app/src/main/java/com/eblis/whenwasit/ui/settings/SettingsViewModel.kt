package com.eblis.whenwasit.ui.settings

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.eblis.whenwasit.AppContainer
import com.eblis.whenwasit.BirdaysApplication
import com.eblis.whenwasit.data.model.DisplayedAge
import com.eblis.whenwasit.data.settings.Settings
import com.eblis.whenwasit.data.settings.StartPage
import com.eblis.whenwasit.data.settings.ThemeMode
import com.eblis.whenwasit.notifications.BackgroundWork
import com.eblis.whenwasit.notifications.BirthdayCheck
import com.eblis.whenwasit.widget.WidgetUpdater
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** One-off results shown as snackbars. */
sealed interface SettingsMessage {
    data object ImportStarted : SettingsMessage
    data class Imported(val success: Boolean) : SettingsMessage
    data class Exported(val fileName: String?) : SettingsMessage
    data class Restored(val success: Boolean) : SettingsMessage

    /** Debug builds only. */
    data object CheckDone : SettingsMessage
}

class SettingsViewModel(private val container: AppContainer) : ViewModel() {

    private val settingsStore = container.settings

    val settings: StateFlow<Settings?> = settingsStore.settings.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val _messages = Channel<SettingsMessage>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    fun setNotificationsEnabled(value: Boolean) = changeAndReschedule { settingsStore.setNotificationsEnabled(value) }
    fun setNotificationMinutes(minutes: Int) = changeAndReschedule { settingsStore.setNotificationMinutes(minutes) }
    fun setReminderDays(days: Set<Int>) = viewModelScope.launch { settingsStore.setAdditionalReminderDays(days) }
    fun setRingtone(uri: String) = viewModelScope.launch { settingsStore.setRingtone(uri) }
    fun setAutomaticImport(value: Boolean, context: android.content.Context) = viewModelScope.launch {
        settingsStore.setAutomaticImport(value)
        BackgroundWork.scheduleContactsImport(context, value)
    }
    fun setStartPage(page: StartPage) = viewModelScope.launch { settingsStore.setStartPage(page) }
    fun setDisplayedAge(age: DisplayedAge) = viewModelScope.launch { settingsStore.setDisplayedAge(age) }
    fun setBannerAds(value: Boolean) = viewModelScope.launch { settingsStore.setBannerAds(value) }
    fun setInterstitialAds(value: Boolean) = viewModelScope.launch { settingsStore.setInterstitialAds(value) }
    fun hideBatteryAlert() = viewModelScope.launch { settingsStore.setHideBatteryOptimizationAlert(true) }

    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch {
        settingsStore.setThemeMode(mode)
        BirdaysApplication.applyTheme(mode)
    }

    fun importContacts() = viewModelScope.launch {
        _messages.send(SettingsMessage.ImportStarted)
        val result = runCatching { container.contactsImporter.importAll() }
        _messages.send(SettingsMessage.Imported(result.getOrNull() != null))
    }

    fun export(uri: Uri) = viewModelScope.launch {
        _messages.send(SettingsMessage.Exported(container.backupManager.export(uri).getOrNull()))
    }

    fun restore(uri: Uri) = viewModelScope.launch {
        _messages.send(SettingsMessage.Restored(container.backupManager.restore(uri).isSuccess))
    }

    /**
     * Debug builds: imports contacts (if enabled) and runs the daily notification check, without
     * marking today's check as done, so the real alarm still fires.
     */
    fun runCheckNow(app: android.content.Context) = viewModelScope.launch {
        if (container.settings.current().automaticImport) {
            try {
                container.contactsImporter.importAll()
            } catch (ex: Exception) {
                android.util.Log.w("WhenWasIt::Debug", "Import failed", ex)
            }
        }
        BirthdayCheck(container) { WidgetUpdater.refresh(app) }.run()
        _messages.send(SettingsMessage.CheckDone)
    }

    private fun changeAndReschedule(change: suspend () -> Unit) = viewModelScope.launch {
        change()
        container.alarmScheduler.schedule(settingsStore.current())
    }
}
