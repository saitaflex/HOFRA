package com.hofra.app.nearby;

/**
 * Plain Java description of a map marker to render for a nearby pothole ticket.
 */
public final class MapMarkerSpec {

    public final String ticketId;
    public final double latitude;
    public final double longitude;
    public final TicketPinStyle.StatusKind statusKind;
    public final TicketPinStyle.PinColor pinColor;
    public final float hue;
    public final String formattedDistance;
    public final double distanceMeters;

    public MapMarkerSpec(
            String ticketId,
            double latitude,
            double longitude,
            TicketPinStyle.Style style,
            String formattedDistance,
            double distanceMeters) {
        this.ticketId = ticketId;
        this.latitude = latitude;
        this.longitude = longitude;
        this.statusKind = style.statusKind;
        this.pinColor = style.pinColor;
        this.hue = style.hue;
        this.formattedDistance = formattedDistance;
        this.distanceMeters = distanceMeters;
    }
}
