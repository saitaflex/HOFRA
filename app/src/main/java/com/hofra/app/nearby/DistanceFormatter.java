package com.hofra.app.nearby;

import java.util.Locale;

/**
 * Formats distances for display: meters under 1 km (e.g. "850 m"),
 * otherwise kilometers with 1 decimal place (e.g. "2.3 km").
 */
public final class DistanceFormatter {

    private static final double METERS_PER_KM = 1000.0;

    private DistanceFormatter() {
    }

    public static String format(double distanceMeters) {
        if (Double.isNaN(distanceMeters) || Double.isInfinite(distanceMeters) || distanceMeters < 0.0) {
            throw new IllegalArgumentException(
                    "Distance (m) must be finite and >= 0, got: " + distanceMeters);
        }
        if (distanceMeters < METERS_PER_KM) {
            long roundedMeters = Math.round(distanceMeters);
            if (roundedMeters < 1000L) {
                return roundedMeters + " m";
            }
        }
        return String.format(Locale.US, "%.1f km", distanceMeters / METERS_PER_KM);
    }
}
