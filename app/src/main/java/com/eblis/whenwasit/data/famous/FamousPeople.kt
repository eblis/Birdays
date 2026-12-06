package com.eblis.whenwasit.data.famous

import android.content.Context
import android.util.Log
import com.eblis.whenwasit.R
import com.eblis.whenwasit.data.model.FamousPerson
import org.xmlpull.v1.XmlPullParser
import java.time.LocalDate
import java.time.MonthDay
import java.time.format.DateTimeParseException

/**
 * Famous people born on a given day, read from res/xml/famous.xml.
 * Names are string resources, resolved on every lookup so they follow the current language.
 */
object FamousPeople {

    private const val TAG = "FamousPeople"

    private class Entry(val date: LocalDate, val nameRes: Int)

    @Volatile
    private var byDay: Map<MonthDay, List<Entry>>? = null

    fun bornOn(context: Context, day: LocalDate): List<FamousPerson> =
        load(context)[MonthDay.from(day)].orEmpty().map { FamousPerson(context.getString(it.nameRes), it.date) }

    private fun load(context: Context): Map<MonthDay, List<Entry>> {
        byDay?.let { return it }
        synchronized(this) {
            byDay?.let { return it }
            val result = mutableMapOf<MonthDay, MutableList<Entry>>()
            try {
                context.resources.getXml(R.xml.famous).use { parser ->
                    while (parser.next() != XmlPullParser.END_DOCUMENT) {
                        if (parser.eventType != XmlPullParser.START_TAG || parser.name != "person") continue
                        val date = parser.getAttributeValue(null, "date")
                        try {
                            val birth = LocalDate.parse(date)
                            val nameRes = parser.getAttributeResourceValue(null, "name", 0)
                            result.getOrPut(MonthDay.from(birth)) { mutableListOf() } += Entry(birth, nameRes)
                        } catch (ex: DateTimeParseException) {
                            Log.w(TAG, "Skipping famous person with invalid date '$date' at line ${parser.lineNumber}")
                        }
                    }
                }
            } catch (ex: Exception) {
                Log.e(TAG, "Could not load famous people", ex)
            }
            return result.also { byDay = it }
        }
    }
}
