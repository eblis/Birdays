package com.eblis.whenwasit.notifications

import com.eblis.whenwasit.data.model.Person
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class AlarmSchedulerTest {

    private val zone = ZoneId.of("Europe/Bucharest")
    private val ten = 10 * 60

    @Test
    fun laterTodayWhenTimeHasNotPassed() {
        val now = ZonedDateTime.of(2026, 12, 6, 8, 0, 0, 0, zone)
        assertEquals(ZonedDateTime.of(2026, 12, 6, 10, 0, 0, 0, zone), AlarmScheduler.nextTrigger(now, ten, null))
    }

    @Test
    fun rightAwayWhenTodaysCheckWasMissed() {
        val now = ZonedDateTime.of(2026, 12, 6, 12, 0, 0, 0, zone)
        assertEquals(now, AlarmScheduler.nextTrigger(now, ten, LocalDate.of(2026, 12, 5)))
    }

    @Test
    fun tomorrowWhenAlreadyRanToday() {
        val now = ZonedDateTime.of(2026, 12, 6, 12, 0, 0, 0, zone)
        assertEquals(ZonedDateTime.of(2026, 12, 7, 10, 0, 0, 0, zone), AlarmScheduler.nextTrigger(now, ten, LocalDate.of(2026, 12, 6)))
    }

    @Test
    fun tomorrowWhenAlreadyRanTodayAndTimeMovedLater() {
        // ran at 10:00, then at noon the user picks 14:00: no second check today
        val now = ZonedDateTime.of(2026, 12, 6, 12, 0, 0, 0, zone)
        val two = 14 * 60
        assertEquals(ZonedDateTime.of(2026, 12, 7, 14, 0, 0, 0, zone), AlarmScheduler.nextTrigger(now, two, LocalDate.of(2026, 12, 6)))
    }
}

class BirthdayNotifierTest {

    private fun person(name: String, date: LocalDate) = Person(id = name.hashCode().toLong(), name = name, date = date, anniversaryLabel = "Birthday")

    @Test
    fun todayAndChosenRemindersOnly() {
        val today = LocalDate.of(2026, 12, 6)
        val persons = listOf(
            person("today", LocalDate.of(1990, 12, 6)),
            person("in a week", LocalDate.of(1990, 12, 13)),
            person("in two days", LocalDate.of(1990, 12, 8)),
            person("passed", LocalDate.of(1990, 12, 5)),
        )
        val due = BirthdayNotifier.due(persons, reminderDays = setOf(7), today = today)
        assertEquals(listOf("in a week" to 7, "today" to 0), due.map { it.first.name to it.second })
    }
}
