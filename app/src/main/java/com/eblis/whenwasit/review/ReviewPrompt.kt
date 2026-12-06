package com.eblis.whenwasit.review

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.core.content.edit
import com.google.android.play.core.review.ReviewManagerFactory
import com.google.android.play.core.ktx.launchReview
import com.google.android.play.core.ktx.requestReview
import java.util.concurrent.TimeUnit

/**
 * Asks for a Play Store rating through Google Play's in-app review card, after the app has been in
 * use for a while (same rule as the Android-RateThisApp library used before).
 *
 * Uses the library's preferences file and keys, so install date, visit count and an earlier
 * "No thanks" carry over. Play itself decides whether the card is actually shown.
 */
class ReviewPrompt(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** Counts a visit to a person's details. */
    fun recordVisit(now: Long = System.currentTimeMillis()) {
        prefs.edit {
            if (!prefs.contains(KEY_INSTALL_DATE)) putLong(KEY_INSTALL_DATE, now)
            putInt(KEY_LAUNCH_TIMES, prefs.getInt(KEY_LAUNCH_TIMES, 0) + 1)
        }
    }

    /** Shows Play's review card if it's time; does nothing otherwise or when Play isn't available. */
    suspend fun askIfDue(activity: Activity, now: Long = System.currentTimeMillis()) {
        val due = isDue(
            installDate = prefs.getLong(KEY_INSTALL_DATE, now),
            visits = prefs.getInt(KEY_LAUNCH_TIMES, 0),
            optedOut = prefs.getBoolean(KEY_OPT_OUT, false),
            lastAsked = prefs.getLong(KEY_LAST_REQUEST, 0).takeIf { it > 0 } ?: prefs.getLong(KEY_ASK_LATER_DATE, 0).takeIf { it > 0 },
            now = now,
        )
        if (!due) return
        try {
            val manager = ReviewManagerFactory.create(activity)
            manager.launchReview(activity, manager.requestReview())
            prefs.edit { putLong(KEY_LAST_REQUEST, now) }
        } catch (ex: Exception) {
            // no Play Store, offline, or not installed from Play
            Log.i(TAG, "In-app review not available", ex)
        }
    }

    companion object {
        private const val TAG = "WhenWasIt::Review"

        // Android-RateThisApp's file and keys
        private const val PREFS = "RateThisApp"
        private const val KEY_INSTALL_DATE = "rta_install_date"
        private const val KEY_LAUNCH_TIMES = "rta_launch_times"
        private const val KEY_OPT_OUT = "rta_opt_out"
        private const val KEY_ASK_LATER_DATE = "rta_ask_later_date"
        private const val KEY_LAST_REQUEST = "review_last_request"

        const val MIN_DAYS = 7
        const val MIN_VISITS = 5
        const val DAYS_BETWEEN_REQUESTS = 120

        fun isDue(installDate: Long, visits: Int, optedOut: Boolean, lastAsked: Long?, now: Long): Boolean {
            if (optedOut || visits < MIN_VISITS) return false
            if (now - installDate < TimeUnit.DAYS.toMillis(MIN_DAYS.toLong())) return false
            return lastAsked == null || now - lastAsked >= TimeUnit.DAYS.toMillis(DAYS_BETWEEN_REQUESTS.toLong())
        }
    }
}
