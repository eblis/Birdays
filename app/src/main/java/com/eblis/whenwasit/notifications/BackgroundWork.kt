package com.eblis.whenwasit.notifications

import android.content.Context
import android.util.Log
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.eblis.whenwasit.appContainer
import com.eblis.whenwasit.widget.WidgetUpdater
import java.time.Duration
import java.time.LocalDate
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

/**
 * Background work that doesn't need to run at an exact time, scheduled with WorkManager
 * (which also re-schedules it after reboots and app updates).
 */
object BackgroundWork {
    private const val CONTACTS_IMPORT = "contacts-import"
    private const val WIDGET_NEW_DAY = "widget-new-day"

    /** Daily automatic contacts import, while the setting is on. */
    fun scheduleContactsImport(context: Context, enabled: Boolean) {
        val work = WorkManager.getInstance(context)
        if (!enabled) {
            work.cancelUniqueWork(CONTACTS_IMPORT)
            return
        }
        val request = PeriodicWorkRequestBuilder<ContactsImportWorker>(1, TimeUnit.DAYS)
            .setConstraints(Constraints.Builder().setRequiresBatteryNotLow(true).build())
            .build()
        work.enqueueUniquePeriodicWork(CONTACTS_IMPORT, ExistingPeriodicWorkPolicy.KEEP, request)
    }

    /** Daily widget refresh shortly after midnight, so "today" and the order are right. */
    fun scheduleWidgetNewDay(context: Context) {
        val now = ZonedDateTime.now()
        val nextRun = now.toLocalDate().plusDays(1).atStartOfDay(now.zone).plusMinutes(5)
        val request = PeriodicWorkRequestBuilder<WidgetNewDayWorker>(1, TimeUnit.DAYS)
            .setInitialDelay(Duration.between(now, nextRun).toMillis(), TimeUnit.MILLISECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(WIDGET_NEW_DAY, ExistingPeriodicWorkPolicy.KEEP, request)
    }

    fun cancelWidgetNewDay(context: Context) = WorkManager.getInstance(context).cancelUniqueWork(WIDGET_NEW_DAY)
}

/**
 * Imports birthdays and anniversaries from Contacts. If someone new has their date today and
 * today's notifications already went out, notifies for just the new persons, so earlier
 * notifications the user dismissed don't come back.
 */
class ContactsImportWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val container = applicationContext.appContainer
        val settings = container.settings.current()
        if (!settings.automaticImport || !container.contactsImporter.hasPermission()) return Result.success()
        return try {
            val result = container.contactsImporter.importAll() ?: return Result.success()
            Log.i(TAG, "Imported: ${result.added} added, ${result.updated} updated")
            val today = LocalDate.now()
            if (result.addedPersons.isNotEmpty() && settings.lastAlarmRun == today) {
                container.notifier.notifyDue(result.addedPersons, settings, today)
            }
            Result.success()
        } catch (ex: Exception) {
            Log.w(TAG, "Import failed (attempt $runAttemptCount)", ex)
            if (runAttemptCount < MAX_ATTEMPTS) Result.retry() else Result.failure()
        }
    }

    companion object {
        private const val TAG = "WhenWasIt::Import"
        private const val MAX_ATTEMPTS = 3
    }
}

class WidgetNewDayWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        WidgetUpdater.refreshNow(applicationContext)
        return Result.success()
    }
}
