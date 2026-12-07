package com.eblis.whenwasit.ui.detail

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.background
import com.eblis.whenwasit.R
import com.eblis.whenwasit.data.contacts.ContactActions
import com.eblis.whenwasit.data.model.AnniversaryType
import com.eblis.whenwasit.data.model.DisplayedAge
import com.eblis.whenwasit.data.model.FamousPerson
import com.eblis.whenwasit.data.model.Person
import com.eblis.whenwasit.domain.BirthdayMath
import com.eblis.whenwasit.domain.Zodiac
import com.eblis.whenwasit.ui.components.SectionCard
import com.eblis.whenwasit.ui.components.rememberContactPhoto
import com.eblis.whenwasit.ui.format.DateFormats
import com.eblis.whenwasit.ui.main.ActionButton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailScreen(
    person: Person,
    displayedAge: DisplayedAge,
    famous: List<FamousPerson>,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val context = LocalContext.current
    val today = LocalDate.now()
    var confirmDelete by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(person.name, color = Color.White) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, tint = Color.White) }
                },
                actions = {
                    IconButton(onClick = onEdit) { Icon(Icons.Default.Edit, stringResource(R.string.editing_label), tint = Color.White) }
                    IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Default.Delete, stringResource(R.string.action_delete), tint = Color.White) }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
            )
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = padding.calculateBottomPadding()),
        ) {
            Header(person)
            Column(Modifier.padding(16.dp).navigationBarsPadding(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                SummaryCard(person, displayedAge, today)
                ContactCard(person)
                if (famous.isNotEmpty()) {
                    SectionCard(stringResource(R.string.born_on_this_day)) {
                        famous.forEachIndexed { index, item ->
                            if (index > 0) HorizontalDivider()
                            Column(Modifier.fillMaxWidth().clickable { ContactActions.searchWeb(context, item.name) }.padding(vertical = 6.dp)) {
                                Text(item.name, style = MaterialTheme.typography.bodyLarge)
                                Text(DateFormats.full(item.date), style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            text = { Text(stringResource(R.string.delete_record_text) + person.name + "?") },
            confirmButton = { TextButton(onClick = { confirmDelete = false; onDelete() }) { Text(stringResource(R.string.ok_button)) } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.cancel_button)) } },
        )
    }
}

/** The contact's photo, or a picture of the season the date is in. Tapping it opens the contact. */
@Composable
private fun Header(person: Person) {
    val context = LocalContext.current
    val photo = rememberContactPhoto(person.contactId, highRes = true)
    val modifier = Modifier
        .fillMaxWidth()
        .aspectRatio(3f / 2f)
        .then(if (person.hasContact) Modifier.clickable { ContactActions.openContact(context, person.contactId!!) } else Modifier)
    Box(modifier) {
        if (photo != null) {
            Image(photo.asImageBitmap(), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } else {
            Image(painterResource(seasonImage(person.date.monthValue)), stringResource(R.string.season_picture), contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
        // keeps the white app bar readable on light pictures
        Box(Modifier.fillMaxWidth().aspectRatio(3f).background(Brush.verticalGradient(listOf(Color(0x99000000), Color.Transparent))))
    }
}

private fun seasonImage(month: Int) = when (month) {
    12, 1, 2 -> R.drawable.img_winter
    in 3..5 -> R.drawable.img_spring
    in 6..8 -> R.drawable.img_summer
    else -> R.drawable.img_autumn
}

@Composable
private fun SummaryCard(person: Person, displayedAge: DisplayedAge, today: LocalDate) {
    val days = BirthdayMath.daysUntilNext(person.date, today)
    SectionCard(person.anniversaryLabel) {
        Text(
            if (days == 0) stringResource(R.string.today) else days.toString(),
            style = MaterialTheme.typography.displaySmall,
        )
        Text(stringResource(R.string.days_left), style = MaterialTheme.typography.bodySmall)
        HorizontalDivider()
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(DateFormats.forPerson(person.date, person.yearUnknown), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            if (!person.yearUnknown) {
                Text(BirthdayMath.age(person.date, displayedAge, today).toString(), style = MaterialTheme.typography.headlineSmall)
            }
        }
        if (!person.yearUnknown) {
            Labeled(stringResource(R.string.days_since_birth), BirthdayMath.daysSince(person.date, today).toString())
        }
        if (person.category.isNotEmpty()) Labeled(stringResource(R.string.contact_category), person.category)
        if (person.anniversaryType == AnniversaryType.BIRTHDAY) {
            val zodiac = Zodiac.of(person.date)
            Row(verticalAlignment = Alignment.CenterVertically) {
                // full-color illustrations: drawn as images, not tinted icons
                Image(painterResource(zodiac.iconRes), contentDescription = null, modifier = Modifier.size(48.dp))
                Spacer(Modifier.width(12.dp))
                Labeled(stringResource(R.string.zodiac_sign), stringResource(zodiac.nameRes))
            }
        }
    }
}

@Composable
private fun Labeled(label: String, value: String) {
    Column {
        Text(value, style = MaterialTheme.typography.bodyLarge)
        Text(label, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun ContactCard(person: Person) {
    val context = LocalContext.current
    val hasWhatsapp by produceState(false, person.id, person.contactId) {
        value = withContext(Dispatchers.IO) { ContactActions.hasWhatsapp(context, person) }
    }
    SectionCard(null) {
        if (person.phoneNumber.isNotEmpty()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Labeled(stringResource(R.string.phone_number), person.phoneNumber)
                Spacer(Modifier.weight(1f))
                ActionButton(Icons.Default.Call, R.string.call, true) { ContactActions.call(context, person.phoneNumber) }
                ActionButton(R.drawable.ic_chat_blue_24dp, R.string.chat, true) { ContactActions.sms(context, person.phoneNumber) }
                ActionButton(R.drawable.ic_whatsapp, R.string.whatsapp, hasWhatsapp) { ContactActions.whatsapp(context, person) }
            }
            HorizontalDivider()
        }
        if (person.email.isNotEmpty()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Labeled(stringResource(R.string.email), person.email)
                Spacer(Modifier.weight(1f))
                ActionButton(Icons.Default.Email, R.string.email, true) { ContactActions.email(context, person.email) }
            }
            HorizontalDivider()
        }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clickable { ContactActions.share(context) }) {
            Text(stringResource(R.string.generic_message), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.padding(12.dp))
        }
    }
}
