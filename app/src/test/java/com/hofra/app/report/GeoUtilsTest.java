package com.hofra.app.report;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class GeoUtilsTest {

    @Test
    public void samePointIsZeroMeters() {
        assertEquals(0d, GeoUtils.distanceMeters(36.8065, 10.1815, 36.8065, 10.1815), 1e-6);
    }

    @Test
    public void tunisToSfaxIsAbout230Km() {
        double d = GeoUtils.distanceMeters(36.8065, 10.1815, 34.7406, 10.7603);
        assertEquals(235_000d, d, 5_000d);
    }

    @Test
    public void fifteenMetersNorthIsMeasuredCorrectly() {
        double lat2 = 36.8065 + GeoUtils.latitudeDelta(15);
        assertEquals(15d, GeoUtils.distanceMeters(36.8065, 10.1815, lat2, 10.1815), 0.2);
    }

    @Test
    public void coordinateValidation() {
        assertTrue(GeoUtils.isValidCoordinate(36.8, 10.18));
        assertFalse(GeoUtils.isValidCoordinate(91, 10));
        assertFalse(GeoUtils.isValidCoordinate(36.8, -181));
        assertFalse(GeoUtils.isValidCoordinate(Double.NaN, 10));
    }
}
