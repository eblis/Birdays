package com.eblis.whenwasit.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.eblis.whenwasit.data.backup.BackupXml
import com.eblis.whenwasit.data.model.AnniversaryType
import com.eblis.whenwasit.data.model.Person
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.io.StringReader
import java.time.LocalDate

/** The backup format must stay readable by every app version. */
@RunWith(AndroidJUnit4::class)
class BackupXmlTest {

    private fun read(xml: String, now: Long = 1000) = BackupXml.read(StringReader(xml), "Birthday", "Friends", now)

    @Test
    fun exportThenRestoreKeepsAllFields() {
        val original = listOf(
            Person(name = "Ana & <Ion>", date = LocalDate.of(1990, 6, 18), phoneNumber = "+40 712", email = "ana@example.com",
                category = "Family", anniversaryLabel = "Birthday", timeStamp = 111),
            Person(name = "Wedding", date = LocalDate.of(2000, 2, 29), yearUnknown = true, category = "Friends",
                anniversaryLabel = "Anniversary", anniversaryType = AnniversaryType.ANNIVERSARY, timeStamp = 222),
        )
        // ids aren't part of the backup
        assertEquals(original, read(BackupXml.write(original)))
    }

    @Test
    fun oldBackupWithoutNewerFieldsGetsDefaults() {
        val old = read(
            "<?xml version='1.0' encoding='UTF-8' standalone='yes' ?><records><person><name>Old</name><date>1980-01-02</date>" +
                "<year_unknown>false</year_unknown><phone_number></phone_number><email></email></person></records>",
        ).single()
        assertEquals(LocalDate.of(1980, 1, 2), old.date)
        assertEquals(AnniversaryType.BIRTHDAY, old.anniversaryType)
        assertEquals("Birthday", old.anniversaryLabel)
        assertEquals("Friends", old.category)
        assertEquals(1001L, old.timeStamp)
    }

    @Test
    fun invalidRecordsAreSkippedAndBadValuesIgnored() {
        val restored = read(
            "<records><person><name>No date</name></person>" +
                "<person><name>Bad type</name><date>1980-01-02</date><anniversary_type>NOPE</anniversary_type><timestamp>x</timestamp></person>" +
                "<person><date>1980-01-02</date></person></records>",
        )
        assertEquals(listOf("Bad type"), restored.map { it.name })
        assertEquals(AnniversaryType.BIRTHDAY, restored.single().anniversaryType)
    }

    @Test
    fun fileNameHasTheDate() = assertEquals("whenwasit_backup_2026-12-06.xml", BackupXml.fileName(LocalDate.of(2026, 12, 6)))
}
