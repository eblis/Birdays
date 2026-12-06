package com.eblis.whenwasit.ui.info

import android.content.ActivityNotFoundException
import android.content.Context
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.fromHtml
import androidx.compose.ui.unit.dp
import com.eblis.whenwasit.R
import com.eblis.whenwasit.appContainer
import com.eblis.whenwasit.ui.components.SectionCard

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun InfoScaffold(title: String, onBack: () -> Unit, snackbar: SnackbarHostState? = null, content: @Composable ColumnScope.() -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null) } },
            )
        },
        snackbarHost = { snackbar?.let { SnackbarHost(it) } },
    ) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            content = content,
        )
    }
}

/** What to do when notifications don't arrive (battery savers, manufacturer settings). */
@Composable
fun HelpRoute(onBack: () -> Unit) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val settings = context.appContainer.settings
    // the device-specific tip is offered once, for the manufacturers it applies to
    val tip = remember {
        when (Build.MANUFACTURER.lowercase()) {
            "huawei" -> R.string.huawei_header to R.string.huawei_description
            "samsung" -> R.string.samsung_header to R.string.samsung_description
            "xiaomi" -> R.string.xiaomi_header to R.string.xiaomi_description
            else -> null
        }
    }
    val snackbar = remember { SnackbarHostState() }
    var shownTip by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    LaunchedEffect(Unit) {
        if (tip != null && !settings.current().manufacturerHelpShown) {
            val result = snackbar.showSnackbar(resources.getString(tip.first), resources.getString(R.string.show_button), duration = SnackbarDuration.Indefinite)
            if (result == SnackbarResult.ActionPerformed) {
                shownTip = tip
                settings.setManufacturerHelpShown(true)
            }
        }
    }

    InfoScaffold(stringResource(R.string.help), onBack, snackbar) {
        Text(stringResource(R.string.help_header), style = MaterialTheme.typography.titleLarge)
        Text(stringResource(R.string.help_description))
        Text(stringResource(R.string.help_delay_text))
        OutlinedButton(onClick = { openBatteryOptimization(context) }, Modifier.fillMaxWidth()) { Text(stringResource(R.string.help_whitelist)) }
        OutlinedButton(onClick = { context.startActivity(Intent(Settings.ACTION_SETTINGS)) }, Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.help_settings))
        }
        listOf(
            R.string.huawei_header to R.string.huawei_description,
            R.string.samsung_header to R.string.samsung_description,
            R.string.xiaomi_header to R.string.xiaomi_description,
        ).forEach { (header, description) ->
            SectionCard(stringResource(header)) { Text(stringResource(description)) }
        }
        Text(stringResource(R.string.help_email_description))
        OutlinedButton(onClick = { sendEmail(context) }, Modifier.fillMaxWidth()) { Text(stringResource(R.string.send_email)) }
    }

    shownTip?.let { (header, description) ->
        AlertDialog(
            onDismissRequest = { shownTip = null },
            title = { Text(stringResource(header)) },
            text = { Text(stringResource(description)) },
            confirmButton = { TextButton(onClick = { shownTip = null }) { Text(stringResource(R.string.ok_button)) } },
        )
    }
}

private fun openBatteryOptimization(context: Context) {
    try {
        context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
    } catch (ex: ActivityNotFoundException) {
        Toast.makeText(context, R.string.help_whitelist_error, Toast.LENGTH_LONG).show()
    }
}

private fun sendEmail(context: Context) {
    val email = context.getString(R.string.birdays_email)
    val subject = "${Build.MANUFACTURER}/${Build.MODEL}/${Build.VERSION.SDK_INT}/${context.getString(R.string.version_name)}"
    try {
        context.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$email")).putExtra(Intent.EXTRA_SUBJECT, subject))
    } catch (ex: ActivityNotFoundException) {
        Toast.makeText(context, R.string.open_contacts_error, Toast.LENGTH_SHORT).show()
    }
}

/** Credits for icons and the open source libraries the app ships. */
@Composable
fun LicensesRoute(onBack: () -> Unit) {
    InfoScaffold(stringResource(R.string.licenses), onBack) {
        SectionCard(stringResource(R.string.icons)) {
            Text(stringResource(R.string.icons_copyright), style = MaterialTheme.typography.bodySmall)
            Text(AnnotatedString.fromHtml(stringResource(R.string.icons_text)))
        }
    }
}
