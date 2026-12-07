package com.eblis.whenwasit.widget

import com.eblis.whenwasit.data.model.Person
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class WidgetRowsTest {

    private fun person(name: String, month: Int, day: Int) =
        Person(id = name.hashCode().toLong(), name = name, date = LocalDate.of(1990, month, day), anniversaryLabel = "Birthday")

    @Test
    fun startsAtTodayThenWrapsAroundTheYear() {
        val persons = listOf(person("Jan", 1, 5), person("Today", 12, 6), person("Earlier", 12, 1), person("Later", 12, 20))
        val rows = WidgetUpdater.rows(persons, LocalDate.of(2026, 12, 6))
        assertEquals(listOf("Today", "Later", "Jan", "Earlier"), rows.map { it.name })
    }

    @Test
    fun allPassedStartsFromTheFirstOfTheYear() {
        val rows = WidgetUpdater.rows(listOf(person("B", 3, 1), person("A", 1, 1)), LocalDate.of(2026, 12, 31))
        assertEquals(listOf("A", "B"), rows.map { it.name })
    }
}
