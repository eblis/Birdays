package com.eblis.whenwasit.ui.format

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/** Dates in the user's locale, with or without the year. */
object DateFormats {

    fun full(date: LocalDate, locale: Locale = Locale.getDefault()): String =
        DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale).format(date)

    /** "Jun 18" / "18 juin": the locale's medium pattern with the year removed. */
    fun withoutYear(date: LocalDate, locale: Locale = Locale.getDefault()): String {
        val pattern = android.text.format.DateFormat.getBestDateTimePattern(locale, "MMMd")
        return DateTimeFormatter.ofPattern(pattern, locale).format(date)
    }

    fun forPerson(date: LocalDate, yearUnknown: Boolean): String = if (yearUnknown) withoutYear(date) else full(date)
}
