package com.eblis.whenwasit.domain

import com.eblis.whenwasit.data.model.DisplayedAge
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class BirthdayMathTest {

    private fun date(y: Int, m: Int, d: Int) = LocalDate.of(y, m, d)

    @Test
    fun fewDaysUntilBirthday() {
        val birthday = date(2018, 3, 4)
        assertEquals(1, BirthdayMath.daysUntilNext(birthday, date(2018, 3, 3)))
        assertEquals(2, BirthdayMath.daysUntilNext(birthday, date(2018, 3, 2)))
        assertEquals(28, BirthdayMath.daysUntilNext(birthday, date(2018, 2, 4)))
    }

    @Test
    fun todayIsZeroDays() = assertEquals(0, BirthdayMath.daysUntilNext(date(1990, 6, 18), date(2026, 6, 18)))

    @Test
    fun passedBirthdayCountsToNextYear() {
        val birthday = date(2018, 1, 1)
        assertEquals(364, BirthdayMath.daysUntilNext(birthday, date(2018, 1, 2)))
        assertEquals(365, BirthdayMath.daysUntilNext(birthday, date(2020, 1, 2)))
        assertEquals(364, BirthdayMath.daysUntilNext(birthday, date(2021, 1, 2)))
    }

    @Test
    fun wrapsAroundNewYear() {
        assertEquals(1, BirthdayMath.daysUntilNext(date(1990, 1, 1), date(2026, 12, 31)))
        assertEquals(364, BirthdayMath.daysUntilNext(date(1990, 12, 31), date(2027, 1, 1)))
    }

    @Test
    fun leapYears() {
        assertEquals(353, BirthdayMath.daysUntilNext(date(2018, 4, 1), date(2019, 4, 14)))
        assertEquals(352, BirthdayMath.daysUntilNext(date(2018, 4, 1), date(2020, 4, 14)))
        val leapling = date(2016, 2, 29)
        assertEquals(0, BirthdayMath.daysUntilNext(leapling, date(2020, 2, 29)))
        assertEquals(0, BirthdayMath.daysUntilNext(leapling, date(2017, 2, 28)))
        assertEquals(1, BirthdayMath.daysUntilNext(leapling, date(2027, 2, 27)))
        // the day after, the next one is Feb 29 2028
        assertEquals(365, BirthdayMath.daysUntilNext(leapling, date(2027, 3, 1)))
    }

    @Test
    fun ageModesAroundTheBirthday() {
        val today = date(2026, 6, 18)
        val hadBirthdayToday = date(1996, 6, 18)
        assertEquals(30, BirthdayMath.age(hadBirthdayToday, DisplayedAge.CURRENT, today))
        assertEquals(30, BirthdayMath.age(hadBirthdayToday, DisplayedAge.TURNING, today))
        assertEquals(31, BirthdayMath.age(hadBirthdayToday, DisplayedAge.FUTURE, today))

        val birthdayTomorrow = date(1996, 6, 19)
        assertEquals(29, BirthdayMath.age(birthdayTomorrow, DisplayedAge.CURRENT, today))
        assertEquals(30, BirthdayMath.age(birthdayTomorrow, DisplayedAge.TURNING, today))
        assertEquals(30, BirthdayMath.age(birthdayTomorrow, DisplayedAge.FUTURE, today))
    }

    @Test
    fun leapDayBirthdayAgesOnFeb28InNonLeapYears() {
        val born = date(2000, 2, 29)
        val feb27 = date(2027, 2, 27)
        val feb28 = date(2027, 2, 28)
        assertEquals(26, BirthdayMath.age(born, DisplayedAge.CURRENT, feb27))
        assertEquals(27, BirthdayMath.age(born, DisplayedAge.FUTURE, feb27))
        assertEquals(0, BirthdayMath.daysUntilNext(born, feb28))
        assertEquals(27, BirthdayMath.age(born, DisplayedAge.CURRENT, feb28))
        assertEquals(28, BirthdayMath.age(born, DisplayedAge.FUTURE, feb28))
        assertEquals(27, BirthdayMath.age(born, DisplayedAge.CURRENT, date(2027, 3, 1)))
        // leap year: Feb 29 itself
        assertEquals(27, BirthdayMath.age(born, DisplayedAge.CURRENT, date(2028, 2, 28)))
        assertEquals(28, BirthdayMath.age(born, DisplayedAge.CURRENT, date(2028, 2, 29)))
    }

    @Test
    fun passedThisYear() {
        val today = date(2026, 6, 18)
        assertTrue(BirthdayMath.isPassedThisYear(date(1990, 6, 17), today))
        assertFalse(BirthdayMath.isPassedThisYear(date(1990, 6, 18), today))
        assertFalse(BirthdayMath.isPassedThisYear(date(1990, 6, 19), today))
    }

    @Test
    fun displayedAgeAcceptsNamesAndLegacyPositions() {
        assertEquals(DisplayedAge.FUTURE, BirthdayMath.parseDisplayedAge("FUTURE"))
        assertEquals(DisplayedAge.TURNING, BirthdayMath.parseDisplayedAge("TURNING"))
        // positions follow the old enum order CURRENT, FUTURE, TURNING
        assertEquals(DisplayedAge.FUTURE, BirthdayMath.parseDisplayedAge("1"))
        assertEquals(DisplayedAge.TURNING, BirthdayMath.parseDisplayedAge("2"))
        assertEquals(DisplayedAge.CURRENT, BirthdayMath.parseDisplayedAge("garbage"))
        assertEquals(DisplayedAge.CURRENT, BirthdayMath.parseDisplayedAge(null))
    }

    @Test
    fun zodiacBoundaries() {
        assertEquals(Zodiac.CAPRICORN, Zodiac.of(date(1990, 1, 20)))
        assertEquals(Zodiac.AQUARIUS, Zodiac.of(date(1990, 1, 21)))
        assertEquals(Zodiac.PISCES, Zodiac.of(date(1990, 2, 20)))
        assertEquals(Zodiac.CANCER, Zodiac.of(date(1990, 7, 22)))
        assertEquals(Zodiac.LEO, Zodiac.of(date(1990, 7, 23)))
        assertEquals(Zodiac.SAGITTARIUS, Zodiac.of(date(1990, 12, 21)))
        assertEquals(Zodiac.CAPRICORN, Zodiac.of(date(1990, 12, 22)))
    }
}
