package com.hofra.app.nearby;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

public class NearbyTicketFilterTest {

    private static final double ORIGIN_LAT = 0.0;
    private static final double ORIGIN_LNG = 0.0;

    private static double latForExactMetersNorth(double meters) {
        return Math.toDegrees(meters / DistanceUtils.EARTH_RADIUS_METERS);
    }

    @Test
    public void ticketAtTwoKmIsIncludedWithDistanceAndStatus() {
        TicketRecord near = new TicketRecord(
                "t-2km", latForExactMetersNorth(2000.0), ORIGIN_LNG, "PENDING");

        List<NearbyTicket> result = NearbyTicketFilter.filterAndSort(
                Collections.singletonList(near), ORIGIN_LAT, ORIGIN_LNG);

        assertEquals(1, result.size());
        assertEquals("t-2km", result.get(0).id);
        assertEquals("PENDING", result.get(0).status);
        assertEquals(2000.0, result.get(0).distanceMeters, 1e-6);
    }

    @Test
    public void ticketAtEightKmIsExcluded() {
        TicketRecord far = new TicketRecord(
                "t-8km", latForExactMetersNorth(8000.0), ORIGIN_LNG, "APPROVED");

        List<NearbyTicket> result = NearbyTicketFilter.filterAndSort(
                Collections.singletonList(far), ORIGIN_LAT, ORIGIN_LNG);

        assertTrue(result.isEmpty());
    }

    @Test
    public void ticketAtExactFiveKmIsIncludedInclusiveBoundary() {
        TicketRecord onBoundary = new TicketRecord(
                "t-5km", latForExactMetersNorth(5000.0), ORIGIN_LNG, "IN_REPAIR");

        List<NearbyTicket> result = NearbyTicketFilter.filterAndSort(
                Collections.singletonList(onBoundary), ORIGIN_LAT, ORIGIN_LNG, 5.0);

        assertEquals(1, result.size());
        assertEquals("t-5km", result.get(0).id);
        assertEquals("IN_REPAIR", result.get(0).status);
        assertEquals(5000.0, result.get(0).distanceMeters, 1e-6);
    }

    @Test
    public void invalidCoordinatesAndRadiusThrowException() {
        List<TicketRecord> empty = Collections.emptyList();

        assertThrows(IllegalArgumentException.class,
                () -> NearbyTicketFilter.filterAndSort(empty, 91.0, 0.0));
        assertThrows(IllegalArgumentException.class,
                () -> NearbyTicketFilter.filterAndSort(empty, -91.0, 0.0));
        assertThrows(IllegalArgumentException.class,
                () -> NearbyTicketFilter.filterAndSort(empty, 0.0, 181.0));
        assertThrows(IllegalArgumentException.class,
                () -> NearbyTicketFilter.filterAndSort(empty, 0.0, -181.0));
        assertThrows(IllegalArgumentException.class,
                () -> NearbyTicketFilter.filterAndSort(empty, Double.NaN, 0.0));
        assertThrows(IllegalArgumentException.class,
                () -> NearbyTicketFilter.filterAndSort(empty, 0.0, 0.0, 0.0));
        assertThrows(IllegalArgumentException.class,
                () -> NearbyTicketFilter.filterAndSort(empty, 0.0, 0.0, -2.0));
    }

    @Test
    public void emptyOrNullInputReturnsEmptyList() {
        assertTrue(NearbyTicketFilter.filterAndSort(Collections.emptyList(), ORIGIN_LAT, ORIGIN_LNG).isEmpty());
        assertTrue(NearbyTicketFilter.filterAndSort(null, ORIGIN_LAT, ORIGIN_LNG).isEmpty());
    }

    @Test
    public void resultsAreSortedNearestFirst() {
        TicketRecord t4km = new TicketRecord("t-4km", latForExactMetersNorth(4200.0), ORIGIN_LNG, "PENDING");
        TicketRecord t500m = new TicketRecord("t-500m", latForExactMetersNorth(500.0), ORIGIN_LNG, "APPROVED");
        TicketRecord t2km = new TicketRecord("t-2km", latForExactMetersNorth(2000.0), ORIGIN_LNG, "FIXED");
        TicketRecord t9km = new TicketRecord("t-9km", latForExactMetersNorth(9000.0), ORIGIN_LNG, "PENDING");

        List<NearbyTicket> result = NearbyTicketFilter.filterAndSort(
                Arrays.asList(t4km, t9km, t500m, t2km), ORIGIN_LAT, ORIGIN_LNG);

        assertEquals(3, result.size());
        assertEquals("t-500m", result.get(0).id);
        assertEquals("t-2km", result.get(1).id);
        assertEquals("t-4km", result.get(2).id);
        assertTrue(result.get(0).distanceMeters < result.get(1).distanceMeters);
        assertTrue(result.get(1).distanceMeters < result.get(2).distanceMeters);
    }
}
