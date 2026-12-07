package com.eblis.whenwasit.data

import com.eblis.whenwasit.data.contacts.ContactDates
import com.eblis.whenwasit.data.model.Person
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ContactDatesTest {

    @Test
    fun withYear() = assertEquals(ContactDates.Parsed(LocalDate.of(1985, 7, 9), false), ContactDates.parse("1985-07-09"))

    @Test
    fun withoutYearUsesDefaultYear() {
        // Contacts stores birthdays without a year as --MM-dd
        assertEquals(ContactDates.Parsed(LocalDate.of(Person.DEFAULT_YEAR, 12, 31), true), ContactDates.parse("--12-31"))
        assertEquals(ContactDates.Parsed(LocalDate.of(Person.DEFAULT_YEAR, 2, 29), true), ContactDates.parse("--02-29"))
    }

    @Test
    fun withTimeSuffix() = assertEquals(LocalDate.of(1985, 7, 9), ContactDates.parse("1985-07-09T00:00:00.000Z")?.date)

    @Test
    fun invalidDatesAreRejected() {
        assertNull(ContactDates.parse(null))
        assertNull(ContactDates.parse(""))
        assertNull(ContactDates.parse("09.07.1985"))
        assertNull(ContactDates.parse("1985-02-30"))
    }
}

class PersonTest {

    private fun person(name: String, label: String, date: LocalDate) = Person(name = name, date = date, anniversaryLabel = label)

    @Test
    fun sameAnniversaryIgnoresCase() {
        assertTrue(person("Ana Pop", "Birthday", LocalDate.of(1990, 5, 1)).isSameAnniversaryAs(person("ANA POP", "birthday", LocalDate.of(1990, 5, 1))))
    }

    @Test
    fun differentDateOrLabelIsDifferent() {
        val ana = person("Ana", "Birthday", LocalDate.of(1990, 5, 1))
        assertFalse(ana.isSameAnniversaryAs(person("Ana", "Birthday", LocalDate.of(1991, 5, 1))))
        assertFalse(ana.isSameAnniversaryAs(person("Ana", "Wedding", LocalDate.of(1990, 5, 1))))
    }

    @Test
    fun savedAndContact() {
        val manual = person("Ana", "Birthday", LocalDate.of(1990, 5, 1))
        assertFalse(manual.isSaved)
        assertFalse(manual.hasContact)
        assertTrue(manual.copy(id = 3, contactId = 7).let { it.isSaved && it.hasContact })
    }
}
