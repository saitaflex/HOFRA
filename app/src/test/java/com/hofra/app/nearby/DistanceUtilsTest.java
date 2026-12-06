package com.hofra.app.nearby;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

public class DistanceUtilsTest {

    @Test
    public void samePointHasZeroDistance() {
        double d = DistanceUtils.haversineMeters(36.8065, 10.1815, 36.8065, 10.1815);
        assertEquals(0.0, d, 1e-9);
    }

    @Test
    public void haversineMatchesExpectedKilometerDistances() {
        double latDelta2Km = Math.toDegrees(2000.0 / DistanceUtils.EARTH_RADIUS_METERS);
        double d = DistanceUtils.haversineMeters(36.8065, 10.1815, 36.8065 + latDelta2Km, 10.1815);
        assertEquals(2000.0, d, 0.01);
    }

    @Test
    public void boundingBoxScalesLongitudeByCosLatitude() {
        DistanceUtils.BoundingBox box = DistanceUtils.boundingBox(60.0, 10.0, 5.0);
        double expectedLatDelta = 5.0 / DistanceUtils.KM_PER_DEGREE_LAT;
        double expectedLngDelta = 5.0 / (DistanceUtils.KM_PER_DEGREE_LAT * Math.cos(Math.toRadians(60.0)));

        assertEquals(60.0 - expectedLatDelta, box.minLat, 1e-9);
        assertEquals(60.0 + expectedLatDelta, box.maxLat, 1e-9);
        assertEquals(10.0 - expectedLngDelta, box.minLng, 1e-9);
        assertEquals(10.0 + expectedLngDelta, box.maxLng, 1e-9);
        assertTrue((box.maxLng - box.minLng) > (box.maxLat - box.minLat) * 1.9);
    }

    @Test
    public void invalidCoordinatesThrowIllegalArgumentException() {
        assertThrows(IllegalArgumentException.class, () -> DistanceUtils.validateCoordinates(-90.1, 0.0));
        assertThrows(IllegalArgumentException.class, () -> DistanceUtils.validateCoordinates(90.1, 0.0));
        assertThrows(IllegalArgumentException.class, () -> DistanceUtils.validateCoordinates(0.0, -180.1));
        assertThrows(IllegalArgumentException.class, () -> DistanceUtils.validateCoordinates(0.0, 180.1));
        assertThrows(IllegalArgumentException.class, () -> DistanceUtils.validateCoordinates(Double.NaN, 0.0));
        assertThrows(IllegalArgumentException.class, () -> DistanceUtils.validateCoordinates(0.0, Double.POSITIVE_INFINITY));
    }

    @Test
    public void invalidRadiusThrowsIllegalArgumentException() {
        assertThrows(IllegalArgumentException.class, () -> DistanceUtils.validateRadiusKm(0.0));
        assertThrows(IllegalArgumentException.class, () -> DistanceUtils.validateRadiusKm(-5.0));
        assertThrows(IllegalArgumentException.class, () -> DistanceUtils.validateRadiusKm(Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> DistanceUtils.validateRadiusKm(Double.POSITIVE_INFINITY));
    }
}
