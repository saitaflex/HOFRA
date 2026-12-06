package com.hofra.app.nearby;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

public class DistanceFormatterTest {

    @Test
    public void formatsMetersUnderOneKilometer() {
        assertEquals("0 m", DistanceFormatter.format(0.0));
        assertEquals("850 m", DistanceFormatter.format(850.0));
        assertEquals("999 m", DistanceFormatter.format(999.4));
    }

    @Test
    public void formatsKilometersWithOneDecimalAtOrAboveOneKm() {
        assertEquals("1.0 km", DistanceFormatter.format(999.6));
        assertEquals("1.0 km", DistanceFormatter.format(1000.0));
        assertEquals("2.3 km", DistanceFormatter.format(2340.0));
        assertEquals("5.0 km", DistanceFormatter.format(5000.0));
    }

    @Test
    public void invalidDistancesThrowIllegalArgumentException() {
        assertThrows(IllegalArgumentException.class, () -> DistanceFormatter.format(-1.0));
        assertThrows(IllegalArgumentException.class, () -> DistanceFormatter.format(Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> DistanceFormatter.format(Double.POSITIVE_INFINITY));
    }
}
