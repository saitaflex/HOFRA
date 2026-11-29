package com.hofra.app.report;

import androidx.annotation.WorkerThread;

import com.google.android.gms.tasks.Tasks;
import com.google.firebase.firestore.Blob;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.firebase.firestore.WriteBatch;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Report service (US-01 tasks 1.2.1 and 1.2.2) on Firestore.
 *
 * <pre>
 * photos/{photoId}   data (JPEG Blob), reportId, kind = BEFORE
 * reports/{reportId} ticketId, citizenId, note, latitude, longitude, accuracy, photoId, createdAt
 * tickets/{ticketId} latitude, longitude, status, reportCount, ownerId, createdAt, lastReportAt
 * </pre>
 */
public final class ReportRepository {

    public static final String TICKETS = "tickets";
    public static final String REPORTS = "reports";
    public static final String PHOTOS = "photos";
    /** Single owner for Sprint 1, same document Aziz uses for the FCM token (users/owner). */
    public static final String DEFAULT_OWNER_ID = "owner";

    public static final class Result {
        public final String reportId;
        public final String ticketId;
        public final boolean joinedExistingTicket;

        Result(String reportId, String ticketId, boolean joined) {
            this.reportId = reportId;
            this.ticketId = ticketId;
            this.joinedExistingTicket = joined;
        }
    }

    private final FirebaseFirestore db;

    public ReportRepository(FirebaseFirestore db) {
        this.db = db;
    }

    /** Blocking: call it from a background thread (the WorkManager worker). */
    @WorkerThread
    public Result submit(ReportDraft draft) throws IOException, ExecutionException,
            InterruptedException, TimeoutException {
        if (!GeoUtils.isValidCoordinate(draft.latitude, draft.longitude)) {
            throw new IllegalArgumentException("Invalid GPS position");
        }
        byte[] jpeg = ImageCompressor.compress(draft.photoPath);

        String existingTicketId = findTicketToJoin(draft.latitude, draft.longitude);

        DocumentReference reportRef = db.collection(REPORTS).document(draft.id); // id = idempotent retry
        DocumentReference photoRef = db.collection(PHOTOS).document(draft.id);
        boolean joined = existingTicketId != null;
        DocumentReference ticketRef = joined
                ? db.collection(TICKETS).document(existingTicketId)
                : db.collection(TICKETS).document();

        WriteBatch batch = db.batch();

        Map<String, Object> photo = new HashMap<>();
        photo.put("data", Blob.fromBytes(jpeg));
        photo.put("reportId", reportRef.getId());
        photo.put("ticketId", ticketRef.getId());
        photo.put("kind", "BEFORE");
        photo.put("createdAt", FieldValue.serverTimestamp());
        batch.set(photoRef, photo);

        Map<String, Object> report = new HashMap<>();
        report.put("ticketId", ticketRef.getId());
        report.put("citizenId", draft.citizenId);
        report.put("note", draft.note);
        report.put("latitude", draft.latitude);
        report.put("longitude", draft.longitude);
        report.put("accuracy", draft.accuracyMeters);
        report.put("photoId", photoRef.getId());
        report.put("takenAt", draft.createdAtMillis);
        report.put("createdAt", FieldValue.serverTimestamp());
        batch.set(reportRef, report);

        if (joined) {
            Map<String, Object> update = new HashMap<>();
            update.put("reportCount", FieldValue.increment(1));
            update.put("lastReportAt", FieldValue.serverTimestamp());
            batch.update(ticketRef, update);
        } else {
            Map<String, Object> ticket = new HashMap<>();
            ticket.put("latitude", draft.latitude);
            ticket.put("longitude", draft.longitude);
            ticket.put("status", TicketStatus.PENDING.name());
            ticket.put("reportCount", 1);
            ticket.put("ownerId", DEFAULT_OWNER_ID);
            ticket.put("firstPhotoId", photoRef.getId());
            ticket.put("createdAt", FieldValue.serverTimestamp());
            ticket.put("lastReportAt", FieldValue.serverTimestamp());
            batch.set(ticketRef, ticket);
        }

        Tasks.await(batch.commit(), 30, TimeUnit.SECONDS);
        return new Result(reportRef.getId(), ticketRef.getId(), joined);
    }

    /** Range query on latitude only (no composite index needed), then exact filter in Java. */
    @WorkerThread
    String findTicketToJoin(double lat, double lng) throws ExecutionException,
            InterruptedException, TimeoutException {
        double dLat = GeoUtils.latitudeDelta(DuplicateFinder.RADIUS_METERS * 1.5);
        QuerySnapshot snap = Tasks.await(db.collection(TICKETS)
                .whereGreaterThanOrEqualTo("latitude", lat - dLat)
                .whereLessThanOrEqualTo("latitude", lat + dLat)
                .get(), 30, TimeUnit.SECONDS);
        List<DuplicateFinder.Candidate> candidates = new ArrayList<>();
        for (DocumentSnapshot doc : snap.getDocuments()) {
            Double tLat = doc.getDouble("latitude");
            Double tLng = doc.getDouble("longitude");
            if (tLat == null || tLng == null) continue;
            candidates.add(new DuplicateFinder.Candidate(doc.getId(), tLat, tLng,
                    TicketStatus.fromString(doc.getString("status"))));
        }
        return DuplicateFinder.findTicketToJoin(candidates, lat, lng, DuplicateFinder.RADIUS_METERS);
    }
}
