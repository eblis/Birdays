package com.eblis.whenwasit.ui.edit

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.eblis.whenwasit.R
import com.eblis.whenwasit.data.db.toEpochMillisUtc
import com.eblis.whenwasit.data.model.Person
import com.eblis.whenwasit.ui.format.DateFormats
import java.time.Instant
import java.time.ZoneOffset

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditScreen(
    form: EditForm,
    categories: List<String>,
    onBack: () -> Unit,
    onChange: ((EditForm) -> EditForm) -> Unit,
    onNameChange: (String) -> Unit,
    onPickContact: () -> Unit,
    onSave: () -> Unit,
) {
    var pickingDate by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(if (form.isNew) R.string.new_record else R.string.editing_label)) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null) } },
                actions = {
                    IconButton(onClick = onSave, enabled = form.canSave()) {
                        Icon(Icons.Default.Check, contentDescription = stringResource(R.string.ok_button))
                    }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (form.isNew) {
                OutlinedButton(onClick = onPickContact, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.Person, contentDescription = null)
                    Text(stringResource(R.string.add_from_contacts), modifier = Modifier.padding(start = 8.dp))
                }
                Text(stringResource(R.string.add_contacts_recommendation), style = MaterialTheme.typography.bodySmall)
            }

            OutlinedTextField(
                value = form.name,
                onValueChange = onNameChange,
                label = { Text(stringResource(R.string.name)) },
                isError = form.nameError,
                supportingText = if (form.nameError) ({ Text(stringResource(R.string.error_hint)) }) else null,
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            ClickableField(
                value = form.date?.let { DateFormats.forPerson(it, form.yearUnknown) }.orEmpty(),
                label = stringResource(R.string.pick_date),
                isError = form.dateError(),
                supportingText = if (form.dateError()) stringResource(R.string.wrong_date) else null,
                onClick = { pickingDate = true },
            )
            // the whole row toggles, not just the box
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .toggleable(value = form.yearUnknown, role = Role.Checkbox) { checked -> onChange { it.copy(yearUnknown = checked) } }
                    .padding(vertical = 4.dp),
            ) {
                Checkbox(checked = form.yearUnknown, onCheckedChange = null)
                Text(stringResource(R.string.year_unknown), modifier = Modifier.padding(start = 8.dp))
            }

            OutlinedTextField(
                value = form.phone,
                onValueChange = { value -> onChange { it.copy(phone = value) } },
                label = { Text(stringResource(R.string.phone_number)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = form.email,
                onValueChange = { value -> onChange { it.copy(email = value) } },
                label = { Text(stringResource(R.string.email)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = form.label,
                onValueChange = { value -> onChange { it.copy(label = value) } },
                label = { Text(stringResource(R.string.anniversary_type)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            CategoryField(form.category, categories) { value -> onChange { it.copy(category = value) } }
        }
    }

    if (pickingDate) {
        val yearUnknown = form.yearUnknown
        val today = java.time.LocalDate.now()
        val state = rememberDatePickerState(
            initialSelectedDateMillis = (form.dateToSave() ?: if (yearUnknown) today.withYear(Person.DEFAULT_YEAR) else today).toEpochMillisUtc(),
            // without a known year only the placeholder year (a leap year, so Feb 29 works) can be picked
            yearRange = if (yearUnknown) Person.DEFAULT_YEAR..Person.DEFAULT_YEAR else DatePickerDefaults.YearRange,
            selectableDates = object : SelectableDates {
                override fun isSelectableYear(year: Int) = yearUnknown || year <= today.year
            },
        )
        // without a known year, the header and the selected date are shown as month and day only
        val formatter = remember(yearUnknown) {
            if (yearUnknown) {
                DatePickerDefaults.dateFormatter(
                    yearSelectionSkeleton = "MMMM",
                    selectedDateSkeleton = "MMMd",
                    selectedDateDescriptionSkeleton = "MMMMd",
                )
            } else {
                DatePickerDefaults.dateFormatter()
            }
        }
        DatePickerDialog(
            onDismissRequest = { pickingDate = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { millis ->
                        val picked = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                        onChange { it.copy(date = picked) }
                    }
                    pickingDate = false
                }) { Text(stringResource(R.string.ok_button)) }
            },
            dismissButton = { TextButton(onClick = { pickingDate = false }) { Text(stringResource(R.string.cancel_button)) } },
        ) {
            DatePicker(state = state, dateFormatter = formatter)
        }
    }
}

/** A read-only text field that opens a picker when tapped. */
@Composable
private fun ClickableField(value: String, label: String, isError: Boolean, supportingText: String?, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    LaunchedEffect(interaction) {
        interaction.interactions.collect { if (it is PressInteraction.Release) onClick() }
    }
    OutlinedTextField(
        value = value,
        onValueChange = {},
        readOnly = true,
        label = { Text(label) },
        isError = isError,
        supportingText = supportingText?.let { { Text(it) } },
        interactionSource = interaction,
        modifier = Modifier.fillMaxWidth(),
    )
}

/** Free text with suggestions from the categories already in use. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CategoryField(value: String, categories: List<String>, onValueChange: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val suggestions = categories.filter { it.contains(value, ignoreCase = true) && !it.equals(value, ignoreCase = true) }
    ExposedDropdownMenuBox(expanded = expanded && suggestions.isNotEmpty(), onExpandedChange = { expanded = it }) {
        OutlinedTextField(
            value = value,
            onValueChange = { onValueChange(it); expanded = true },
            label = { Text(stringResource(R.string.contact_category)) },
            singleLine = true,
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded && suggestions.isNotEmpty()) },
            modifier = Modifier.fillMaxWidth().menuAnchor(ExposedDropdownMenuAnchorType.PrimaryEditable),
        )
        ExposedDropdownMenu(expanded = expanded && suggestions.isNotEmpty(), onDismissRequest = { expanded = false }) {
            suggestions.forEach { category ->
                DropdownMenuItem(text = { Text(category) }, onClick = { onValueChange(category); expanded = false })
            }
        }
    }
}
