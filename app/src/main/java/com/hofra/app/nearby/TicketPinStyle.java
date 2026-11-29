package com.hofra.app.nearby;

import java.util.Locale;

/**
 * Pure Java mapping from ticket status strings to map pin colors and canonical status kinds.
 * Free of Android/Maps dependencies so it can be unit tested with JUnit 4.
 */
public final class TicketPinStyle {

    public enum StatusKind {
        PENDING,
        APPROVED,
        REJECTED,
        IN_REPAIR,
        FIXED,
        UNKNOWN
    }

    public enum PinColor {
        ORANGE(30.0f),
        BLUE(240.0f),
        RED(0.0f),
        YELLOW(60.0f),
        GREEN(120.0f),
        GREY(-1.0f);

        public final float hue;

        PinColor(float hue) {
            this.hue = hue;
        }
    }

    public static final class Style {
        public final StatusKind statusKind;
        public final PinColor pinColor;
        public final float hue;

        public Style(StatusKind statusKind, PinColor pinColor) {
            this.statusKind = statusKind;
            this.pinColor = pinColor;
            this.hue = pinColor.hue;
        }
    }

    private TicketPinStyle() {
    }

    public static Style fromStatus(String rawStatus) {
        if (rawStatus == null) {
            return new Style(StatusKind.UNKNOWN, PinColor.GREY);
        }
        String normalized = rawStatus.trim().toUpperCase(Locale.US);
        switch (normalized) {
            case "PENDING":
                return new Style(StatusKind.PENDING, PinColor.ORANGE);
            case "APPROVED":
                return new Style(StatusKind.APPROVED, PinColor.BLUE);
            case "REJECTED":
                return new Style(StatusKind.REJECTED, PinColor.RED);
            case "IN_REPAIR":
                return new Style(StatusKind.IN_REPAIR, PinColor.YELLOW);
            case "FIXED":
                return new Style(StatusKind.FIXED, PinColor.GREEN);
            default:
                return new Style(StatusKind.UNKNOWN, PinColor.GREY);
        }
    }
}
