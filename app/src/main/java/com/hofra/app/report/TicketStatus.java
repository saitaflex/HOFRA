package com.hofra.app.report;

/** Ticket lifecycle, same literals as the «enumeration» TicketStatus in the class diagram. */
public enum TicketStatus {
    PENDING, APPROVED, REJECTED, IN_REPAIR, FIXED;

    /** A new report may only join a ticket that is still open. */
    public boolean isOpen() {
        return this == PENDING || this == APPROVED || this == IN_REPAIR;
    }

    public static TicketStatus fromString(String value) {
        if (value == null) return null;
        try {
            return TicketStatus.valueOf(value);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
