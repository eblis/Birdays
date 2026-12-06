package com.eblis.whenwasit.ui.edit

import android.Manifest
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.eblis.whenwasit.R
import com.eblis.whenwasit.appContainer

/** Adds a person ([recordId] = 0) or edits one; [onClose] leaves the screen. */
@Composable
fun EditRoute(recordId: Long, onClose: () -> Unit) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val container = context.appContainer
    val viewModel: EditViewModel = viewModel(factory = viewModelFactory {
        initializer {
            EditViewModel(
                recordId, container.repository, container.contactsImporter, resources.getString(R.string.birthday),
                listOf(resources.getString(R.string.friends), resources.getString(R.string.family)),
            )
        }
    })
    val form by viewModel.form.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val missing by viewModel.missing.collectAsStateWithLifecycle()

    LaunchedEffect(missing) {
        if (missing) {
            Toast.makeText(context, R.string.record_not_found, Toast.LENGTH_SHORT).show()
            onClose()
        }
    }

    val pickContact = rememberLauncherForActivityResult(ActivityResultContracts.PickContact()) { uri ->
        uri?.let(viewModel::fillFromContact)
    }
    // phone and email are read from Contacts, which needs the permission
    val contactsPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        pickContact.launch(null)
    }

    if (form.loaded) {
        EditScreen(
            form = form,
            categories = categories,
            onBack = onClose,
            onChange = viewModel::update,
            onNameChange = viewModel::setName,
            onPickContact = {
                if (container.contactsImporter.hasPermission()) pickContact.launch(null)
                else contactsPermission.launch(Manifest.permission.READ_CONTACTS)
            },
            onSave = {
                val isNew = form.isNew
                viewModel.save {
                    Toast.makeText(context, if (isNew) R.string.record_added else R.string.record_edited, Toast.LENGTH_SHORT).show()
                    onClose()
                }
            },
        )
    }
}
