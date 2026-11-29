package com.hofra.app.nearby;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class NearbyMapMarkerMapperTest {

    @Test
    public void mapsOneMarkerPerTicketWithIdCoordinatesColorAndDistanceText() {
        List<NearbyTicketsUiState.Item> items = Arrays.asList(
                new NearbyTicketsUiState.Item("t-1", "PENDING", "850 m", 850.0, 36.814, 10.181),
                new NearbyTicketsUiState.Item("t-2", "FIXED", "2.3 km", 2340.0, 36.827, 10.182),
                new NearbyTicketsUiState.Item("t-3", null, "4.1 km", 4100.0, 36.840, 10.183)
        );

        List<MapMarkerSpec> markers = NearbyMapMarkerMapper.toMarkers(items);

        assertEquals(3, markers.size());

        assertEquals("t-1", markers.get(0).ticketId);
        assertEquals(36.814, markers.get(0).latitude, 1e-6);
        assertEquals(10.181, markers.get(0).longitude, 1e-6);
        assertEquals(TicketPinStyle.PinColor.ORANGE, markers.get(0).pinColor);
        assertEquals(TicketPinStyle.StatusKind.PENDING, markers.get(0).statusKind);
        assertEquals("850 m", markers.get(0).formattedDistance);

        assertEquals("t-2", markers.get(1).ticketId);
        assertEquals(TicketPinStyle.PinColor.GREEN, markers.get(1).pinColor);
        assertEquals("2.3 km", markers.get(1).formattedDistance);

        assertEquals("t-3", markers.get(2).ticketId);
        assertEquals(TicketPinStyle.PinColor.GREY, markers.get(2).pinColor);
        assertEquals(TicketPinStyle.StatusKind.UNKNOWN, markers.get(2).statusKind);
        assertEquals("4.1 km", markers.get(2).formattedDistance);
    }

    @Test
    public void emptyResultProducesEmptyMarkerList() {
        assertTrue(NearbyMapMarkerMapper.toMarkers(Collections.emptyList()).isEmpty());
        assertTrue(NearbyMapMarkerMapper.toMarkers(null).isEmpty());
    }
}
