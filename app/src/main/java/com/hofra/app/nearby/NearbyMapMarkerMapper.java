package com.hofra.app.nearby;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Pure Java mapper turning {@link NearbyTicketsUiState.Item} results into {@link MapMarkerSpec}s.
 */
public final class NearbyMapMarkerMapper {

    private NearbyMapMarkerMapper() {
    }

    public static List<MapMarkerSpec> toMarkers(List<NearbyTicketsUiState.Item> items) {
        if (items == null || items.isEmpty()) {
            return Collections.emptyList();
        }
        List<MapMarkerSpec> markers = new ArrayList<>(items.size());
        for (NearbyTicketsUiState.Item item : items) {
            if (item == null || !DistanceUtils.isValidCoordinates(item.latitude, item.longitude)) {
                continue;
            }
            TicketPinStyle.Style style = TicketPinStyle.fromStatus(item.status);
            markers.add(new MapMarkerSpec(
                    item.id == null ? "" : item.id,
                    item.latitude,
                    item.longitude,
                    style,
                    item.formattedDistance,
                    item.distanceMeters));
        }
        return markers;
    }
}
