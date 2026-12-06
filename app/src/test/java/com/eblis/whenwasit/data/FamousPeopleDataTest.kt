package com.eblis.whenwasit.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import java.time.LocalDate
import javax.xml.parsers.DocumentBuilderFactory

/** Checks res/xml/famous.xml itself. Unit tests run with the module directory as working dir. */
class FamousPeopleDataTest {

    companion object {
        private lateinit var persons: List<Element>

        private fun parse(file: File): Element = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file).documentElement

        private fun Element.children(tag: String): List<Element> =
            getElementsByTagName(tag).let { nodes -> (0 until nodes.length).map { nodes.item(it) as Element } }

        @BeforeClass
        @JvmStatic
        fun load() {
            persons = parse(File("src/main/res/xml/famous.xml")).children("person")
        }
    }

    @Test
    fun fileIsNotEmpty() = assertTrue(persons.size > 2000)

    @Test
    fun everyDateIsValid() = persons.forEach { LocalDate.parse(it.getAttribute("date")) }

    @Test
    fun noDuplicateNames() {
        val names = persons.map { it.getAttribute("name") }
        assertEquals(names.groupBy { it }.filterValues { it.size > 1 }.keys, emptySet<String>())
    }

    @Test
    fun everyNameIsAStringResourceInDefaultLocale() {
        val defined = File("src/main/res/values").listFiles { _, name -> name.endsWith(".xml") }!!
            .flatMap { parse(it).children("string") }.map { it.getAttribute("name") }.toSet()
        for (person in persons) {
            val name = person.getAttribute("name")
            assertTrue("Name must be a string reference: $name", name.startsWith("@string/"))
            assertTrue("Missing string resource $name", name.removePrefix("@string/") in defined)
        }
    }

    @Test
    fun knownDayHasExpectedPeople() {
        val december28 = persons.filter { LocalDate.parse(it.getAttribute("date")).let { d -> d.monthValue == 12 && d.dayOfMonth == 28 } }
            .map { it.getAttribute("name") }
        assertEquals(6, december28.size)
        assertTrue("@string/torvalds" in december28)
        assertTrue("@string/denzel_washington" in december28)
    }
}
