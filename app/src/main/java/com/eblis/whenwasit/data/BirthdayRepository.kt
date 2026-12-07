package com.eblis.whenwasit.data

import com.eblis.whenwasit.data.db.PersonDao
import com.eblis.whenwasit.data.db.PersonEntity
import com.eblis.whenwasit.data.model.Person
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Single source of truth for birthdays and anniversaries.
 *
 * @param defaultLabel label for rows that have none (old databases)
 * @param onChanged called after every write, e.g. to refresh the home screen widget
 */
class BirthdayRepository(
    private val dao: PersonDao,
    private val defaultLabel: String,
    private val onChanged: () -> Unit = {},
) {
    /** Merges read, compare and write; one at a time, so overlapping imports or restores can't add duplicates. */
    private val mergeLock = Mutex()

    val persons: Flow<List<Person>> = dao.observeAll().map { rows -> rows.mapNotNull { it.toPerson(defaultLabel) } }

    val categories: Flow<List<String>> = dao.observeCategories()

    fun person(id: Long): Flow<Person?> = dao.observe(id).map { it?.toPerson(defaultLabel) }

    suspend fun all(): List<Person> = dao.getAll().mapNotNull { it.toPerson(defaultLabel) }

    suspend fun get(id: Long): Person? = dao.get(id)?.toPerson(defaultLabel)

    /** Saves a new person and returns it with its record id. */
    suspend fun add(person: Person): Person {
        val id = dao.insert(PersonEntity.from(person.copy(id = Person.NEW_ID)))
        onChanged()
        return person.copy(id = id)
    }

    suspend fun update(person: Person) {
        require(person.isSaved) { "Only saved persons can be updated" }
        dao.update(PersonEntity.from(person))
        onChanged()
    }

    suspend fun delete(id: Long) {
        dao.delete(id)
        onChanged()
    }

    /** Adds the persons that aren't already saved (see [Person.isSameAnniversaryAs]); returns how many. */
    suspend fun addMissing(candidates: List<Person>): Int = mergeLock.withLock {
        val known = all().toMutableList()
        var added = 0
        for (candidate in candidates) {
            if (known.none { it.isSameAnniversaryAs(candidate) }) {
                known += candidate
                dao.insert(PersonEntity.from(candidate.copy(id = Person.NEW_ID)))
                added++
            }
        }
        if (added > 0) onChanged()
        added
    }

    /**
     * Adds contacts that aren't saved yet and refreshes the details of those that are,
     * keeping the record id, creation time and the category the user chose.
     */
    suspend fun mergeContacts(contacts: List<Person>): MergeResult = mergeLock.withLock {
        val known = all().toMutableList()
        val added = mutableListOf<Person>()
        var updated = 0
        for (contact in contacts) {
            val existing = known.firstOrNull { it.isSameAnniversaryAs(contact) }
            if (existing == null) {
                val id = dao.insert(PersonEntity.from(contact.copy(id = Person.NEW_ID)))
                val saved = contact.copy(id = id)
                // with its id, so a later match in this list updates the saved record
                known += saved
                added += saved
            } else {
                val merged = contact.copy(
                    id = existing.id,
                    timeStamp = existing.timeStamp,
                    category = existing.category.ifEmpty { contact.category },
                )
                if (merged != existing) {
                    dao.update(PersonEntity.from(merged))
                    known[known.indexOf(existing)] = merged
                    updated++
                }
            }
        }
        if (added.size + updated > 0) onChanged()
        MergeResult(added, updated)
    }

    /** @property addedPersons newly saved persons, with their record ids */
    data class MergeResult(val addedPersons: List<Person>, val updated: Int) {
        val added: Int get() = addedPersons.size
    }
}
