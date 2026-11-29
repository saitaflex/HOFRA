package com.hofra.app.nearby;

import java.util.Collections;
import java.util.List;

/**
 * Immutable UI state rendered by {@code NearbyTicketsActivity}.
 */
public final class NearbyTicketsUiState {

    public enum Status {
        LOADING,
        CONTENT,
        EMPTY,
        ERROR
    }

    public enum ErrorType {
        NONE,
        PERMISSION_DENIED,
        LOCATION_UNAVAILABLE,
        SERVICE_ERROR
    }

    /** Display-ready row for a nearby ticket. */
    public static final class Item {
        public final String id;
        public final String status;
        public final String formattedDistance;
        public final double distanceMeters;
        public final double latitude;
        public final double longitude;

        public Item(String id, String status, String formattedDistance, double distanceMeters) {
            this(id, status, formattedDistance, distanceMeters, 0.0, 0.0);
        }

        public Item(
                String id,
                String status,
                String formattedDistance,
                double distanceMeters,
                double latitude,
                double longitude) {
            this.id = id;
            this.status = status;
            this.formattedDistance = formattedDistance;
            this.distanceMeters = distanceMeters;
            this.latitude = latitude;
            this.longitude = longitude;
        }
    }

    public final Status status;
    public final List<Item> items;
    public final ErrorType errorType;
    public final String errorDetail;

    private NearbyTicketsUiState(
            Status status, List<Item> items, ErrorType errorType, String errorDetail) {
        this.status = status;
        this.items = Collections.unmodifiableList(items);
        this.errorType = errorType;
        this.errorDetail = errorDetail;
    }

    public static NearbyTicketsUiState loading() {
        return new NearbyTicketsUiState(Status.LOADING, Collections.emptyList(), ErrorType.NONE, null);
    }

    public static NearbyTicketsUiState content(List<Item> items) {
        return new NearbyTicketsUiState(Status.CONTENT, items, ErrorType.NONE, null);
    }

    public static NearbyTicketsUiState empty() {
        return new NearbyTicketsUiState(Status.EMPTY, Collections.emptyList(), ErrorType.NONE, null);
    }

    public static NearbyTicketsUiState error(ErrorType errorType, String detail) {
        return new NearbyTicketsUiState(Status.ERROR, Collections.emptyList(), errorType, detail);
    }
}
