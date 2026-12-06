package com.eblis.whenwasit.utils;

import android.content.Context;
import android.graphics.Bitmap;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.view.View;
import android.widget.ImageView;

import com.eblis.whenwasit.models.Person;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

/**
 * Loads contact photos for list rows off the main thread and keeps them in memory,
 * so scrolling doesn't query the contacts provider for every row.
 */
public final class ContactPhotoLoader {

    private static final Executor EXECUTOR = Executors.newFixedThreadPool(2);
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    /** Up to 1/16 of the app's memory, in kilobytes. */
    private static final LruCache<Long, Bitmap> CACHE =
            new LruCache<Long, Bitmap>((int) (Runtime.getRuntime().maxMemory() / 1024 / 16)) {
                @Override
                protected int sizeOf(Long key, Bitmap bitmap) {
                    return bitmap.getByteCount() / 1024;
                }
            };

    /** Contacts known to have no photo, so they aren't queried again. */
    private static final Set<Long> NO_PHOTO = ConcurrentHashMap.newKeySet();

    private ContactPhotoLoader() {
    }

    /**
     * Shows the person's contact photo in the view, or hides the view if there is none.
     * Safe with recycled views: a late result is ignored if the view was rebound meanwhile.
     */
    public static void load(final ImageView view, final Person person) {
        final Long contactId = person.getContactId();
        view.setTag(contactId);
        if (contactId == null || contactId <= 0 || NO_PHOTO.contains(contactId)) {
            show(view, null);
            return;
        }
        final Bitmap cached = CACHE.get(contactId);
        if (cached != null) {
            show(view, cached);
            return;
        }
        show(view, null);
        final Context context = view.getContext().getApplicationContext();
        EXECUTOR.execute(() -> {
            final Bitmap picture = Utils.getContactPicture(context, person);
            if (picture != null) {
                CACHE.put(contactId, picture);
            } else {
                NO_PHOTO.add(contactId);
            }
            MAIN.post(() -> {
                if (contactId.equals(view.getTag())) {
                    show(view, picture);
                }
            });
        });
    }

    /**
     * Forgets cached photos, e.g. after contacts were re-imported.
     */
    public static void clear() {
        CACHE.evictAll();
        NO_PHOTO.clear();
    }

    private static void show(ImageView view, Bitmap picture) {
        view.setImageBitmap(picture);
        view.setVisibility(picture != null ? View.VISIBLE : View.GONE);
    }
}
