package com.eblis.whenwasit.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.util.Log
import com.eblis.whenwasit.alarm.AlarmReceiver
import com.eblis.whenwasit.data.settings.Settings
import com.eblis.whenwasit.utils.NotificationTime
import java.time.LocalDate
import java.time.ZonedDateTime

/**
 * Schedules the once-a-day check that posts birthday notifications.
 * Uses the same action and request code as earlier versions, so an alarm they set is replaced.
 */
class AlarmScheduler(private val context: Context) {

    private val alarmManager = context.getSystemService(AlarmManager::class.java)

    fun schedule(settings: Settings) {
        if (!settings.notificationsEnabled) {
            cancel()
            return
        }
        val trigger = nextTrigger(ZonedDateTime.now(), settings.notificationMinutes, settings.lastAlarmRun)
        Log.i(TAG, "Next birthday check at $trigger")
        // Non-waking: fires the first time the phone is awake after this time (e.g. when the user picks
        // it up), so the notification arrives when it's likely to be seen, without waking the phone for it
        alarmManager.set(AlarmManager.RTC, trigger.toInstant().toEpochMilli(), requireNotNull(pendingIntent(PendingIntent.FLAG_UPDATE_CURRENT)))
    }

    fun cancel() {
        pendingIntent(PendingIntent.FLAG_NO_CREATE)?.let {
            alarmManager.cancel(it)
            it.cancel()
        }
    }

    private fun pendingIntent(flags: Int): PendingIntent? = PendingIntent.getBroadcast(
        context, REQUEST_CODE,
        Intent(context, AlarmReceiver::class.java).setAction(ACTION),
        flags or PendingIntent.FLAG_IMMUTABLE,
    )

    companion object {
        private const val TAG = "WhenWasIt::Alarm"
        const val ACTION = "com.eblis.whenwasit.alarm.AlarmHelper"
        private const val REQUEST_CODE = 9991

        /**
         * Tomorrow when today's check already ran (even if the time was changed to later today, or
         * the clock moved back), so dismissed notifications don't come back. Otherwise today at the
         * notification time, or right away if that time has passed (e.g. the phone was off).
         */
        fun nextTrigger(now: ZonedDateTime, minutes: Int, lastRun: LocalDate?): ZonedDateTime {
            val today = now.toLocalDate()
            val atTime = today.atTime(NotificationTime.hour(minutes), NotificationTime.minute(minutes)).atZone(now.zone)
            return when {
                lastRun == today -> today.plusDays(1).atTime(atTime.toLocalTime()).atZone(now.zone)
                atTime.isAfter(now) -> atTime
                else -> now
            }
        }
    }
}
