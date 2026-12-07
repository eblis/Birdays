package com.eblis.whenwasit

import android.content.Context
import com.eblis.whenwasit.data.BirthdayRepository
import com.eblis.whenwasit.data.backup.BackupManager
import com.eblis.whenwasit.data.contacts.ContactsImporter
import com.eblis.whenwasit.data.db.AppDatabase
import com.eblis.whenwasit.data.settings.AppSettings
import com.eblis.whenwasit.notifications.AlarmScheduler
import com.eblis.whenwasit.notifications.BirthdayNotifier
import com.eblis.whenwasit.widget.WidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/** Creates the app's shared objects once. */
class AppContainer(context: Context) {
    private val app = context.applicationContext

    /** For work that must finish even when the screen that started it is closed. */
    val appScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val database: AppDatabase by lazy { AppDatabase.create(app) }
    val settings: AppSettings by lazy { AppSettings(app) }
    val repository: BirthdayRepository by lazy {
        BirthdayRepository(database.personDao(), app.getString(R.string.birthday)) { WidgetUpdater.refresh(app) }
    }
    val contactsImporter: ContactsImporter by lazy { ContactsImporter(app, repository) }
    val backupManager: BackupManager by lazy { BackupManager(app, repository) }
    val alarmScheduler: AlarmScheduler by lazy { AlarmScheduler(app) }
    val notifier: BirthdayNotifier by lazy { BirthdayNotifier(app) }
}

val Context.appContainer: AppContainer
    get() = (applicationContext as BirdaysApplication).container
