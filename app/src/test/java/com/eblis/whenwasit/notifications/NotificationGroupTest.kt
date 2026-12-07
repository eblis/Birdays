package com.eblis.whenwasit.notifications

import android.Manifest
import android.app.Application
import android.app.NotificationManager
import androidx.core.app.NotificationCompat
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.eblis.whenwasit.data.model.Person
import com.eblis.whenwasit.data.settings.Settings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.LocalDate

@Config(sdk = [35])
@RunWith(AndroidJUnit4::class)
class NotificationGroupTest {

    private val app: Application = ApplicationProvider.getApplicationContext()
    private val manager = app.getSystemService(NotificationManager::class.java)
    private val today = LocalDate.of(2026, 12, 6)

    @Before
    fun allowNotifications() = shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)

    private fun person(id: Long, name: String) = Person(id = id, name = name, date = LocalDate.of(1990, 12, 6), anniversaryLabel = "Birthday")

    @Test
    fun severalAreGroupedUnderOneSummary() {
        BirthdayNotifier(app).notifyDue(listOf(person(1, "Ana"), person(2, "Ion")), Settings(ringtone = ""), today)

        val posted = shadowOf(manager).allNotifications
        assertEquals(3, posted.size)
        assertTrue(posted.all { it.group == BirthdayNotifier.GROUP_KEY })
        val summary = posted.single { it.flags and android.app.Notification.FLAG_GROUP_SUMMARY != 0 }
        assertEquals(NotificationCompat.GROUP_ALERT_SUMMARY, summary.groupAlertBehavior)
        assertTrue(summary.extras.getCharSequence(NotificationCompat.EXTRA_TEXT).toString().contains("Ana"))
    }

    @Test
    fun singleOneIsNotGrouped() {
        BirthdayNotifier(app).notifyDue(listOf(person(1, "Ana")), Settings(ringtone = ""), today)

        val posted = shadowOf(manager).allNotifications
        assertEquals(1, posted.size)
        assertEquals(null, posted.single().group)
    }

    @Test
    fun nothingWhenNotificationsAreTurnedOff() {
        BirthdayNotifier(app).notifyDue(listOf(person(1, "Ana")), Settings(ringtone = "", notificationsEnabled = false), today)

        assertEquals(0, shadowOf(manager).allNotifications.size)
    }
}
