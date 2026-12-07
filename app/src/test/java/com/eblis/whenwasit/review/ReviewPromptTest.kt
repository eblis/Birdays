package com.eblis.whenwasit.review

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.TimeUnit

class ReviewPromptTest {

    private val day = TimeUnit.DAYS.toMillis(1)
    private val now = 1_000 * day

    @Test
    fun afterAWeekAndFiveVisits() {
        assertTrue(ReviewPrompt.isDue(installDate = now - 7 * day, visits = 5, optedOut = false, lastAsked = null, now = now))
        assertFalse(ReviewPrompt.isDue(installDate = now - 6 * day, visits = 50, optedOut = false, lastAsked = null, now = now))
        assertFalse(ReviewPrompt.isDue(installDate = now - 70 * day, visits = 4, optedOut = false, lastAsked = null, now = now))
    }

    @Test
    fun neverAfterNoThanks() =
        assertFalse(ReviewPrompt.isDue(installDate = 0, visits = 100, optedOut = true, lastAsked = null, now = now))

    @Test
    fun waitsBetweenRequests() {
        assertFalse(ReviewPrompt.isDue(installDate = 0, visits = 100, optedOut = false, lastAsked = now - 30 * day, now = now))
        assertTrue(ReviewPrompt.isDue(installDate = 0, visits = 100, optedOut = false, lastAsked = now - 120 * day, now = now))
    }
}
