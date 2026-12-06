package com.eblis.whenwasit.data.model

import java.time.LocalDate

enum class AnniversaryType { BIRTHDAY, ANNIVERSARY }

/**
 * How the age is shown. The order matters: old settings stored the position ("1" = FUTURE).
 */
enum class DisplayedAge { CURRENT, FUTURE, TURNING }

/**
 * A birthday or anniversary.
 *
 * @property id database row id, [NEW_ID] while not saved yet
 * @property contactId id in the device Contacts, or null when added by hand
 * @property yearUnknown the date's year is a placeholder ([DEFAULT_YEAR])
 * @property timeStamp creation time; kept for backups, not used to identify records
 */
data class Person(
    val id: Long = NEW_ID,
    val contactId: Long? = null,
    val name: String,
    val date: LocalDate,
    val yearUnknown: Boolean = false,
    val phoneNumber: String = "",
    val email: String = "",
    val anniversaryLabel: String,
    val anniversaryType: AnniversaryType = AnniversaryType.BIRTHDAY,
    val category: String = "",
    val timeStamp: Long = System.currentTimeMillis(),
) {
    val isSaved: Boolean get() = id != NEW_ID

    val hasContact: Boolean get() = contactId != null && contactId > 0

    /**
     * Same anniversary as [other]: name and label match ignoring case, and the date is equal.
     * Used to avoid duplicates when importing contacts or restoring a backup.
     */
    fun isSameAnniversaryAs(other: Person): Boolean =
        name.equals(other.name, ignoreCase = true) &&
            anniversaryLabel.equals(other.anniversaryLabel, ignoreCase = true) &&
            date == other.date

    companion object {
        const val NEW_ID = 0L

        /** Year used when the real year is unknown; a leap year, so Feb 29 is valid. */
        const val DEFAULT_YEAR = 2000
    }
}

/** A famous person from res/xml/famous.xml, with the name already resolved. */
data class FamousPerson(val name: String, val date: LocalDate)
