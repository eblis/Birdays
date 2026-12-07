package com.eblis.whenwasit.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.eblis.whenwasit.data.db.AppDatabase
import com.eblis.whenwasit.data.db.PersonEntity
import com.eblis.whenwasit.data.model.Person
import com.eblis.whenwasit.data.db.toEpochMillisUtc
import com.eblis.whenwasit.data.model.AnniversaryType
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/**
 * Databases written by the old SQLiteOpenHelper (versions 1-6) must open in Room with every record.
 */
@RunWith(AndroidJUnit4::class)
class DatabaseMigrationTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val date = LocalDate.of(1990, 6, 18).toEpochMillisUtc()
    private var database: AppDatabase? = null

    @Before
    @After
    fun cleanUp() {
        database?.close()
        context.deleteDatabase(AppDatabase.NAME)
    }

    /** The persons table as each old version had it. */
    private fun legacyDatabase(version: Int, block: SQLiteDatabase.() -> Unit) {
        val file = context.getDatabasePath(AppDatabase.NAME).apply { parentFile!!.mkdirs() }
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            val columns = mutableListOf(
                "_id INTEGER PRIMARY KEY AUTOINCREMENT", "name TEXT", "date INTEGER", "is_year_known INTEGER",
                "phone TEXT", "email TEXT", "time_stamp INTEGER",
            )
            if (version >= 3) columns += listOf("type TEXT DEFAULT 'BIRTHDAY'", "label TEXT DEFAULT 'Birthday'")
            if (version >= 4) columns += "contactId INTEGER DEFAULT 0"
            if (version >= 5) columns += "category TEXT DEFAULT 'Friends'"
            db.execSQL("CREATE TABLE persons (${columns.joinToString()})")
            if (version < 6) {
                db.execSQL("CREATE TABLE famous (_id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT, date INTEGER)")
                db.execSQL("INSERT INTO famous (name, date) VALUES ('Someone', 0)")
            }
            db.block()
            db.version = version
        }
    }

    private fun open(): AppDatabase = AppDatabase.create(context).also { database = it }

    private fun tables(db: AppDatabase): Set<String> =
        db.openHelper.readableDatabase.query("SELECT name FROM sqlite_master WHERE type='table'").use { cursor ->
            generateSequence { if (cursor.moveToNext()) cursor.getString(0) else null }.toSet()
        }

    @Test
    fun fromVersion6KeepsAllFields() = runBlocking {
        legacyDatabase(6) {
            execSQL(
                "INSERT INTO persons (name, date, is_year_known, phone, email, time_stamp, type, label, contactId, category) " +
                    "VALUES ('Ana', $date, 0, '123', 'ana@example.com', 42, 'ANNIVERSARY', 'Wedding', 7, 'Family')",
            )
        }
        val db = open()
        val ana = db.personDao().getAll().single().toPerson("Birthday")!!
        assertEquals("Ana", ana.name)
        assertEquals(LocalDate.of(1990, 6, 18), ana.date)
        assertEquals("123", ana.phoneNumber)
        assertEquals("ana@example.com", ana.email)
        assertEquals(42L, ana.timeStamp)
        assertEquals(AnniversaryType.ANNIVERSARY, ana.anniversaryType)
        assertEquals("Wedding", ana.anniversaryLabel)
        assertEquals(7L, ana.contactId)
        assertEquals("Family", ana.category)
    }

    @Test
    fun fromVersion5DropsFamous() = runBlocking {
        legacyDatabase(5) { execSQL("INSERT INTO persons (name, date, is_year_known, time_stamp) VALUES ('Ion', $date, 1, 1)") }
        val db = open()
        val ion = db.personDao().getAll().single().toPerson("Birthday")!!
        assertEquals(true, ion.yearUnknown)
        assertEquals("Friends", ion.category)
        assertFalse("famous" in tables(db))
    }

    @Test
    fun fromVersion2FillsMissingColumns() = runBlocking {
        legacyDatabase(2) { execSQL("INSERT INTO persons (name, date, is_year_known, time_stamp) VALUES ('Old', $date, 0, 5)") }
        val old = open().personDao().getAll().single().toPerson("Birthday")!!
        assertEquals(AnniversaryType.BIRTHDAY, old.anniversaryType)
        assertEquals("Birthday", old.anniversaryLabel)
        assertEquals("Friends", old.category)
        assertEquals(null, old.contactId)
    }

    @Test
    fun keepsRecordIdsSoNotificationsAndWidgetsStillPointToThem() = runBlocking {
        legacyDatabase(6) {
            execSQL("INSERT INTO persons (_id, name, date, is_year_known, time_stamp) VALUES (41, 'A', $date, 0, 1)")
            execSQL("INSERT INTO persons (_id, name, date, is_year_known, time_stamp) VALUES (57, 'B', $date, 0, 1)")
        }
        assertEquals(listOf(41L, 57L), open().personDao().getAll().map { it.id }.sorted())
    }

    @Test
    fun doesNotReuseIdsOfDeletedRecords() = runBlocking {
        legacyDatabase(6) {
            execSQL("INSERT INTO persons (_id, name, date, is_year_known, time_stamp) VALUES (41, 'A', $date, 0, 1)")
            execSQL("INSERT INTO persons (_id, name, date, is_year_known, time_stamp) VALUES (57, 'B', $date, 0, 1)")
            execSQL("DELETE FROM persons WHERE _id = 57")
        }
        assertEquals(58L, open().personDao().insert(newPerson()))
    }

    @Test
    fun doesNotReuseIdsWhenAllRecordsWereDeleted() = runBlocking {
        legacyDatabase(6) {
            execSQL("INSERT INTO persons (_id, name, date, is_year_known, time_stamp) VALUES (12, 'A', $date, 0, 1)")
            execSQL("DELETE FROM persons")
        }
        assertEquals(13L, open().personDao().insert(newPerson()))
    }

    private fun newPerson() =
        PersonEntity.from(Person(name = "New", date = LocalDate.of(2000, 1, 1), anniversaryLabel = "Birthday"))

    @Test
    fun freshInstall() = runBlocking {
        assertEquals(0, open().personDao().getAll().size)
    }
}
