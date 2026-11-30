package com.hofra.app.ai;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;

import androidx.annotation.WorkerThread;
import androidx.exifinterface.media.ExifInterface;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.FloatBuffer;
import java.util.Collections;

import ai.onnxruntime.OnnxTensor;
import ai.onnxruntime.OrtEnvironment;
import ai.onnxruntime.OrtException;
import ai.onnxruntime.OrtSession;

/**
 * On-device AI photo check (US-12): YOLOv8n pothole model (keremberke/yolov8n-pothole-segmentation,
 * exported to ONNX) run with ONNX Runtime. No server, no cost, works offline.
 */
public final class PotholeDetector implements AutoCloseable {

    private static final String MODEL = "pothole_yolov8n.onnx";
    private static final int SIZE = 640;
    private static volatile PotholeDetector instance;

    private final OrtEnvironment env;
    private final OrtSession session;

    private PotholeDetector(Context c) throws IOException, OrtException {
        env = OrtEnvironment.getEnvironment();
        OrtSession.SessionOptions opts = new OrtSession.SessionOptions();
        opts.setIntraOpNumThreads(2);   // leave CPU for the UI thread on small phones
        session = env.createSession(modelFile(c).getAbsolutePath(), opts);
    }

    /** Copies the model out of the APK once, so ONNX Runtime maps it from disk instead of a 13 MB array. */
    private static File modelFile(Context c) throws IOException {
        File f = new File(c.getFilesDir(), MODEL);
        long expected;
        try (InputStream in = c.getAssets().open(MODEL)) { expected = in.available(); }
        if (f.exists() && f.length() == expected) return f;
        File tmp = new File(c.getFilesDir(), MODEL + ".tmp");
        try (InputStream in = c.getAssets().open(MODEL); OutputStream out = new FileOutputStream(tmp)) {
            byte[] buf = new byte[1 << 16];
            int r;
            while ((r = in.read(buf)) != -1) out.write(buf, 0, r);
        }
        if (!tmp.renameTo(f)) throw new IOException("Cannot install AI model");
        return f;
    }

    /** Loads the model in the background so the first photo check is fast. Safe to call many times. */
    public static void warmUp(Context c) {
        Thread t = new Thread(() -> {
            android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND);
            try { get(c); } catch (Exception ignored) { /* reported when the check really runs */ }
        }, "hofra-ai-warmup");
        t.start();
    }

    public static PotholeDetector get(Context c) throws IOException, OrtException {
        if (instance == null) {
            synchronized (PotholeDetector.class) {
                if (instance == null) instance = new PotholeDetector(c.getApplicationContext());
            }
        }
        return instance;
    }

    @WorkerThread
    public PotholeVerdict analyse(String photoPath) throws IOException, OrtException {
        Bitmap src = loadOriented(photoPath);
        try {
            return analyse(src);
        } finally {
            src.recycle();
        }
    }

    @WorkerThread
    public PotholeVerdict analyse(Bitmap src) throws OrtException {
        float[] input = letterbox(src);
        try (OnnxTensor t = OnnxTensor.createTensor(env, FloatBuffer.wrap(input), new long[]{1, 3, SIZE, SIZE});
             OrtSession.Result r = session.run(Collections.singletonMap("images", t))) {
            float[][][] out = (float[][][]) r.get(0).getValue(); // [1][37][8400]
            return PotholeVerdict.fromOutput(out[0], SIZE);
        }
    }

    /** Same preprocessing as the model's training: keep ratio, pad with grey (114), RGB / 255, CHW. */
    private static float[] letterbox(Bitmap src) {
        float r = (float) SIZE / Math.max(src.getWidth(), src.getHeight());
        int nw = Math.round(src.getWidth() * r), nh = Math.round(src.getHeight() * r);
        Bitmap canvasBmp = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(canvasBmp);
        canvas.drawColor(Color.rgb(114, 114, 114));
        Bitmap scaled = Bitmap.createScaledBitmap(src, nw, nh, true);
        canvas.drawBitmap(scaled, (SIZE - nw) / 2f, (SIZE - nh) / 2f, null);
        if (scaled != src) scaled.recycle();
        int[] px = new int[SIZE * SIZE];
        canvasBmp.getPixels(px, 0, SIZE, 0, 0, SIZE, SIZE);
        canvasBmp.recycle();
        float[] chw = new float[3 * SIZE * SIZE];
        int plane = SIZE * SIZE;
        for (int i = 0; i < plane; i++) {
            int p = px[i];
            chw[i] = ((p >> 16) & 0xFF) / 255f;
            chw[plane + i] = ((p >> 8) & 0xFF) / 255f;
            chw[2 * plane + i] = (p & 0xFF) / 255f;
        }
        return chw;
    }

    private static Bitmap loadOriented(String path) throws IOException {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(path, o);
        o.inSampleSize = Math.max(1, Math.min(o.outWidth, o.outHeight) / (SIZE * 2));
        o.inJustDecodeBounds = false;
        Bitmap b = BitmapFactory.decodeFile(path, o);
        if (b == null) throw new IOException("Cannot decode photo");
        int orientation = new ExifInterface(path).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
        int deg = orientation == ExifInterface.ORIENTATION_ROTATE_90 ? 90
                : orientation == ExifInterface.ORIENTATION_ROTATE_180 ? 180
                : orientation == ExifInterface.ORIENTATION_ROTATE_270 ? 270 : 0;
        if (deg == 0) return b;
        Matrix m = new Matrix();
        m.postRotate(deg);
        Bitmap rot = Bitmap.createBitmap(b, 0, 0, b.getWidth(), b.getHeight(), m, true);
        if (rot != b) b.recycle();
        return rot;
    }

    @Override
    public void close() throws OrtException {
        session.close();
    }
}
