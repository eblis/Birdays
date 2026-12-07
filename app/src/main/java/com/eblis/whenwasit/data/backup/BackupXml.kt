package com.eblis.whenwasit.data.backup

import android.util.Log
import android.util.Xml
import com.eblis.whenwasit.data.model.AnniversaryType
import com.eblis.whenwasit.data.model.Person
import org.xmlpull.v1.XmlPullParser
import java.io.Reader
import java.io.StringWriter
import java.time.LocalDate

/**
 * The backup file format. It must stay readable by older app versions and keep reading
 * backups they wrote, which may lack the label, type, category and timestamp fields.
 */
object BackupXml {

    private const val TAG = "WhenWasIt::Backup"

    private const val RECORDS = "records"
    private const val PERSON = "person"
    private const val NAME = "name"
    private const val DATE = "date"
    private const val YEAR_UNKNOWN = "year_unknown"
    private const val PHONE_NUMBER = "phone_number"
    private const val EMAIL = "email"
    private const val CATEGORY = "category"
    private const val ANNIVERSARY_LABEL = "anniversary_label"
    private const val ANNIVERSARY_TYPE = "anniversary_type"
    private const val TIMESTAMP = "timestamp"

    const val MIME_TYPE = "text/xml"

    /** Backups are XML, but file managers and cloud drives report them with different types. */
    val OPEN_MIME_TYPES = arrayOf("text/xml", "application/xml", "application/octet-stream")

    fun fileName(today: LocalDate = LocalDate.now()) = "whenwasit_backup_$today.xml"

    fun write(persons: List<Person>): String {
        val writer = StringWriter()
        val xml = Xml.newSerializer()
        xml.setOutput(writer)
        xml.startDocument("UTF-8", true)
        xml.startTag(null, RECORDS)
        for (person in persons) {
            xml.startTag(null, PERSON)
            fun tag(name: String, value: String) {
                xml.startTag(null, name)
                xml.text(value)
                xml.endTag(null, name)
            }
            tag(NAME, person.name)
            tag(DATE, person.date.toString())
            tag(YEAR_UNKNOWN, person.yearUnknown.toString())
            tag(PHONE_NUMBER, person.phoneNumber)
            tag(EMAIL, person.email)
            tag(CATEGORY, person.category)
            tag(ANNIVERSARY_LABEL, person.anniversaryLabel)
            tag(ANNIVERSARY_TYPE, person.anniversaryType.name)
            tag(TIMESTAMP, person.timeStamp.toString())
            xml.endTag(null, PERSON)
        }
        xml.endTag(null, RECORDS)
        xml.endDocument()
        xml.flush()
        return writer.toString()
    }

    /**
     * Reads persons from a backup. Records without a name or a valid date are skipped;
     * missing or invalid fields get defaults.
     */
    fun read(reader: Reader, defaultLabel: String, defaultCategory: String, now: Long = System.currentTimeMillis()): List<Person> {
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, true)
        parser.setInput(reader)

        val persons = mutableListOf<Person>()
        var fields: MutableMap<String, String>? = null
        while (parser.next() != XmlPullParser.END_DOCUMENT) {
            when (parser.eventType) {
                XmlPullParser.START_TAG -> when {
                    parser.name == PERSON -> fields = mutableMapOf()
                    fields != null -> fields[parser.name] = parser.nextText()
                }
                XmlPullParser.END_TAG -> if (parser.name == PERSON) {
                    fields?.let { toPerson(it, defaultLabel, defaultCategory, now + persons.size + 1) }
                        ?.let { persons += it }
                        ?: Log.w(TAG, "Skipping incomplete record $fields")
                    fields = null
                }
            }
        }
        return persons
    }

    private fun toPerson(fields: Map<String, String>, defaultLabel: String, defaultCategory: String, timeStamp: Long): Person? {
        val name = fields[NAME]?.takeIf { it.isNotBlank() } ?: return null
        val date = fields[DATE]?.trim()?.take(10)?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: return null
        return Person(
            name = name,
            date = date,
            yearUnknown = fields[YEAR_UNKNOWN].toBoolean(),
            phoneNumber = fields[PHONE_NUMBER].orEmpty(),
            email = fields[EMAIL].orEmpty(),
            category = fields[CATEGORY]?.takeIf { it.isNotBlank() } ?: defaultCategory,
            anniversaryLabel = fields[ANNIVERSARY_LABEL]?.takeIf { it.isNotBlank() } ?: defaultLabel,
            anniversaryType = fields[ANNIVERSARY_TYPE]?.let { runCatching { AnniversaryType.valueOf(it) }.getOrNull() }
                ?: AnniversaryType.BIRTHDAY,
            timeStamp = fields[TIMESTAMP]?.toLongOrNull()?.takeIf { it != 0L } ?: timeStamp,
        )
    }
}
