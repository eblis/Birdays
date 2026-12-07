package com.eblis.whenwasit.ui.settings

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.eblis.whenwasit.R
import com.eblis.whenwasit.ads.Consent
import com.eblis.whenwasit.ads.RewardedAds
import com.eblis.whenwasit.appContainer
import com.eblis.whenwasit.data.backup.BackupXml
import com.eblis.whenwasit.data.contacts.ContactActions

/** The system file picker can be missing on some devices. */
private fun launchPicker(context: Context, launch: () -> Unit) {
    try {
        launch()
    } catch (ex: android.content.ActivityNotFoundException) {
        android.widget.Toast.makeText(context, R.string.recover_records_error, android.widget.Toast.LENGTH_LONG).show()
    }
}

@Composable
fun SettingsRoute(onBack: () -> Unit, onOpenHelp: () -> Unit, onOpenLicenses: () -> Unit) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val activity = LocalActivity.current
    val container = context.appContainer
    val viewModel: SettingsViewModel = viewModel(factory = viewModelFactory { initializer { SettingsViewModel(container) } })
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var offerAd by rememberSaveable { mutableStateOf(false) }
    var batteryAlert by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { message ->
            val text = when (message) {
                SettingsMessage.ImportStarted -> resources.getString(R.string.loading_contacts)
                is SettingsMessage.Imported -> resources.getString(if (message.success) R.string.contacts_uploaded else R.string.loading_contacts_error)
                is SettingsMessage.Exported -> message.fileName?.let { resources.getString(R.string.backup_saved, it) } ?: resources.getString(R.string.backup_failed)
                is SettingsMessage.Restored -> resources.getString(if (message.success) R.string.records_recovered else R.string.recover_failed)
                SettingsMessage.CheckDone -> "Check finished"
            }
            snackbar.showSnackbar(text)
        }
    }

    // Warn once (until "do not show again") when battery optimization may delay notifications
    LaunchedEffect(settings?.hideBatteryOptimizationAlert) {
        val current = settings ?: return@LaunchedEffect
        val power = context.getSystemService(PowerManager::class.java)
        if (!current.hideBatteryOptimizationAlert && !power.isIgnoringBatteryOptimizations(context.packageName)) batteryAlert = true
    }

    val ringtonePicker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val uri = result.data?.let { data ->
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    data.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    data.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
                }
            }
            // no uri means "None" (silent)
            viewModel.setRingtone(uri?.toString().orEmpty())
        }
    }
    val exportPicker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(BackupXml.MIME_TYPE)) { uri ->
        uri?.let(viewModel::export)
    }
    val restorePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(viewModel::restore)
    }
    val contactsPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) viewModel.importContacts()
    }

    val actions = object : SettingsActions {
        override fun pickRingtone(current: String) {
            val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER)
                .putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_NOTIFICATION or RingtoneManager.TYPE_RINGTONE)
                .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, true)
                .putExtra(RingtoneManager.EXTRA_RINGTONE_DEFAULT_URI, Settings.System.DEFAULT_NOTIFICATION_URI)
                .putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, current.takeIf { it.isNotEmpty() }?.let(Uri::parse))
            ringtonePicker.launch(intent)
        }

        override fun ringtoneTitle(uri: String): String =
            runCatching { RingtoneManager.getRingtone(context, Uri.parse(uri))?.getTitle(context) }
                .getOrNull().orEmpty()

        override fun openHelp() = onOpenHelp()

        override fun importContacts() {
            if (container.contactsImporter.hasPermission()) viewModel.importContacts()
            else contactsPermission.launch(Manifest.permission.READ_CONTACTS)
        }

        override fun exportBackup() = launchPicker(context) { exportPicker.launch(BackupXml.fileName()) }
        override fun restoreBackup() = launchPicker(context) { restorePicker.launch(BackupXml.OPEN_MIME_TYPES) }
        override fun rateApp() = ContactActions.openBrowser(context, resources.getString(R.string.play_market_app_link))

        override fun shareApp() {
            val text = resources.getString(R.string.share_text) + resources.getString(R.string.play_market_app_link)
            context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), null))
        }

        override fun offerRewardedAd() {
            // only when ads may be shown at all
            if (Consent.canRequestAds.value) offerAd = true
        }

        override fun openUrl(url: String) = ContactActions.openBrowser(context, url)
        override fun openLicenses() = onOpenLicenses()
        override fun resetAdConsent() {
            activity?.let(Consent::resetAndAskAgain)
        }

        override fun showPrivacyOptions() {
            activity?.let(Consent::showPrivacyOptions)
        }

        override fun runCheckNow() {
            viewModel.runCheckNow(context.applicationContext)
        }
    }

    val privacyOptionsRequired by Consent.privacyOptionsRequired.collectAsStateWithLifecycle()
    settings?.let { SettingsScreen(it, viewModel, actions, snackbar, onBack = onBack, privacyOptionsRequired = privacyOptionsRequired) }

    // Rewarded ads must be opt-in: ask first, and turning ads off doesn't depend on the answer
    if (offerAd) {
        AlertDialog(
            onDismissRequest = { offerAd = false },
            title = { Text(stringResource(R.string.about_ad_title)) },
            text = { Text(stringResource(R.string.about_ad_summary)) },
            confirmButton = {
                TextButton(onClick = {
                    offerAd = false
                    activity?.let { RewardedAds.loadAndShow(it) }
                }) { Text(stringResource(R.string.show_button)) }
            },
            dismissButton = { TextButton(onClick = { offerAd = false }) { Text(stringResource(R.string.later)) } },
        )
    }

    if (batteryAlert) {
        var doNotShow by remember { mutableStateOf(false) }
        val close = {
            if (doNotShow) viewModel.hideBatteryAlert()
            batteryAlert = false
        }
        AlertDialog(
            onDismissRequest = close,
            title = { Text(stringResource(R.string.optimization_enabled)) },
            text = {
                Column(Modifier.heightIn(max = 400.dp).verticalScroll(rememberScrollState())) {
                    Text(stringResource(R.string.optimization_description).trim())
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = doNotShow, onCheckedChange = { doNotShow = it })
                        Text(stringResource(R.string.do_not_show_again))
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    close()
                    try {
                        context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                    } catch (ex: android.content.ActivityNotFoundException) {
                        // some devices don't have this screen; the Help page explains the alternatives
                    }
                }) { Text(stringResource(R.string.disable_button)) }
            },
            dismissButton = { TextButton(onClick = close) { Text(stringResource(R.string.cancel_button)) } },
        )
    }
}
