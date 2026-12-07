package com.eblis.whenwasit.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.eblis.whenwasit.R
import com.eblis.whenwasit.activities.MainActivity
import com.eblis.whenwasit.data.contacts.ContactPhotos
import com.eblis.whenwasit.data.model.Person
import com.eblis.whenwasit.data.settings.Settings
import com.eblis.whenwasit.domain.BirthdayMath
import java.time.LocalDate

/** Posts one notification per person whose anniversary is today or at a chosen reminder offset. */
class BirthdayNotifier(private val context: Context) {

    /** Every notification goes through here, so the Notifications setting is checked here. */
    fun notifyDue(persons: List<Person>, settings: Settings, today: LocalDate = LocalDate.now()) {
        if (!settings.notificationsEnabled || !canNotify()) return
        ensureChannel()
        val due = due(persons, settings.additionalReminderDays, today)
        val grouped = due.size > 1
        for ((person, days) in due) {
            notify(person, days, settings, grouped)
        }
        // shown as one expandable entry, with one sound for the whole group
        if (grouped) notifySummary(due, settings)
    }

    private fun canNotify(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    fun ensureChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val channel = NotificationChannel(CHANNEL_ID, context.getString(R.string.channel_name), NotificationManager.IMPORTANCE_HIGH).apply {
            enableLights(true)
            enableVibration(true)
            lockscreenVisibility = android.app.Notification.VISIBILITY_PRIVATE
        }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    @Suppress("MissingPermission") // checked in canNotify()
    private fun notify(person: Person, days: Int, settings: Settings, grouped: Boolean) {
        val open = android.app.PendingIntent.getActivity(
            context, person.id.toInt(), MainActivity.openPersonIntent(context, person.id),
            android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE,
        )
        val text = "${person.anniversaryLabel}: ${whenText(days)}"
        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setContentTitle(person.name)
            .setContentText(text)
            .setSmallIcon(R.drawable.ic_notification)
            .setLargeIcon(person.contactId?.let { ContactPhotos.load(context, it) })
            .setColor(ContextCompat.getColor(context, notificationColor(days)))
            .setCategory(NotificationCompat.CATEGORY_EVENT)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(open)
            .setAutoCancel(true)
            // the check may run twice a day (e.g. after reboot); don't ring again for the same person
            .setOnlyAlertOnce(true)
            .setDefaults(NotificationCompat.DEFAULT_VIBRATE or NotificationCompat.DEFAULT_LIGHTS)
        if (grouped) {
            builder.setGroup(GROUP_KEY).setGroupAlertBehavior(NotificationCompat.GROUP_ALERT_SUMMARY)
        }
        // Before Android 8 the sound is per notification; later it's set on the channel by the user
        if (settings.ringtone.isNotEmpty()) builder.setSound(Uri.parse(settings.ringtone))
        NotificationManagerCompat.from(context).notify(person.id.toInt(), builder.build())
    }

    /** The group's summary: lists everyone (seen when collapsed, and on older Android versions). */
    @Suppress("MissingPermission") // checked in canNotify()
    private fun notifySummary(due: List<Pair<Person, Int>>, settings: Settings) {
        val lines = due.map { (person, days) -> "${person.name}: ${person.anniversaryLabel}: ${whenText(days)}" }
        val style = NotificationCompat.InboxStyle().setBigContentTitle(context.getString(R.string.channel_name))
        lines.forEach(style::addLine)
        val open = android.app.PendingIntent.getActivity(
            context, SUMMARY_ID, MainActivity.openPersonIntent(context),
            android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE,
        )
        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setContentTitle(context.getString(R.string.channel_name))
            .setContentText(due.joinToString { it.first.name })
            .setStyle(style)
            .setNumber(due.size)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(ContextCompat.getColor(context, notificationColor(due.minOf { it.second })))
            .setCategory(NotificationCompat.CATEGORY_EVENT)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(open)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .setDefaults(NotificationCompat.DEFAULT_VIBRATE or NotificationCompat.DEFAULT_LIGHTS)
            .setGroup(GROUP_KEY)
            .setGroupSummary(true)
            .setGroupAlertBehavior(NotificationCompat.GROUP_ALERT_SUMMARY)
        if (settings.ringtone.isNotEmpty()) builder.setSound(Uri.parse(settings.ringtone))
        NotificationManagerCompat.from(context).notify(SUMMARY_ID, builder.build())
    }

    /** "Today", "Tomorrow", "In a week"... */
    fun whenText(days: Int): String {
        val texts = context.resources.getStringArray(R.array.additional_notification_delay)
        if (days == 0) return texts[0]
        val offsets = context.resources.getStringArray(R.array.additional_notification_entry_values)
        val index = offsets.indexOfFirst { it.toIntOrNull() == days }
        return if (index >= 0 && index + 1 < texts.size) texts[index + 1] else "${context.getString(R.string.days_left)}: $days"
    }

    companion object {
        const val CHANNEL_ID = "com.eblis.whenwasit"
        const val GROUP_KEY = "com.eblis.whenwasit.BIRTHDAYS"

        /** Person notifications use their record id (> 0), so the summary can't clash with them. */
        const val SUMMARY_ID = 0

        /** Persons to notify today with the days left, latest date first (same order as before). */
        fun due(persons: List<Person>, reminderDays: Set<Int>, today: LocalDate): List<Pair<Person, Int>> =
            persons
                .map { it to BirthdayMath.daysUntilNext(it.date, today) }
                .filter { (_, days) -> days == 0 || days in reminderDays }
                .sortedWith(compareByDescending<Pair<Person, Int>> { it.second }.thenBy { it.first.name })

        fun notificationColor(days: Int): Int = when (days) {
            0 -> R.color.birthday_today
            1 -> R.color.birthday_tomorrow
            2 -> R.color.birthday_in_2_days
            3 -> R.color.birthday_in_3_days
            else -> R.color.birthday_near
        }
    }
}
