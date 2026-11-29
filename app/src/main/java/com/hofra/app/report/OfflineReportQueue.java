package com.hofra.app.report;

import android.content.Context;
import android.util.Log;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

/**
 * Offline queue (US-01 task 1.2.3): every report is saved to disk first, then sent by
 * {@link ReportUploadWorker} when the phone has internet. Nothing is lost without network.
 */
public final class OfflineReportQueue {

    private static final String TAG = "HofraQueue";
    private final File dir;

    public OfflineReportQueue(Context context) {
        dir = new File(context.getFilesDir(), "report_queue");
        if (!dir.exists() && !dir.mkdirs()) Log.w(TAG, "Cannot create " + dir);
    }

    public synchronized void add(ReportDraft draft) throws IOException {
        try {
            File tmp = new File(dir, draft.id + ".tmp");
            try (FileOutputStream out = new FileOutputStream(tmp)) {
                out.write(draft.toJson().toString().getBytes(StandardCharsets.UTF_8));
            }
            File target = new File(dir, draft.id + ".json");
            if (!tmp.renameTo(target)) throw new IOException("Cannot save draft " + draft.id);
        } catch (JSONException e) {
            throw new IOException(e);
        }
    }

    /** Oldest first, so reports reach the server in the order they were taken. */
    public synchronized List<ReportDraft> pending() {
        List<ReportDraft> out = new ArrayList<>();
        File[] files = dir.listFiles((d, name) -> name.endsWith(".json"));
        if (files == null) return out;
        Arrays.sort(files, Comparator.comparingLong(File::lastModified));
        for (File f : files) {
            try {
                String json = readUtf8(f); // java.nio.file needs API 26, minSdk is 24
                out.add(ReportDraft.fromJson(new JSONObject(json)));
            } catch (IOException | JSONException e) {
                Log.w(TAG, "Dropping unreadable draft " + f.getName(), e);
                //noinspection ResultOfMethodCallIgnored
                f.delete();
            }
        }
        return out;
    }

    private static String readUtf8(File f) throws IOException {
        try (FileInputStream in = new FileInputStream(f);
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buf = new byte[4096];
            int n;
            while ((n = in.read(buf)) != -1) out.write(buf, 0, n);
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        }
    }

    public synchronized void remove(ReportDraft draft) {
        //noinspection ResultOfMethodCallIgnored
        new File(dir, draft.id + ".json").delete();
        //noinspection ResultOfMethodCallIgnored
        new File(draft.photoPath).delete();
    }

    public synchronized int size() {
        File[] files = dir.listFiles((d, name) -> name.endsWith(".json"));
        return files == null ? 0 : files.length;
    }
}
