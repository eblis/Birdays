package com.eblis.whenwasit.models;

import org.joda.time.LocalDate;
import org.junit.BeforeClass;
import org.junit.Test;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import java.io.File;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import javax.xml.parsers.DocumentBuilderFactory;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

/**
 * Checks the contents of res/xml/famous.xml. Unit tests run with the module directory as working dir.
 */
public class FamousPeopleDataTest {

    private static final String STRING_PREFIX = "@string/";

    private static List<Element> persons;

    @BeforeClass
    public static void loadFile() throws Exception {
        final NodeList nodes = parse("src/main/res/xml/famous.xml").getElementsByTagName("person");
        persons = new ArrayList<>();
        for (int i = 0; i < nodes.getLength(); i++) {
            persons.add((Element) nodes.item(i));
        }
    }

    private static Element parse(String path) throws Exception {
        return DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(new File(path)).getDocumentElement();
    }

    @Test
    public void fileIsNotEmpty() {
        assertTrue("expected famous people in famous.xml", persons.size() > 2000);
    }

    @Test
    public void everyDateIsValid() {
        for (Element person : persons) {
            final String date = person.getAttribute("date");
            try {
                LocalDate.parse(date);
            } catch (IllegalArgumentException ex) {
                fail("Invalid date '" + date + "' for " + person.getAttribute("name"));
            }
        }
    }

    @Test
    public void noDuplicateNames() {
        final Set<String> seen = new HashSet<>();
        for (Element person : persons) {
            final String name = person.getAttribute("name");
            assertTrue("Duplicate entry " + name, seen.add(name));
        }
    }

    @Test
    public void everyNameIsAStringResourceInDefaultLocale() throws Exception {
        final NodeList strings = parse("src/main/res/values/strings.xml").getElementsByTagName("string");
        final Set<String> defined = new HashSet<>();
        for (int i = 0; i < strings.getLength(); i++) {
            defined.add(((Element) strings.item(i)).getAttribute("name"));
        }
        for (Element person : persons) {
            final String name = person.getAttribute("name");
            assertTrue("Name must be a string reference: " + name, name.startsWith(STRING_PREFIX));
            assertTrue("Missing string resource " + name, defined.contains(name.substring(STRING_PREFIX.length())));
        }
    }

    @Test
    public void knownDayHasExpectedPeople() {
        final List<String> december28 = new ArrayList<>();
        for (Element person : persons) {
            final LocalDate date = LocalDate.parse(person.getAttribute("date"));
            if (date.getMonthOfYear() == 12 && date.getDayOfMonth() == 28) {
                december28.add(person.getAttribute("name"));
            }
        }
        assertEquals(6, december28.size());
        assertTrue(december28.contains("@string/torvalds"));
        assertTrue(december28.contains("@string/denzel_washington"));
    }
}
