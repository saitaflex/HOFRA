package com.hofra.app.nearby;

import com.google.android.gms.tasks.Task;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QuerySnapshot;

import java.util.ArrayList;
import java.util.List;

/**
 * Thin Firestore query wrapper for fetching nearby pothole tickets from the "tickets" collection.
 * All validation, Haversine filtering, and sorting live in {@link NearbyTicketFilter}.
 */
public class NearbyTicketsService {

    public static final String COLLECTION_TICKETS = "tickets";
    public static final double DEFAULT_RADIUS_KM = NearbyTicketFilter.DEFAULT_RADIUS_KM;

    private final FirebaseFirestore db;

    public NearbyTicketsService() {
        this(FirebaseFirestore.getInstance());
    }

    public NearbyTicketsService(FirebaseFirestore db) {
        if (db == null) {
            throw new IllegalArgumentException("FirebaseFirestore instance must not be null");
        }
        this.db = db;
    }

    /** Queries tickets within 5 km of (lat, lng), sorted nearest first. */
    public Task<List<NearbyTicket>> getNearbyTickets(double lat, double lng) {
        return getNearbyTickets(lat, lng, DEFAULT_RADIUS_KM);
    }

    /** Queries tickets within {@code radiusKm} of (lat, lng), sorted nearest first. */
    public Task<List<NearbyTicket>> getNearbyTickets(double lat, double lng, double radiusKm) {
        DistanceUtils.BoundingBox box = DistanceUtils.boundingBox(lat, lng, radiusKm);

        // Firestore supports range inequalities on one field without a composite index;
        // exact circular distance (including longitude/antimeridian) is applied in NearbyTicketFilter.
        return db.collection(COLLECTION_TICKETS)
                .whereGreaterThanOrEqualTo("latitude", box.minLat)
                .whereLessThanOrEqualTo("latitude", box.maxLat)
                .get()
                .continueWith(task -> {
                    if (!task.isSuccessful()) {
                        Exception e = task.getException();
                        throw e != null ? e : new IllegalStateException("Firestore query failed");
                    }
                    QuerySnapshot snapshot = task.getResult();
                    List<TicketRecord> candidates = new ArrayList<>();
                    if (snapshot != null) {
                        for (DocumentSnapshot doc : snapshot.getDocuments()) {
                            Double tLat = doc.getDouble("latitude");
                            Double tLng = doc.getDouble("longitude");
                            if (tLat == null || tLng == null) {
                                continue;
                            }
                            candidates.add(new TicketRecord(
                                    doc.getId(), tLat, tLng, doc.getString("status")));
                        }
                    }
                    return NearbyTicketFilter.filterAndSort(candidates, lat, lng, radiusKm);
                });
    }
}
