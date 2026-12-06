package com.eblis.whenwasit.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.eblis.whenwasit.data.famous.FamousPeople
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/** Loads res/xml/famous.xml through the real resource system. */
@RunWith(AndroidJUnit4::class)
class FamousPeopleTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun resolvesNamesAndDatesForADay() {
        val famous = FamousPeople.bornOn(context, LocalDate.of(2026, 12, 28))
        assertEquals(6, famous.size)
        assertTrue(famous.all { it.date.monthValue == 12 && it.date.dayOfMonth == 28 })
        assertTrue(famous.map { it.name }.toString(), famous.any { it.name == "Linus Torvalds" })
    }

    @Test
    fun ignoresTheYearOfTheRequestedDay() {
        assertEquals(
            FamousPeople.bornOn(context, LocalDate.of(2000, 7, 4)).size,
            FamousPeople.bornOn(context, LocalDate.of(2031, 7, 4)).size,
        )
    }
}
