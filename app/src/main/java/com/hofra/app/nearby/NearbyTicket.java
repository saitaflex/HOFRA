package com.hofra.app.nearby;

/**
 * A pothole ticket within the requested search radius, enriched with its distance in meters.
 */
public final class NearbyTicket {

    public final String id;
    public final double latitude;
    public final double longitude;
    public final String status;
    public final double distanceMeters;

    public NearbyTicket(String id, double latitude, double longitude, String status, double distanceMeters) {
        this.id = id;
        this.latitude = latitude;
        this.longitude = longitude;
        this.status = status;
        this.distanceMeters = distanceMeters;
    }
}
