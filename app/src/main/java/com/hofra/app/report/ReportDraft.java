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

    public ReportDraft(String id, String photoPath, double latitude, double longitude,
                       float accuracyMeters, String note, String citizenId, long createdAtMillis) {
        this.id = id;
        this.photoPath = photoPath;
        this.latitude = latitude;
        this.longitude = longitude;
        this.accuracyMeters = accuracyMeters;
        this.note = note == null ? "" : note.trim();
        this.citizenId = citizenId;
        this.createdAtMillis = createdAtMillis;
    }

    public static ReportDraft create(String photoPath, double lat, double lng, float accuracy,
                                     String note, String citizenId) {
        return new ReportDraft(UUID.randomUUID().toString(), photoPath, lat, lng, accuracy,
                note, citizenId, System.currentTimeMillis());
    }

    JSONObject toJson() throws JSONException {
        return new JSONObject()
                .put("id", id).put("photoPath", photoPath)
                .put("latitude", latitude).put("longitude", longitude)
                .put("accuracy", (double) accuracyMeters).put("note", note)
                .put("citizenId", citizenId).put("createdAt", createdAtMillis);
    }

    static ReportDraft fromJson(JSONObject o) throws JSONException {
        return new ReportDraft(o.getString("id"), o.getString("photoPath"),
                o.getDouble("latitude"), o.getDouble("longitude"), (float) o.getDouble("accuracy"),
                o.optString("note", ""), o.getString("citizenId"), o.getLong("createdAt"));
    }
}
