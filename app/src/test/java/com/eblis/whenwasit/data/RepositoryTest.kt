package com.eblis.whenwasit.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.eblis.whenwasit.data.db.AppDatabase
import com.eblis.whenwasit.data.model.Person
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class RepositoryTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
    private var changes = 0
    private val repository = BirthdayRepository(db.personDao(), "Birthday") { changes++ }

    @After
    fun close() = db.close()

    private fun person(name: String, date: LocalDate = LocalDate.of(1990, 6, 18), timeStamp: Long = 5) =
        Person(name = name, date = date, anniversaryLabel = "Birthday", timeStamp = timeStamp)

    @Test
    fun addUpdateDeleteUseRecordId() = runBlocking {
        // same timestamp on both: it must not matter any more
        val first = repository.add(person("First"))
        val second = repository.add(person("Second"))
        assertNotEquals(first.id, second.id)

        repository.update(first.copy(name = "First renamed"))
        assertEquals("First renamed", repository.get(first.id)?.name)
        assertEquals("Second", repository.get(second.id)?.name)

        repository.delete(first.id)
        assertNull(repository.get(first.id))
        assertEquals(listOf("Second"), repository.persons.first().map { it.name })
        assertEquals(4, changes)
    }

    @Test
    fun addMissingSkipsSameAnniversaries() = runBlocking {
        repository.add(person("Ana"))
        val added = repository.addMissing(listOf(person("ANA"), person("Ion"), person("Ion")))
        assertEquals(1, added)
        assertEquals(setOf("Ana", "Ion"), repository.all().map { it.name }.toSet())
    }

    @Test
    fun mergeContactsKeepsUserCategoryIdAndCreationTime() = runBlocking {
        val saved = repository.add(person("Ana", timeStamp = 1).copy(category = "Family", phoneNumber = "old"))
        val contact = person("Ana", timeStamp = 999).copy(contactId = 7, category = "Friends", phoneNumber = "new")

        val result = repository.mergeContacts(listOf(contact, person("Ion").copy(contactId = 8)))

        assertEquals(1, result.added)
        assertEquals(1, result.updated)
        // the added person comes back with its record id, so it can be notified
        assertEquals("Ion", result.addedPersons.single().name)
        assertEquals("Ion", repository.get(result.addedPersons.single().id)?.name)
        val ana = repository.get(saved.id)!!
        assertEquals("new", ana.phoneNumber)
        assertEquals("Family", ana.category)
        assertEquals(1L, ana.timeStamp)
        assertEquals(7L, ana.contactId)
    }

    @Test
    fun categoriesAreDistinctAndSorted() = runBlocking {
        repository.add(person("A").copy(category = "Work"))
        repository.add(person("B").copy(category = "Family"))
        repository.add(person("C").copy(category = "Work"))
        repository.add(person("D").copy(category = ""))
        assertEquals(listOf("Family", "Work"), repository.categories.first())
    }
}
