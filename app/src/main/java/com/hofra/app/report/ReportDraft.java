package com.hofra.app.report;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.UUID;

/** A report written on the phone, waiting to be sent (kept on disk by {@link OfflineReportQueue}). */
public final class ReportDraft {

    public final String id;
    public final String photoPath;
    public final double latitude;
    public final double longitude;
    public final float accuracyMeters;
    public final String note;
    public final String citizenId;
    public final long createdAtMillis;
    /** On-device AI result (US-12); -1 when the check could not run. */
    public final float aiConfidence;
    public final String severity;

    public ReportDraft(String id, String photoPath, double latitude, double longitude,
                       float accuracyMeters, String note, String citizenId, long createdAtMillis,
                       float aiConfidence, String severity) {
        this.id = id;
        this.photoPath = photoPath;
        this.latitude = latitude;
        this.longitude = longitude;
        this.accuracyMeters = accuracyMeters;
        this.note = note == null ? "" : note.trim();
        this.citizenId = citizenId;
        this.createdAtMillis = createdAtMillis;
        this.aiConfidence = aiConfidence;
        this.severity = severity;
    }

    public static ReportDraft create(String photoPath, double lat, double lng, float accuracy,
                                     String note, String citizenId, float aiConfidence, String severity) {
        return new ReportDraft(UUID.randomUUID().toString(), photoPath, lat, lng, accuracy,
                note, citizenId, System.currentTimeMillis(), aiConfidence, severity);
    }

    JSONObject toJson() throws JSONException {
        return new JSONObject()
                .put("id", id).put("photoPath", photoPath)
                .put("latitude", latitude).put("longitude", longitude)
                .put("accuracy", (double) accuracyMeters).put("note", note)
                .put("citizenId", citizenId).put("createdAt", createdAtMillis)
                .put("aiConfidence", (double) aiConfidence).put("severity", severity == null ? "" : severity);
    }

    static ReportDraft fromJson(JSONObject o) throws JSONException {
        return new ReportDraft(o.getString("id"), o.getString("photoPath"),
                o.getDouble("latitude"), o.getDouble("longitude"), (float) o.getDouble("accuracy"),
                o.optString("note", ""), o.getString("citizenId"), o.getLong("createdAt"),
                (float) o.optDouble("aiConfidence", -1), emptyToNull(o.optString("severity", "")));
    }

    private static String emptyToNull(String s) {
        return s == null || s.isEmpty() ? null : s;
    }
}
