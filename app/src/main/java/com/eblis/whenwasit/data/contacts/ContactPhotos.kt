package com.eblis.whenwasit.data.contacts

import android.content.ContentUris
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.provider.ContactsContract
import android.util.LruCache
import java.util.concurrent.ConcurrentHashMap

/** Contact photo thumbnails, cached in memory. Call [load] off the main thread. */
object ContactPhotos {

    /** Up to 1/16 of the app's memory, in kilobytes. */
    private val cache = object : LruCache<Long, Bitmap>((Runtime.getRuntime().maxMemory() / 1024 / 16).toInt()) {
        override fun sizeOf(key: Long, value: Bitmap) = value.byteCount / 1024
    }

    /** Contacts known to have no photo, so they aren't queried again. */
    private val noPhoto: MutableSet<Long> = ConcurrentHashMap.newKeySet()

    fun cached(contactId: Long): Bitmap? = cache.get(contactId)

    fun load(context: Context, contactId: Long, highRes: Boolean = false): Bitmap? {
        if (contactId <= 0 || contactId in noPhoto) return null
        if (!highRes) cache.get(contactId)?.let { return it }
        val bitmap = try {
            val uri = ContentUris.withAppendedId(ContactsContract.Contacts.CONTENT_URI, contactId)
            ContactsContract.Contacts.openContactPhotoInputStream(context.contentResolver, uri, highRes)
                ?.use(BitmapFactory::decodeStream)
        } catch (ex: Exception) {
            null
        }
        when {
            bitmap == null -> noPhoto += contactId
            !highRes -> cache.put(contactId, bitmap)
        }
        return bitmap
    }

    fun clear() {
        cache.evictAll()
        noPhoto.clear()
    }
}
