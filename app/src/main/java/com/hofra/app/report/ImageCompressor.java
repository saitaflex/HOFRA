package com.hofra.app.report;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;

import androidx.exifinterface.media.ExifInterface;

import java.io.ByteArrayOutputStream;
import java.io.IOException;

/**
 * Shrinks a camera photo to a JPEG small enough for one Firestore document (< 1 MiB),
 * keeping the right orientation. Works on the free Firebase plan (no Cloud Storage needed).
 */
public final class ImageCompressor {

    public static final int MAX_SIDE_PX = 1280;
    public static final int MAX_BYTES = 700 * 1024;

    private ImageCompressor() { }

    /** Largest power of two that keeps both sides >= maxSide (pure, unit-tested). */
    public static int computeInSampleSize(int width, int height, int maxSide) {
        int sample = 1;
        while (width / (sample * 2) >= maxSide && height / (sample * 2) >= maxSide) {
            sample *= 2;
        }
        return sample;
    }

    public static byte[] compress(String path) throws IOException {
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(path, bounds);
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            throw new IOException("Not an image: " + path);
        }

        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inSampleSize = computeInSampleSize(bounds.outWidth, bounds.outHeight, MAX_SIDE_PX);
        Bitmap bitmap = BitmapFactory.decodeFile(path, opts);
        if (bitmap == null) throw new IOException("Cannot decode " + path);

        bitmap = scaleDown(bitmap, MAX_SIDE_PX);
        bitmap = rotateFromExif(bitmap, path);

        int quality = 80;
        byte[] bytes;
        do {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out);
            bytes = out.toByteArray();
            quality -= 10;
        } while (bytes.length > MAX_BYTES && quality >= 30);
        bitmap.recycle();
        if (bytes.length > MAX_BYTES) throw new IOException("Photo still too large after compression");
        return bytes;
    }

    private static Bitmap scaleDown(Bitmap src, int maxSide) {
        int w = src.getWidth(), h = src.getHeight();
        int longest = Math.max(w, h);
        if (longest <= maxSide) return src;
        float ratio = (float) maxSide / longest;
        Bitmap scaled = Bitmap.createScaledBitmap(src, Math.round(w * ratio), Math.round(h * ratio), true);
        if (scaled != src) src.recycle();
        return scaled;
    }

    private static Bitmap rotateFromExif(Bitmap src, String path) throws IOException {
        int orientation = new ExifInterface(path)
                .getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
        int degrees;
        switch (orientation) {
            case ExifInterface.ORIENTATION_ROTATE_90: degrees = 90; break;
            case ExifInterface.ORIENTATION_ROTATE_180: degrees = 180; break;
            case ExifInterface.ORIENTATION_ROTATE_270: degrees = 270; break;
            default: return src;
        }
        Matrix m = new Matrix();
        m.postRotate(degrees);
        Bitmap rotated = Bitmap.createBitmap(src, 0, 0, src.getWidth(), src.getHeight(), m, true);
        if (rotated != src) src.recycle();
        return rotated;
    }
}
