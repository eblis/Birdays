package com.eblis.whenwasit.ui.main

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.eblis.whenwasit.R
import com.eblis.whenwasit.ads.BannerAd
import com.eblis.whenwasit.data.contacts.ContactActions
import com.eblis.whenwasit.data.model.DisplayedAge
import com.eblis.whenwasit.data.model.FamousPerson
import com.eblis.whenwasit.data.model.Person
import com.eblis.whenwasit.domain.BirthdayMath
import com.eblis.whenwasit.ui.components.AgeBadge
import com.eblis.whenwasit.ui.components.ContactAvatar
import com.eblis.whenwasit.ui.components.contentColorOn
import com.eblis.whenwasit.ui.components.daysLeftColor
import com.eblis.whenwasit.ui.format.DateFormats
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

private const val PAGE_MONTH = 0
private const val PAGE_FAMOUS = 2

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    state: MainUiState,
    snackbarHostState: SnackbarHostState,
    onQueryChange: (String) -> Unit,
    onOpenPerson: (Person) -> Unit,
    onAddPerson: () -> Unit,
    onOpenSettings: () -> Unit,
    onDelete: (Person) -> Unit,
) {
    val pagerState = rememberPagerState(initialPage = state.startPage.ordinal) { 3 }
    val scope = rememberCoroutineScope()
    var searching by rememberSaveable { mutableStateOf(state.query.isNotEmpty()) }
    var startPageApplied by rememberSaveable { mutableStateOf(false) }
    var toDelete by remember { mutableStateOf<Person?>(null) }

    // the start page comes from settings, which load after the first frame
    LaunchedEffect(state.loaded) {
        if (state.loaded && !startPageApplied) {
            pagerState.scrollToPage(state.startPage.ordinal)
            startPageApplied = true
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    if (searching) {
                        TextField(
                            value = state.query,
                            onValueChange = onQueryChange,
                            singleLine = true,
                            placeholder = { Text(stringResource(R.string.search)) },
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = Color.Transparent,
                                unfocusedContainerColor = Color.Transparent,
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    } else {
                        Text(stringResource(R.string.app_name))
                    }
                },
                actions = {
                    if (pagerState.currentPage != PAGE_FAMOUS) {
                        if (searching) {
                            IconButton(onClick = { searching = false; onQueryChange("") }) {
                                Icon(Icons.Default.Close, contentDescription = stringResource(R.string.cancel_button))
                            }
                        } else {
                            IconButton(onClick = { searching = true }) {
                                Icon(Icons.Default.Search, contentDescription = stringResource(R.string.search))
                            }
                        }
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Default.Settings, contentDescription = stringResource(R.string.action_settings))
                    }
                },
            )
        },
        floatingActionButton = {
            if (pagerState.currentPage != PAGE_FAMOUS) {
                FloatingActionButton(onClick = onAddPerson) {
                    Icon(Icons.Default.Add, contentDescription = stringResource(R.string.new_record))
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = { if (state.bannerAds) BannerAd() },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            val months = stringArrayResource(R.array.months)
            val titles = listOf(months[state.today.monthValue - 1], stringResource(R.string.all), stringResource(R.string.famous))
            PrimaryTabRow(selectedTabIndex = pagerState.currentPage) {
                titles.forEachIndexed { index, title ->
                    Tab(
                        selected = pagerState.currentPage == index,
                        onClick = { scope.launch { pagerState.animateScrollToPage(index) } },
                        text = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    )
                }
            }
            HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { page ->
                when (page) {
                    PAGE_MONTH -> MonthTab(state.month, state.today, onOpenPerson)
                    PAGE_FAMOUS -> FamousTab(state.famous)
                    else -> AllTab(state.all, state.today, state.displayedAge, state.loaded, onOpenPerson) { toDelete = it }
                }
            }
        }
    }

    toDelete?.let { person ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            text = { Text(stringResource(R.string.delete_record_text) + person.name + "?") },
            confirmButton = {
                TextButton(onClick = { toDelete = null; onDelete(person) }) { Text(stringResource(R.string.ok_button)) }
            },
            dismissButton = {
                TextButton(onClick = { toDelete = null }) { Text(stringResource(R.string.cancel_button)) }
            },
        )
    }
}

/**
 * Shows the "deleted" snackbar; Undo restores the person, otherwise it's deleted for good.
 * Leaving the screen cancels the snackbar; that counts as no Undo too.
 */
suspend fun SnackbarHostState.showDeleted(message: String, undo: String, onUndo: () -> Unit, onConfirm: () -> Unit) {
    val result = try {
        showSnackbar(message, actionLabel = undo, withDismissAction = false)
    } catch (cancelled: CancellationException) {
        onConfirm()
        throw cancelled
    }
    when (result) {
        SnackbarResult.ActionPerformed -> onUndo()
        SnackbarResult.Dismissed -> onConfirm()
    }
}

// --- All ---

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AllTab(
    persons: List<Person>,
    today: LocalDate,
    displayedAge: DisplayedAge,
    loaded: Boolean,
    onOpen: (Person) -> Unit,
    onLongPress: (Person) -> Unit,
) {
    val months = stringArrayResource(R.array.months)
    val byMonth = remember(persons) { persons.groupBy { it.date.monthValue } }
    val listState = rememberLazyListState()
    var scrolled by rememberSaveable { mutableStateOf(false) }

    // open the list at the next upcoming date (each month adds a header row before its persons)
    LaunchedEffect(loaded, persons.isNotEmpty()) {
        if (loaded && persons.isNotEmpty() && !scrolled) {
            val next = persons.minByOrNull { BirthdayMath.daysUntilNext(it.date, today) }
            if (next != null) {
                var index = 0
                for ((month, group) in byMonth) {
                    index++ // header
                    val position = group.indexOf(next)
                    if (position >= 0) {
                        index += position
                        break
                    }
                    index += group.size
                }
                listState.scrollToItem((index - 1).coerceAtLeast(0))
            }
            scrolled = true
        }
    }

    LazyColumn(state = listState, contentPadding = PaddingValues(bottom = 88.dp), modifier = Modifier.fillMaxSize()) {
        byMonth.forEach { (month, group) ->
            stickyHeader(key = "month-$month") {
                Surface(color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        months[month - 1],
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
            }
            items(group, key = { it.id }) { person ->
                PersonRow(person, today, displayedAge, Modifier.combinedClickable(onClick = { onOpen(person) }, onLongClick = { onLongPress(person) }))
                HorizontalDivider()
            }
        }
    }
}

@Composable
private fun PersonRow(person: Person, today: LocalDate, displayedAge: DisplayedAge, modifier: Modifier) {
    val highlight = daysLeftColor(BirthdayMath.daysUntilNext(person.date, today))
    val colors = if (highlight != null) {
        val content = contentColorOn(highlight)
        ListItemDefaults.colors(
            containerColor = highlight, headlineColor = content, supportingColor = content.copy(alpha = 0.8f),
            overlineColor = content.copy(alpha = 0.8f),
        )
    } else {
        ListItemDefaults.colors()
    }
    ListItem(
        modifier = modifier,
        colors = colors,
        leadingContent = { ContactAvatar(person.contactId, 40.dp) },
        overlineContent = { Text(person.anniversaryLabel, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        content = { Text(person.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        supportingContent = { Text(DateFormats.forPerson(person.date, person.yearUnknown)) },
        trailingContent = {
            if (!person.yearUnknown) {
                CompositionLocalProvider(LocalContentColor provides (highlight?.let(::contentColorOn) ?: LocalContentColor.current)) {
                    AgeBadge(BirthdayMath.age(person.date, displayedAge, today))
                }
            }
        },
    )
}

// --- Current month ---

@Composable
private fun MonthTab(persons: List<Person>, today: LocalDate, onOpen: (Person) -> Unit) {
    LazyColumn(
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 88.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        items(persons, key = { it.id }) { MonthCard(it, today, onOpen) }
    }
}

@Composable
private fun MonthCard(person: Person, today: LocalDate, onOpen: (Person) -> Unit) {
    val context = LocalContext.current
    val days = BirthdayMath.daysUntilNext(person.date, today)
    val passed = BirthdayMath.isPassedThisYear(person.date, today)
    val highlight = if (passed) null else daysLeftColor(days)
    val colors = if (highlight != null) {
        CardDefaults.cardColors(containerColor = highlight, contentColor = contentColorOn(highlight))
    } else {
        CardDefaults.cardColors()
    }
    val hasWhatsapp by produceState(false, person.id, person.contactId) {
        value = withContext(Dispatchers.IO) { ContactActions.hasWhatsapp(context, person) }
    }
    Card(onClick = { onOpen(person) }, colors = colors, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            ContactAvatar(person.contactId, 56.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(person.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(DateFormats.forPerson(person.date, person.yearUnknown), style = MaterialTheme.typography.bodyMedium)
                if (!person.yearUnknown) {
                    Text(
                        stringResource(R.string.age) + BirthdayMath.age(person.date, DisplayedAge.CURRENT, today),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                if (!passed) {
                    Text(
                        if (days == 0) stringResource(R.string.today) else stringResource(R.string.days_left) + ": " + days,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), horizontalArrangement = Arrangement.End) {
            ActionButton(Icons.Default.Email, R.string.email, person.email.isNotEmpty()) { ContactActions.email(context, person.email) }
            ActionButton(Icons.Default.Call, R.string.call, person.phoneNumber.isNotEmpty()) { ContactActions.call(context, person.phoneNumber) }
            ActionButton(R.drawable.ic_chat_blue_24dp, R.string.chat, person.phoneNumber.isNotEmpty()) { ContactActions.sms(context, person.phoneNumber) }
            ActionButton(R.drawable.ic_whatsapp, R.string.whatsapp, hasWhatsapp) { ContactActions.whatsapp(context, person) }
        }
    }
}

@Composable
fun ActionButton(icon: androidx.compose.ui.graphics.vector.ImageVector, labelRes: Int, enabled: Boolean, onClick: () -> Unit) {
    IconButton(onClick = onClick, enabled = enabled) { Icon(icon, contentDescription = stringResource(labelRes)) }
}

@Composable
fun ActionButton(iconRes: Int, labelRes: Int, enabled: Boolean, onClick: () -> Unit) {
    IconButton(onClick = onClick, enabled = enabled) { Icon(painterResource(iconRes), contentDescription = stringResource(labelRes)) }
}

// --- Famous ---

@Composable
private fun FamousTab(famous: List<FamousPerson>) {
    val context = LocalContext.current
    LazyColumn(modifier = Modifier.fillMaxSize()) {
        items(famous) { person ->
            ListItem(
                content = { Text(person.name) },
                supportingContent = { Text(DateFormats.full(person.date)) },
                modifier = Modifier.clickable { ContactActions.searchWeb(context, person.name) },
            )
            HorizontalDivider()
        }
    }
}
