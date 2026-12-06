package com.eblis.whenwasit.models;

import org.joda.time.LocalDate;
import org.junit.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

public class PersonEqualityTest {

    private static Person person(String name, String label, LocalDate date) {
        Person person = new Person(name, date);
        person.setAnniversaryLabel(label);
        return person;
    }

    @Test
    public void sameNameAndLabelIgnoringCaseAreEqualWithSameHash() {
        Person a = person("Ana Pop", "Birthday", new LocalDate(1990, 5, 1));
        Person b = person("ANA POP", "birthday", new LocalDate(1990, 5, 1));
        assertEquals(a, b);
        assertEquals(a.hashCode(), b.hashCode());
    }

    @Test
    public void differentDateIsNotEqual() {
        assertNotEquals(person("Ana", "Birthday", new LocalDate(1990, 5, 1)),
                person("Ana", "Birthday", new LocalDate(1991, 5, 1)));
    }

    @Test
    public void nullLabelDoesNotThrow() {
        Person withLabel = person("Ana", "Birthday", new LocalDate(1990, 5, 1));
        Person withoutLabel = person("Ana", null, new LocalDate(1990, 5, 1));
        assertFalse(withLabel.equals(withoutLabel));
        assertFalse(withoutLabel.equals(withLabel));
        assertEquals(withoutLabel, person("Ana", null, new LocalDate(1990, 5, 1)));
        withoutLabel.hashCode();
    }

    @Test
    public void worksInHashSet() {
        Set<Person> set = new HashSet<>();
        set.add(person("Ana", "Birthday", new LocalDate(1990, 5, 1)));
        assertTrue(set.contains(person("ana", "BIRTHDAY", new LocalDate(1990, 5, 1))));
        assertFalse(set.add(person("ANA", "birthday", new LocalDate(1990, 5, 1))));
    }
}
