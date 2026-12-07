package com.eblis.whenwasit.widget

import android.content.Context
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.material3.ColorProviders
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import com.eblis.whenwasit.R
import com.eblis.whenwasit.activities.MainActivity
import com.eblis.whenwasit.appContainer
import com.eblis.whenwasit.data.model.DisplayedAge
import com.eblis.whenwasit.data.model.Person
import com.eblis.whenwasit.domain.BirthdayMath
import com.eblis.whenwasit.notifications.BackgroundWork
import com.eblis.whenwasit.ui.format.DateFormats
import com.eblis.whenwasit.ui.theme.DarkColors
import com.eblis.whenwasit.ui.theme.LightColors
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.MonthDay

// The receiver's class name is in the manifest and in widgets users already placed; keep it.
class WidgetProvider : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = BirthdaysWidget()

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        // the last widget was removed
        BackgroundWork.cancelWidgetNewDay(context)
    }
}

object WidgetUpdater {
    /** Redraws all placed widgets with the current data. */
    fun refresh(context: Context) {
        val app = context.applicationContext
        app.appContainer.appScope.launch { BirthdaysWidget().updateAll(app) }
    }

    /** Same as [refresh], for callers already in a coroutine. */
    suspend fun refreshNow(context: Context) = BirthdaysWidget().updateAll(context.applicationContext)

    /** Starts at the next upcoming date (today included), then wraps around the year. */
    fun rows(persons: List<Person>, today: LocalDate): List<Person> {
        val sorted = persons.sortedWith(compareBy<Person> { MonthDay.from(it.date) }.thenBy { it.name.lowercase() })
        val first = sorted.indexOfFirst { !MonthDay.from(it.date).isBefore(MonthDay.from(today)) }.takeIf { it >= 0 } ?: 0
        return sorted.drop(first) + sorted.take(first)
    }
}

class BirthdaysWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val container = context.appContainer
        // first values, so the widget doesn't draw empty while the flows start
        val initialPersons = container.repository.all()
        val initialSettings = container.settings.current()
        BackgroundWork.scheduleWidgetNewDay(context)
        provideContent {
            // Glance keeps this composition alive between updates, so data is observed here rather
            // than loaded once above: adding or editing a person shows up right away.
            val persons by container.repository.persons.collectAsState(initialPersons)
            val settings by container.settings.settings.collectAsState(initialSettings)
            val today = LocalDate.now()
            val rows = remember(persons, today) { WidgetUpdater.rows(persons, today) }
            // wallpaper colors on Android 12+, otherwise the app's own light/dark colors
            val colors = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) GlanceTheme.colors else ColorProviders(LightColors, DarkColors)
            GlanceTheme(colors = colors) { WidgetContent(rows, today, settings.displayedAge) }
        }
    }
}

@Composable
private fun WidgetContent(rows: List<Person>, today: LocalDate, displayedAge: DisplayedAge) {
    val context = LocalContext.current
    Column(
        GlanceModifier.fillMaxSize().appWidgetBackground().cornerRadius(16.dp)
            .background(GlanceTheme.colors.widgetBackground).padding(8.dp),
    ) {
        Row(
            GlanceModifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp)
                .clickable(actionStartActivity(MainActivity.openPersonIntent(context))),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Image(
                ImageProvider(R.drawable.ic_notification), contentDescription = context.getString(R.string.app_name),
                colorFilter = ColorFilter.tint(GlanceTheme.colors.primary), modifier = GlanceModifier.size(16.dp),
            )
            Spacer(GlanceModifier.width(8.dp))
            Text(
                DateFormats.withoutYear(today),
                style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Bold),
            )
        }
        LazyColumn {
            items(rows, itemId = { it.id }) { person -> PersonRow(person, today, displayedAge) }
        }
    }
}

@Composable
private fun PersonRow(person: Person, today: LocalDate, displayedAge: DisplayedAge) {
    val context = LocalContext.current
    val isToday = BirthdayMath.daysUntilNext(person.date, today) == 0
    val color = if (isToday) GlanceTheme.colors.primary else GlanceTheme.colors.onSurface
    val weight = if (isToday) FontWeight.Bold else FontWeight.Normal
    Row(
        GlanceModifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp)
            .clickable(actionStartActivity(MainActivity.openPersonIntent(context, person.id))),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            if (person.yearUnknown) "" else BirthdayMath.age(person.date, displayedAge, today).toString(),
            style = TextStyle(color = color, fontSize = 15.sp, fontWeight = weight, textAlign = TextAlign.Center),
            modifier = GlanceModifier.width(36.dp),
        )
        Text(
            person.name, maxLines = 1,
            style = TextStyle(color = color, fontSize = 15.sp, fontWeight = weight),
            modifier = GlanceModifier.defaultWeight(),
        )
        Text(
            if (isToday) context.getString(R.string.today) else DateFormats.withoutYear(person.date),
            style = TextStyle(color = color, fontSize = 15.sp, fontWeight = weight),
        )
    }
}
