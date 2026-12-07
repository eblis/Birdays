package com.eblis.whenwasit.data.backup

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.eblis.whenwasit.R
import com.eblis.whenwasit.data.BirthdayRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

/** Exports to and restores from a document picked with the system file picker. */
class BackupManager(private val context: Context, private val repository: BirthdayRepository) {

    /** Writes all records to [destination]; returns the file's display name. */
    suspend fun export(destination: Uri): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val xml = BackupXml.write(repository.all())
            // "wt" truncates the file if the user picked an existing one
            context.contentResolver.openOutputStream(destination, "wt")?.use { it.write(xml.toByteArray(Charsets.UTF_8)) }
                ?: throw IOException("Cannot write $destination")
            displayName(destination)
        }
    }

    /** Adds the records from [source] that aren't saved yet; returns how many were added. */
    suspend fun restore(source: Uri): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val persons = context.contentResolver.openInputStream(source)?.reader(Charsets.UTF_8)?.use { reader ->
                BackupXml.read(reader, context.getString(R.string.birthday), context.getString(R.string.friends))
            } ?: throw IOException("Cannot read $source")
            repository.addMissing(persons)
        }
    }

    private fun displayName(uri: Uri): String =
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        } ?: uri.lastPathSegment.orEmpty()
}
