package com.eblis.whenwasit.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.eblis.whenwasit.data.model.AnniversaryType
import com.eblis.whenwasit.data.model.Person
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * Row of the `persons` table. Column names and types match the table created by the old
 * SQLiteOpenHelper, so existing databases keep working. Everything except the id is nullable
 * because old rows may have gaps.
 */
@Entity(tableName = "persons")
data class PersonEntity(
    @PrimaryKey(autoGenerate = true) @ColumnInfo(name = "_id") val id: Long = 0,
    @ColumnInfo(name = "contactId") val contactId: Long? = null,
    @ColumnInfo(name = "name") val name: String? = null,
    /** Midnight UTC of the date, in epoch millis. */
    @ColumnInfo(name = "date") val date: Long? = null,
    /** Despite the name, 1 means the year is unknown (kept for compatibility). */
    @ColumnInfo(name = "is_year_known") val yearUnknown: Int? = null,
    @ColumnInfo(name = "phone") val phone: String? = null,
    @ColumnInfo(name = "type") val type: String? = null,
    @ColumnInfo(name = "label") val label: String? = null,
    @ColumnInfo(name = "email") val email: String? = null,
    @ColumnInfo(name = "category") val category: String? = null,
    @ColumnInfo(name = "time_stamp") val timeStamp: Long? = null,
) {
    /** Returns null for rows without a name or date, which can't be shown. */
    fun toPerson(defaultLabel: String): Person? {
        val day = date?.let { java.time.Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate() } ?: return null
        return Person(
            id = id,
            contactId = contactId?.takeIf { it > 0 },
            name = name ?: return null,
            date = day,
            yearUnknown = yearUnknown == 1,
            phoneNumber = phone.orEmpty(),
            email = email.orEmpty(),
            anniversaryLabel = label?.takeIf { it.isNotBlank() } ?: defaultLabel,
            anniversaryType = type?.let { runCatching { AnniversaryType.valueOf(it) }.getOrNull() } ?: AnniversaryType.BIRTHDAY,
            category = category.orEmpty(),
            timeStamp = timeStamp ?: 0,
        )
    }

    companion object {
        fun from(person: Person) = PersonEntity(
            id = person.id,
            contactId = person.contactId ?: 0,
            name = person.name,
            date = person.date.toEpochMillisUtc(),
            yearUnknown = if (person.yearUnknown) 1 else 0,
            phone = person.phoneNumber,
            type = person.anniversaryType.name,
            label = person.anniversaryLabel,
            email = person.email,
            category = person.category,
            timeStamp = person.timeStamp,
        )
    }
}

fun LocalDate.toEpochMillisUtc(): Long = atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
