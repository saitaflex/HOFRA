package com.hofra.app.report;

/** Distance helpers for duplicate detection (no Android dependencies, unit-tested). */
public final class GeoUtils {

    private static final double EARTH_RADIUS_M = 6_371_000d;
    private static final double METERS_PER_DEGREE_LAT = 111_320d;

    private GeoUtils() { }

    /** Great-circle distance between two GPS points, in meters (haversine formula). */
    public static double distanceMeters(double lat1, double lng1, double lat2, double lng2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLng = Math.toRadians(lng2 - lng1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLng / 2) * Math.sin(dLng / 2);
        return 2 * EARTH_RADIUS_M * Math.asin(Math.min(1d, Math.sqrt(a)));
    }

    /** How many degrees of latitude cover {@code meters}. Used for the Firestore range query. */
    public static double latitudeDelta(double meters) {
        return meters / METERS_PER_DEGREE_LAT;
    }

    public static boolean isValidCoordinate(double lat, double lng) {
        return !Double.isNaN(lat) && !Double.isNaN(lng)
                && lat >= -90 && lat <= 90 && lng >= -180 && lng <= 180;
    }
}
