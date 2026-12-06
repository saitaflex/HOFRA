package com.hofra.app.nearby;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * Pure filtering and nearest-first sorting for pothole tickets within a search radius.
 * Boundary is inclusive ({@code distanceMeters <= radiusKm * 1000.0}).
 */
public final class NearbyTicketFilter {

    public static final double DEFAULT_RADIUS_KM = 5.0;
    private static final double METERS_PER_KM = 1000.0;

    private static final Comparator<NearbyTicket> NEAREST_FIRST = (a, b) -> {
        int cmp = Double.compare(a.distanceMeters, b.distanceMeters);
        if (cmp != 0) {
            return cmp;
        }
        String idA = a.id == null ? "" : a.id;
        String idB = b.id == null ? "" : b.id;
        return idA.compareTo(idB);
    };

    private NearbyTicketFilter() {
    }

    /** Filters and sorts tickets within the default 5 km radius, nearest first. */
    public static List<NearbyTicket> filterAndSort(
            List<TicketRecord> candidates, double lat, double lng) {
        return filterAndSort(candidates, lat, lng, DEFAULT_RADIUS_KM);
    }

    /** Filters tickets within {@code radiusKm} (inclusive) and sorts them nearest first. */
    public static List<NearbyTicket> filterAndSort(
            List<TicketRecord> candidates, double lat, double lng, double radiusKm) {
        DistanceUtils.validateCoordinates(lat, lng);
        DistanceUtils.validateRadiusKm(radiusKm);

        if (candidates == null || candidates.isEmpty()) {
            return Collections.emptyList();
        }

        double maxDistanceMeters = radiusKm * METERS_PER_KM;
        List<NearbyTicket> results = new ArrayList<>();

        for (TicketRecord record : candidates) {
            if (record == null || !DistanceUtils.isValidCoordinates(record.latitude, record.longitude)) {
                continue;
            }
            double distanceMeters = DistanceUtils.haversineMeters(
                    lat, lng, record.latitude, record.longitude);
            if (distanceMeters <= maxDistanceMeters) {
                results.add(new NearbyTicket(
                        record.id,
                        record.latitude,
                        record.longitude,
                        record.status,
                        distanceMeters));
            }
        }

        results.sort(NEAREST_FIRST);
        return results;
    }
}
