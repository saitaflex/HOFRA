package com.hofra.app.report;

import java.util.List;

/**
 * FR-03 / US-01: a new report within {@link #RADIUS_METERS} of an open ticket joins that ticket
 * instead of creating a duplicate. Pure logic, unit-tested.
 */
public final class DuplicateFinder {

    public static final double RADIUS_METERS = 20d;

    /** Minimal view of a ticket needed for the decision. */
    public static final class Candidate {
        public final String id;
        public final double latitude;
        public final double longitude;
        public final TicketStatus status;

        public Candidate(String id, double latitude, double longitude, TicketStatus status) {
            this.id = id;
            this.latitude = latitude;
            this.longitude = longitude;
            this.status = status;
        }
    }

    private DuplicateFinder() { }

    /**
     * Returns the id of the closest open ticket within {@code radiusMeters}, or {@code null}
     * when the report should create a new ticket.
     */
    public static String findTicketToJoin(List<Candidate> candidates,
                                          double latitude, double longitude, double radiusMeters) {
        String bestId = null;
        double bestDistance = Double.MAX_VALUE;
        for (Candidate c : candidates) {
            if (c == null || c.status == null || !c.status.isOpen()) continue;
            double d = GeoUtils.distanceMeters(latitude, longitude, c.latitude, c.longitude);
            if (d <= radiusMeters && d < bestDistance) {
                bestDistance = d;
                bestId = c.id;
            }
        }
        return bestId;
    }
}
