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
    /** Used only when no owner account exists yet; the ticket is reassigned when an owner signs up. */
    public static final String UNASSIGNED_OWNER = "unassigned";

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
        String ownerId = existingTicketId == null ? findOwner() : null;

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
        report.put("aiConfidence", draft.aiConfidence);
        if (draft.severity != null) report.put("severity", draft.severity);
        report.put("createdAt", FieldValue.serverTimestamp());
        batch.set(reportRef, report);

        if (joined) {
            Map<String, Object> update = new HashMap<>();
            update.put("reportCount", FieldValue.increment(1));
            update.put("reporterIds", FieldValue.arrayUnion(draft.citizenId));
            update.put("lastReportAt", FieldValue.serverTimestamp());
            batch.update(ticketRef, update);
        } else {
            Map<String, Object> ticket = new HashMap<>();
            ticket.put("latitude", draft.latitude);
            ticket.put("longitude", draft.longitude);
            ticket.put("status", TicketStatus.PENDING.name());
            ticket.put("reportCount", 1);
            ticket.put("reporterIds", java.util.Collections.singletonList(draft.citizenId));
            ticket.put("ownerId", ownerId);
            if (draft.severity != null) ticket.put("severity", draft.severity);
            // AI could not confirm a pothole: the citizen chose to send anyway, an administrator reviews it.
            ticket.put("flagged", draft.aiConfidence >= 0 && draft.aiConfidence < com.hofra.app.ai.PotholeVerdict.POTHOLE_THRESHOLD);
            ticket.put("firstPhotoId", photoRef.getId());
            ticket.put("createdAt", FieldValue.serverTimestamp());
            ticket.put("lastReportAt", FieldValue.serverTimestamp());
            batch.set(ticketRef, ticket);
        }

        Tasks.await(batch.commit(), 30, TimeUnit.SECONDS);
        return new Result(reportRef.getId(), ticketRef.getId(), joined);
    }

    /** The street owner responsible for new tickets (first OWNER account; zones can refine this later). */
    @WorkerThread
    String findOwner() throws ExecutionException, InterruptedException, TimeoutException {
        QuerySnapshot owners = Tasks.await(db.collection(com.hofra.app.core.Fs.USERS)
                .whereEqualTo(com.hofra.app.core.Fs.ROLE, com.hofra.app.core.Role.OWNER.name()).limit(1).get(),
                30, TimeUnit.SECONDS);
        return owners.isEmpty() ? UNASSIGNED_OWNER : owners.getDocuments().get(0).getId();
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
