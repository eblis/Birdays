package com.eblis.whenwasit.domain

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.eblis.whenwasit.R
import com.eblis.whenwasit.data.model.DisplayedAge
import java.time.LocalDate
import java.time.MonthDay
import java.time.temporal.ChronoUnit

/**
 * Date calculations for anniversaries. `today` is a parameter everywhere so it can be tested.
 */
object BirthdayMath {

    /**
     * Days until the next occurrence, 0 when it is today. Feb 29 is celebrated on Feb 28 in
     * non-leap years and on Feb 29 in leap years.
     */
    fun daysUntilNext(date: LocalDate, today: LocalDate = LocalDate.now()): Int =
        ChronoUnit.DAYS.between(today, nextOccurrence(date, today)).toInt()

    fun nextOccurrence(date: LocalDate, today: LocalDate = LocalDate.now()): LocalDate {
        val thisYear = date.withYear(today.year)
        // withYear(...) on Feb 29 gives Feb 28 in non-leap years; the following year starts from the original date
        return if (thisYear.isBefore(today)) date.withYear(today.year + 1) else thisYear
    }

    fun age(date: LocalDate, mode: DisplayedAge, today: LocalDate = LocalDate.now()): Int = when (mode) {
        DisplayedAge.CURRENT -> ageOn(date, today)
        DisplayedAge.TURNING -> today.year - date.year
        DisplayedAge.FUTURE -> ageOn(date, today) + 1
    }

    /** Completed years on [day]; a Feb 29 birthday counts as Feb 28 in non-leap years, like [nextOccurrence]. */
    private fun ageOn(date: LocalDate, day: LocalDate): Int {
        val years = day.year - date.year
        return if (date.withYear(day.year).isAfter(day)) years - 1 else years
    }

    fun daysSince(date: LocalDate, today: LocalDate = LocalDate.now()): Long =
        ChronoUnit.DAYS.between(date, today)

    fun isInMonthOf(date: LocalDate, today: LocalDate = LocalDate.now()): Boolean =
        date.monthValue == today.monthValue

    /** True when this year's occurrence is already behind us (today is not passed). */
    fun isPassedThisYear(date: LocalDate, today: LocalDate = LocalDate.now()): Boolean =
        date.withYear(today.year).isBefore(today)

    /** Orders by month and day, ignoring the year. */
    val byDayOfYear: Comparator<LocalDate> = compareBy { MonthDay.from(it) }

    /** Parses settings saved by older versions, which stored either the name or the position. */
    fun parseDisplayedAge(value: String?): DisplayedAge {
        if (value == null) return DisplayedAge.CURRENT
        DisplayedAge.entries.firstOrNull { it.name == value }?.let { return it }
        return value.toIntOrNull()?.let { DisplayedAge.entries.getOrNull(it) } ?: DisplayedAge.CURRENT
    }
}

enum class Zodiac(@StringRes val nameRes: Int, @DrawableRes val iconRes: Int) {
    CAPRICORN(R.string.capricorn, R.drawable.ic_capricorn),
    AQUARIUS(R.string.aquarius, R.drawable.ic_aquarius),
    PISCES(R.string.pisces, R.drawable.ic_pisces),
    ARIES(R.string.aries, R.drawable.ic_aries),
    TAURUS(R.string.taurus, R.drawable.ic_taurus),
    GEMINI(R.string.gemini, R.drawable.ic_gemini),
    CANCER(R.string.cancer, R.drawable.ic_cancer),
    LEO(R.string.leo, R.drawable.ic_leo),
    VIRGO(R.string.virgo, R.drawable.ic_virgo),
    LIBRA(R.string.libra, R.drawable.ic_libra),
    SCORPIO(R.string.scorpio, R.drawable.ic_scorpio),
    SAGITTARIUS(R.string.sagittarius, R.drawable.ic_sagittarius);

    companion object {
        /** First day of the next sign, per month (same boundaries as the original app). */
        private val CUSP_DAY = intArrayOf(21, 20, 21, 21, 22, 22, 23, 23, 24, 24, 23, 22)
        private val BEFORE_CUSP = arrayOf(
            CAPRICORN, AQUARIUS, PISCES, ARIES, TAURUS, GEMINI,
            CANCER, LEO, VIRGO, LIBRA, SCORPIO, SAGITTARIUS,
        )

        fun of(date: LocalDate): Zodiac {
            val month = date.monthValue - 1
            return if (date.dayOfMonth < CUSP_DAY[month]) BEFORE_CUSP[month] else BEFORE_CUSP[(month + 1) % 12]
        }
    }
}
