package com.eblis.whenwasit.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.eblis.whenwasit.R

@Database(entities = [PersonEntity::class], version = AppDatabase.VERSION, exportSchema = true)
abstract class AppDatabase : RoomDatabase() {

    abstract fun personDao(): PersonDao

    companion object {
        /** Same file as the old SQLiteOpenHelper. */
        const val NAME = "my_db"

        /** Versions 1-6 were written by the old SQLiteOpenHelper; 7 is the first Room version. */
        const val VERSION = 7

        fun create(context: Context): AppDatabase {
            val app = context.applicationContext
            val migrations = (1 until VERSION).map { LegacyMigration(it, app.getString(R.string.birthday)) }
            return Room.databaseBuilder(app, AppDatabase::class.java, NAME)
                .addMigrations(*migrations.toTypedArray())
                .build()
        }
    }
}

/**
 * Moves a database from any SQLiteOpenHelper version to the Room schema.
 *
 * Old versions added columns with ALTER TABLE (with DEFAULT values), fresh installs created them
 * without defaults, and very old versions lack some columns entirely. Room checks the exact table
 * structure, so instead of patching we rebuild the table and copy whatever columns exist.
 * The old `famous` table (dropped in version 6) is dropped here too.
 */
class LegacyMigration(from: Int, private val defaultLabel: String) : Migration(from, AppDatabase.VERSION) {

    override fun migrate(db: SupportSQLiteDatabase) {
        val existing = mutableSetOf<String>()
        db.query("PRAGMA table_info(`persons`)").use { cursor ->
            val nameIndex = cursor.getColumnIndexOrThrow("name")
            while (cursor.moveToNext()) existing += cursor.getString(nameIndex)
        }

        // highest id ever used; ids of deleted records must not be given out again
        val lastId = if (existing.isEmpty()) 0L else lastAutoIncrementId(db)

        db.execSQL("DROP TABLE IF EXISTS `famous`")
        db.execSQL(CREATE_PERSONS.replace("`persons`", "`persons_new`"))

        if (existing.isNotEmpty()) {
            // value for each new column: the old column if present, else the default the old upgrades used
            val defaults = mapOf(
                "contactId" to "0",
                "type" to "'BIRTHDAY'",
                "label" to sqlString(defaultLabel),
                "category" to "'Friends'",
            )
            val columns = listOf(
                "_id", "contactId", "name", "date", "is_year_known", "phone",
                "type", "label", "email", "category", "time_stamp",
            )
            val select = columns.joinToString { column ->
                when {
                    column in existing -> "`$column`"
                    else -> defaults[column] ?: "NULL"
                }
            }
            db.execSQL(
                "INSERT INTO `persons_new` (${columns.joinToString { "`$it`" }}) SELECT $select FROM `persons`",
            )
            db.execSQL("DROP TABLE `persons`")
        }
        db.execSQL("ALTER TABLE `persons_new` RENAME TO `persons`")
        if (lastId > 0) restoreAutoIncrementId(db, lastId)
    }

    private fun lastAutoIncrementId(db: SupportSQLiteDatabase): Long {
        val hasSequence = db.query("SELECT 1 FROM sqlite_master WHERE type='table' AND name='sqlite_sequence'").use { it.moveToFirst() }
        if (!hasSequence) return 0
        return db.query("SELECT seq FROM sqlite_sequence WHERE name='persons'").use { if (it.moveToFirst()) it.getLong(0) else 0 }
    }

    /** Copying rows only records the highest copied id; put back the old, possibly higher, value. */
    private fun restoreAutoIncrementId(db: SupportSQLiteDatabase, lastId: Long) {
        val current = db.query("SELECT seq FROM sqlite_sequence WHERE name='persons'").use { if (it.moveToFirst()) it.getLong(0) else null }
        when {
            current == null -> db.execSQL("INSERT INTO sqlite_sequence (name, seq) VALUES ('persons', $lastId)")
            current < lastId -> db.execSQL("UPDATE sqlite_sequence SET seq = $lastId WHERE name='persons'")
        }
    }

    private fun sqlString(value: String) = "'" + value.replace("'", "''") + "'"

    companion object {
        /** Must match the table Room generates for [PersonEntity] (see schemas/.../7.json). */
        const val CREATE_PERSONS = "CREATE TABLE IF NOT EXISTS `persons` (" +
            "`_id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `contactId` INTEGER, `name` TEXT, " +
            "`date` INTEGER, `is_year_known` INTEGER, `phone` TEXT, `type` TEXT, `label` TEXT, " +
            "`email` TEXT, `category` TEXT, `time_stamp` INTEGER)"
    }
}
