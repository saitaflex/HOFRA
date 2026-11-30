package com.hofra.app.ticket;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.LruCache;
import android.widget.ImageView;

import com.google.firebase.firestore.Blob;
import com.google.firebase.firestore.FirebaseFirestore;
import com.hofra.app.core.Fs;

/** Loads a photo stored as a JPEG Blob in photos/{id}, with a small memory cache. */
public final class PhotoLoader {
    private static final LruCache<String, Bitmap> CACHE = new LruCache<String, Bitmap>(24 * 1024 * 1024) {
        @Override protected int sizeOf(String key, Bitmap b) { return b.getByteCount(); }
    };

    private PhotoLoader() { }

    public static void into(String photoId, ImageView view) {
        view.setTag(photoId);
        if (photoId == null) return;
        Bitmap cached = CACHE.get(photoId);
        if (cached != null) { view.setImageBitmap(cached); return; }
        FirebaseFirestore.getInstance().collection(Fs.PHOTOS).document(photoId).get().addOnSuccessListener(d -> {
            Blob blob = d.getBlob("data");
            if (blob == null) return;
            byte[] bytes = blob.toBytes();
            Bitmap bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
            if (bmp == null) return;
            CACHE.put(photoId, bmp);
            if (photoId.equals(view.getTag())) view.setImageBitmap(bmp);
        });
    }
}
