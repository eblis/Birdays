package com.eblis.whenwasit.notifications

import com.eblis.whenwasit.AppContainer
import java.time.LocalDate

/**
 * The daily notification check: posts notifications for today and the chosen reminders, then
 * refreshes the widget. Quick (a database read), so it runs right in the alarm receiver.
 * Contacts are imported separately by [ContactsImportWorker].
 */
class BirthdayCheck(private val container: AppContainer, private val widgetUpdater: () -> Unit) {

    suspend fun run(today: LocalDate = LocalDate.now()) {
        container.notifier.notifyDue(container.repository.all(), container.settings.current(), today)
        widgetUpdater()
    }
}
