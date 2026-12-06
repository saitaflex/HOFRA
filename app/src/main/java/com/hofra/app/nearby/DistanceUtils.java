package com.hofra.app.nearby;

/**
 * Pure geographic validation, bounding-box, and Haversine distance helpers.
 * Kept free of Android/Firebase dependencies so it runs directly under JUnit 4.
 */
public final class DistanceUtils {

    public static final double EARTH_RADIUS_METERS = 6_371_000.0;
    public static final double KM_PER_DEGREE_LAT = 111.0;

    private static final double MIN_COS_LAT = 1e-6;

    /** Latitude/longitude bounding box around a center point for query pre-filtering. */
    public static final class BoundingBox {
        public final double minLat;
        public final double maxLat;
        public final double minLng;
        public final double maxLng;

        public BoundingBox(double minLat, double maxLat, double minLng, double maxLng) {
            this.minLat = minLat;
            this.maxLat = maxLat;
            this.minLng = minLng;
            this.maxLng = maxLng;
        }
    }

    private DistanceUtils() {
    }

    /** Validates that latitude is in [-90, 90] and longitude is in [-180, 180]. */
    public static void validateCoordinates(double lat, double lng) {
        if (Double.isNaN(lat) || Double.isInfinite(lat) || lat < -90.0 || lat > 90.0) {
            throw new IllegalArgumentException(
                    "Latitude must be a finite number in [-90, 90], got: " + lat);
        }
        if (Double.isNaN(lng) || Double.isInfinite(lng) || lng < -180.0 || lng > 180.0) {
            throw new IllegalArgumentException(
                    "Longitude must be a finite number in [-180, 180], got: " + lng);
        }
    }

    /** Validates that search radius in kilometers is finite and strictly positive. */
    public static void validateRadiusKm(double radiusKm) {
        if (Double.isNaN(radiusKm) || Double.isInfinite(radiusKm) || radiusKm <= 0.0) {
            throw new IllegalArgumentException(
                    "Radius (km) must be a finite number > 0, got: " + radiusKm);
        }
    }

    /** Returns true if both coordinates are finite and within valid WGS84 bounds. */
    public static boolean isValidCoordinates(double lat, double lng) {
        return !Double.isNaN(lat) && !Double.isInfinite(lat) && lat >= -90.0 && lat <= 90.0
                && !Double.isNaN(lng) && !Double.isInfinite(lng) && lng >= -180.0 && lng <= 180.0;
    }

    /** Computes a bounding box around (lat, lng) with latitude delta radiusKm / 111.0 and cos(lat)-scaled longitude delta. */
    public static BoundingBox boundingBox(double lat, double lng, double radiusKm) {
        validateCoordinates(lat, lng);
        validateRadiusKm(radiusKm);

        double latDelta = radiusKm / KM_PER_DEGREE_LAT;
        double minLat = Math.max(-90.0, lat - latDelta);
        double maxLat = Math.min(90.0, lat + latDelta);

        double cosLat = Math.cos(Math.toRadians(lat));
        double lngDelta = cosLat > MIN_COS_LAT
                ? (radiusKm / (KM_PER_DEGREE_LAT * cosLat))
                : 180.0;
        double minLng = Math.max(-180.0, lng - lngDelta);
        double maxLng = Math.min(180.0, lng + lngDelta);

        return new BoundingBox(minLat, maxLat, minLng, maxLng);
    }

    /** Great-circle distance in meters using the Haversine formula. */
    public static double haversineMeters(double lat1, double lng1, double lat2, double lng2) {
        validateCoordinates(lat1, lng1);
        validateCoordinates(lat2, lng2);

        double dLat = Math.toRadians(lat2 - lat1);
        double dLng = Math.toRadians(lng2 - lng1);
        double radLat1 = Math.toRadians(lat1);
        double radLat2 = Math.toRadians(lat2);

        double sinHalfLat = Math.sin(dLat / 2.0);
        double sinHalfLng = Math.sin(dLng / 2.0);
        double a = sinHalfLat * sinHalfLat
                + Math.cos(radLat1) * Math.cos(radLat2) * sinHalfLng * sinHalfLng;
        double c = 2.0 * Math.asin(Math.min(1.0, Math.sqrt(a)));
        return EARTH_RADIUS_METERS * c;
    }
}
