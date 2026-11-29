package com.hofra.app.nearby;

/**
 * Plain ticket projection passed into pure filtering/sorting logic without Firebase dependencies.
 */
public final class TicketRecord {

    public final String id;
    public final double latitude;
    public final double longitude;
    public final String status;

    public TicketRecord(String id, double latitude, double longitude, String status) {
        this.id = id;
        this.latitude = latitude;
        this.longitude = longitude;
        this.status = status;
    }
}
