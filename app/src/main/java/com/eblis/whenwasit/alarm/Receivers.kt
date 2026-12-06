package com.eblis.whenwasit.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.eblis.whenwasit.appContainer
import com.eblis.whenwasit.notifications.AlarmScheduler
import com.eblis.whenwasit.notifications.BirthdayCheck
import com.eblis.whenwasit.widget.WidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.LocalDate

// Class names are referenced by the manifest and by alarms set by earlier versions; keep them.

private val receiverScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

/** Runs [block] off the main thread while keeping the broadcast alive until it finishes. */
private fun BroadcastReceiver.runAsync(tag: String, block: suspend () -> Unit) {
    val pending = goAsync()
    receiverScope.launch {
        try {
            block()
        } catch (ex: Exception) {
            Log.e(tag, "Failed", ex)
        } finally {
            pending.finish()
        }
    }
}

/** Fired once a day by [AlarmScheduler]. */
class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext
        val container = app.appContainer
        runAsync(TAG) {
            // record the run and schedule tomorrow first, so a failure below can't cause a loop
            container.settings.setLastAlarmRun(LocalDate.now())
            container.alarmScheduler.schedule(container.settings.current())
            BirthdayCheck(container) { WidgetUpdater.refresh(app) }.run()
        }
    }

    companion object {
        private const val TAG = "WhenWasIt::AlarmReceiver"
    }
}

/** Re-schedules the daily alarm after a reboot, an app update or a clock/timezone change. */
class AlarmSetter : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action !in HANDLED) return
        val container = context.applicationContext.appContainer
        runAsync(TAG) {
            container.alarmScheduler.schedule(container.settings.current())
            // the day may have changed, and alarms (incl. the widget's midnight refresh) are lost on reboot
            WidgetUpdater.refresh(context.applicationContext)
        }
    }

    companion object {
        private const val TAG = "WhenWasIt::AlarmSetter"
        private val HANDLED = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
        )
    }
}
