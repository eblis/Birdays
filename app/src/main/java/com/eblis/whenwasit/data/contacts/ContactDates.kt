package com.eblis.whenwasit.data.contacts

import com.eblis.whenwasit.data.model.Person
import java.time.DateTimeException
import java.time.LocalDate

/**
 * Parses event dates from the Contacts provider: "yyyy-MM-dd", "--MM-dd" (no year),
 * optionally followed by a time ("1985-07-09T00:00:00Z").
 */
object ContactDates {

    data class Parsed(val date: LocalDate, val yearUnknown: Boolean)

    private val PATTERN = Regex("""^(?:(\d{4})|-)-(\d{1,2})-(\d{1,2})""")

    fun parse(value: String?): Parsed? {
        val match = PATTERN.find(value?.trim().orEmpty()) ?: return null
        val (year, month, day) = match.destructured
        return try {
            Parsed(
                date = LocalDate.of(year.toIntOrNull() ?: Person.DEFAULT_YEAR, month.toInt(), day.toInt()),
                yearUnknown = year.isEmpty(),
            )
        } catch (ex: DateTimeException) {
            null
        }
    }
}
