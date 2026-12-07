package com.eblis.whenwasit.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.eblis.whenwasit.BuildConfig
import com.eblis.whenwasit.R
import com.eblis.whenwasit.data.model.DisplayedAge
import com.eblis.whenwasit.data.settings.Settings
import com.eblis.whenwasit.data.settings.StartPage
import com.eblis.whenwasit.data.settings.ThemeMode
import com.eblis.whenwasit.utils.NotificationTime

/** Actions that need the activity (pickers, other screens, links). */
interface SettingsActions {
    fun pickRingtone(current: String)
    fun ringtoneTitle(uri: String): String
    fun openHelp()
    fun importContacts()
    fun exportBackup()
    fun restoreBackup()
    fun rateApp()
    fun shareApp()
    fun offerRewardedAd()
    fun openUrl(url: String)
    fun openLicenses()

    /** Debug builds only. */
    fun runCheckNow()

    /** Debug builds only: forget the ad consent answer and show the form again. */
    fun resetAdConsent()

    /** Ad consent choices (only offered where required). */
    fun showPrivacyOptions()
}

private enum class Dialog { TIME, REMINDERS, THEME, START_PAGE, AGE }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settings: Settings,
    viewModel: SettingsViewModel,
    actions: SettingsActions,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
    privacyOptionsRequired: Boolean = false,
) {
    val context = LocalContext.current
    var dialog by rememberSaveable { mutableStateOf<Dialog?>(null) }
    val reminderLabels = stringArrayResource(R.array.additional_notification_entries)
    val reminderValues = stringArrayResource(R.array.additional_notification_entry_values).map(String::toInt)
    val startPages = stringArrayResource(R.array.start_page_entries)
    val ages = stringArrayResource(R.array.displayed_age_entries)
    // labels are listed in the order CURRENT, TURNING, FUTURE
    val ageOrder = listOf(DisplayedAge.CURRENT, DisplayedAge.TURNING, DisplayedAge.FUTURE)
    val themes = listOf(R.string.theme_system, R.string.theme_light, R.string.theme_dark).map { stringResource(it) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.action_settings)) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null) } },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        LazyColumn(Modifier.padding(padding).fillMaxSize()) {
            item { Category(R.string.notifications) }
            item {
                SwitchItem(stringResource(R.string.notifications), stringResource(R.string.allow_notification), settings.notificationsEnabled, viewModel::setNotificationsEnabled)
            }
            item {
                Item(stringResource(R.string.notifications_time), formatTime(settings.notificationMinutes), settings.notificationsEnabled) { dialog = Dialog.TIME }
            }
            item {
                val summary = reminderValues.indices.filter { reminderValues[it] in settings.additionalReminderDays }
                    .joinToString { reminderLabels[it] }.ifEmpty { stringResource(R.string.never) }
                Item(stringResource(R.string.additional_notification), summary, settings.notificationsEnabled) { dialog = Dialog.REMINDERS }
            }
            item {
                val tone = if (settings.ringtone.isEmpty()) stringResource(R.string.silent) else actions.ringtoneTitle(settings.ringtone)
                Item(stringResource(R.string.notification_tone), tone, settings.notificationsEnabled) { actions.pickRingtone(settings.ringtone) }
            }
            item { Item(stringResource(R.string.help), stringResource(R.string.tap_here)) { actions.openHelp() } }

            item { Category(R.string.sync_and_backup) }
            item {
                SwitchItem(
                    stringResource(R.string.automatic_contacts_import_title),
                    stringResource(if (settings.automaticImport) R.string.contacts_import_enabled_summary else R.string.contacts_import_disabled_summary),
                    settings.automaticImport, { viewModel.setAutomaticImport(it, context) },
                )
            }
            item { Item(stringResource(R.string.contacts_import_title), stringResource(R.string.contacts_import_summary)) { actions.importContacts() } }
            item { Item(stringResource(R.string.export_records), stringResource(R.string.export_records_summary)) { actions.exportBackup() } }
            item { Item(stringResource(R.string.recover_records), stringResource(R.string.recover_records_summary)) { actions.restoreBackup() } }

            item { Category(R.string.general) }
            item { Item(stringResource(R.string.theme), themes[settings.themeMode.ordinal]) { dialog = Dialog.THEME } }
            item { Item(stringResource(R.string.start_page), startPages[settings.startPage.ordinal]) { dialog = Dialog.START_PAGE } }
            item { Item(stringResource(R.string.displayed_age), ages[ageOrder.indexOf(settings.displayedAge)]) { dialog = Dialog.AGE } }
            item { Item(stringResource(R.string.rate_app), null) { actions.rateApp() } }
            item { Item(stringResource(R.string.share_app), null) { actions.shareApp() } }

            item { Category(R.string.advertising) }
            item { Item(stringResource(R.string.about_ad_title), stringResource(R.string.about_ad_summary), enabled = true, onClick = null) }
            item {
                SwitchItem(stringResource(R.string.ad_interstitial_title), stringResource(R.string.ad_interstitial_summary), settings.interstitialAds) {
                    viewModel.setInterstitialAds(it)
                    if (!it) actions.offerRewardedAd()
                }
            }
            if (privacyOptionsRequired) {
                item { Item(stringResource(R.string.privacy_choices), null) { actions.showPrivacyOptions() } }
            }
            item {
                SwitchItem(stringResource(R.string.ad_banner), null, settings.bannerAds) {
                    viewModel.setBannerAds(it)
                    if (!it) actions.offerRewardedAd()
                }
            }

            item { Category(R.string.about_app) }
            item {
                val url = stringResource(R.string.github_url)
                Item(stringResource(R.string.menu_github), null) { actions.openUrl(url) }
            }
            item {
                val url = stringResource(R.string.privacy_policy_link)
                Item(stringResource(R.string.privacy_policy), null) { actions.openUrl(url) }
            }
            item { Item(stringResource(R.string.software_licenses), null) { actions.openLicenses() } }
            item { Item(stringResource(R.string.build_version), stringResource(R.string.version_name), enabled = true, onClick = null) }

            // Not translated: debug builds only, removed from release builds
            if (BuildConfig.DEBUG) {
                item { Category("Debug") }
                item { Item("Run check now", "Contacts import (if enabled), then the daily notification check") { actions.runCheckNow() } }
                item { Item("Reset ad consent", "Shows the consent form again (debug builds act as if in the EU)") { actions.resetAdConsent() } }
            }
        }
    }

    when (dialog) {
        Dialog.TIME -> TimeDialog(settings.notificationMinutes, onDismiss = { dialog = null }) {
            viewModel.setNotificationMinutes(it)
            dialog = null
        }
        Dialog.REMINDERS -> MultiChoiceDialog(
            stringResource(R.string.additional_notification), reminderLabels.toList(),
            reminderValues.indices.filter { reminderValues[it] in settings.additionalReminderDays }.toSet(),
            onDismiss = { dialog = null },
        ) { selected ->
            viewModel.setReminderDays(selected.map { reminderValues[it] }.toSet())
            dialog = null
        }
        Dialog.THEME -> SingleChoiceDialog(stringResource(R.string.theme), themes, settings.themeMode.ordinal, { dialog = null }) {
            viewModel.setThemeMode(ThemeMode.entries[it])
            dialog = null
        }
        Dialog.START_PAGE -> SingleChoiceDialog(stringResource(R.string.start_page), startPages.toList(), settings.startPage.ordinal, { dialog = null }) {
            viewModel.setStartPage(StartPage.entries[it])
            dialog = null
        }
        Dialog.AGE -> SingleChoiceDialog(stringResource(R.string.displayed_age), ages.toList(), ageOrder.indexOf(settings.displayedAge), { dialog = null }) {
            viewModel.setDisplayedAge(ageOrder[it])
            dialog = null
        }
        null -> Unit
    }
}

/** Uses the device's 12/24-hour setting, like the time picker does. */
@Composable
private fun formatTime(minutes: Int): String {
    val context = LocalContext.current
    val calendar = java.util.Calendar.getInstance().apply {
        set(java.util.Calendar.HOUR_OF_DAY, NotificationTime.hour(minutes))
        set(java.util.Calendar.MINUTE, NotificationTime.minute(minutes))
    }
    return android.text.format.DateFormat.getTimeFormat(context).format(calendar.time)
}

@Composable
private fun Category(titleRes: Int) = Category(stringResource(titleRes))

@Composable
private fun Category(title: String) {
    Text(
        title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 4.dp),
    )
}

@Composable
private fun Item(title: String, summary: String?, enabled: Boolean = true, onClick: (() -> Unit)?) {
    val alpha = if (enabled) 1f else 0.38f
    ListItem(
        content = { Text(title, color = MaterialTheme.colorScheme.onSurface.copy(alpha = alpha)) },
        supportingContent = summary?.let { { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = alpha)) } },
        modifier = if (onClick != null) Modifier.clickable(enabled = enabled, onClick = onClick) else Modifier,
    )
}

@Composable
private fun SwitchItem(title: String, summary: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    ListItem(
        content = { Text(title) },
        supportingContent = summary?.let { { Text(it) } },
        trailingContent = { Switch(checked = checked, onCheckedChange = null) },
        modifier = Modifier.toggleable(value = checked, role = Role.Switch, onValueChange = onChange),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeDialog(minutes: Int, onDismiss: () -> Unit, onConfirm: (Int) -> Unit) {
    val context = LocalContext.current
    val state = rememberTimePickerState(
        initialHour = NotificationTime.hour(minutes),
        initialMinute = NotificationTime.minute(minutes),
        is24Hour = android.text.format.DateFormat.is24HourFormat(context),
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.notifications_time)) },
        text = { TimePicker(state = state) },
        confirmButton = { TextButton(onClick = { onConfirm(state.hour * 60 + state.minute) }) { Text(stringResource(R.string.ok_button)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel_button)) } },
    )
}

@Composable
private fun SingleChoiceDialog(title: String, options: List<String>, selected: Int, onDismiss: () -> Unit, onSelect: (Int) -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                options.forEachIndexed { index, option ->
                    Row(
                        Modifier.fillMaxWidth().selectable(index == selected, role = Role.RadioButton) { onSelect(index) }.padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = index == selected, onClick = null)
                        Text(option, modifier = Modifier.padding(start = 16.dp))
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel_button)) } },
    )
}

@Composable
private fun MultiChoiceDialog(title: String, options: List<String>, initial: Set<Int>, onDismiss: () -> Unit, onConfirm: (Set<Int>) -> Unit) {
    var selected by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                options.forEachIndexed { index, option ->
                    val checked = index in selected
                    Row(
                        Modifier.fillMaxWidth()
                            .toggleable(checked, role = Role.Checkbox) { selected = if (it) selected + index else selected - index }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(checked = checked, onCheckedChange = null)
                        Text(option, modifier = Modifier.padding(start = 16.dp))
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(selected) }) { Text(stringResource(R.string.ok_button)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel_button)) } },
    )
}
