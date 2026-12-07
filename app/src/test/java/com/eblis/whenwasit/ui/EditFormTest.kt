package com.eblis.whenwasit.ui

import com.eblis.whenwasit.ui.edit.EditForm
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class EditFormTest {

    private val today = LocalDate.of(2026, 12, 6)

    @Test
    fun needsNameAndDate() {
        assertFalse(EditForm(name = "", date = today).canSave(today))
        assertFalse(EditForm(name = "Ana", date = null).canSave(today))
        assertTrue(EditForm(name = "Ana", date = today).canSave(today))
    }

    @Test
    fun futureDateOnlyWithUnknownYear() {
        val tomorrow = today.plusDays(1)
        assertTrue(EditForm(name = "Ana", date = tomorrow).dateError(today))
        assertFalse(EditForm(name = "Ana", date = tomorrow, yearUnknown = true).dateError(today))
    }

    @Test
    fun nameErrorOnlyAfterTyping() {
        assertFalse(EditForm(name = "").nameError)
        assertTrue(EditForm(name = " ", nameTouched = true).nameError)
    }
}

class EditFormDateTest {

    @Test
    fun unknownYearIsStoredWithThePlaceholderYear() {
        val form = EditForm(name = "Ana", date = LocalDate.of(1990, 2, 28), yearUnknown = true)
        org.junit.Assert.assertEquals(LocalDate.of(com.eblis.whenwasit.data.model.Person.DEFAULT_YEAR, 2, 28), form.dateToSave())
        org.junit.Assert.assertEquals(LocalDate.of(1990, 2, 28), form.copy(yearUnknown = false).dateToSave())
    }
}
