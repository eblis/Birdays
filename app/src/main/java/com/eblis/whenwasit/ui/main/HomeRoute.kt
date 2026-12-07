package com.eblis.whenwasit.ui.main

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.eblis.whenwasit.AppContainer
import com.eblis.whenwasit.R
import com.eblis.whenwasit.ads.Consent
import com.eblis.whenwasit.appContainer
import com.eblis.whenwasit.data.famous.FamousPeople
import com.eblis.whenwasit.data.model.Person
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

@Composable
fun HomeRoute(onOpenPerson: (Person) -> Unit, onAddPerson: () -> Unit, onOpenSettings: () -> Unit) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val container = context.appContainer
    val viewModel: MainViewModel = viewModel(factory = viewModelFactory {
        initializer {
            MainViewModel(container.repository, container.settings, { FamousPeople.bornOn(context.applicationContext, it) }, container.appScope)
        }
    })
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    LifecycleResumeEffect(Unit) {
        viewModel.refreshDay()
        onPauseOrDispose {}
    }

    // First launch: import contacts, then ask for notifications (one prompt at a time)
    val notificationsPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    val askForNotifications = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationsPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    val contactsPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        scope.launch {
            if (granted) {
                importContacts(context, container, snackbar, scope)
            } else {
                val result = snackbar.showSnackbar(
                    resources.getString(R.string.permission_required), resources.getString(R.string.snackbar_allow_text), duration = SnackbarDuration.Long,
                )
                if (result == SnackbarResult.ActionPerformed) {
                    context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}")))
                }
            }
            askForNotifications()
        }
    }
    LaunchedEffect(Unit) {
        if (!container.settings.current().contactsImported) {
            if (container.contactsImporter.hasPermission()) {
                importContacts(context, container, snackbar, scope)
                askForNotifications()
            } else {
                contactsPermission.launch(Manifest.permission.READ_CONTACTS)
            }
        } else {
            askForNotifications()
        }
    }

    val canRequestAds by Consent.canRequestAds.collectAsStateWithLifecycle()
    MainScreen(
        state = state.copy(bannerAds = state.bannerAds && canRequestAds),
        snackbarHostState = snackbar,
        onQueryChange = viewModel::setQuery,
        onOpenPerson = onOpenPerson,
        onAddPerson = onAddPerson,
        onOpenSettings = onOpenSettings,
        onDelete = { person ->
            viewModel.hide(person.id)
            scope.launch {
                snackbar.showDeleted(
                    resources.getString(R.string.record_deleted), resources.getString(R.string.undo),
                    onUndo = { viewModel.undoDelete(person.id) },
                    onConfirm = { viewModel.confirmDelete(person.id) },
                )
            }
        },
    )
}

private suspend fun importContacts(context: Context, container: AppContainer, snackbar: SnackbarHostState, scope: CoroutineScope) {
    val progress = scope.launch { snackbar.showSnackbar(context.getString(R.string.loading_contacts), duration = SnackbarDuration.Indefinite) }
    val result = runCatching { container.contactsImporter.importAll() }
    progress.cancel()
    container.settings.setContactsImported(true)
    snackbar.showSnackbar(context.getString(if (result.isSuccess) R.string.contacts_uploaded else R.string.loading_contacts_error))
}
