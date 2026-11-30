package com.hofra.app.ticket;

public enum ShareStatus {
    UNPAID, PENDING_CONFIRMATION, PAID;

    public static ShareStatus from(String s) {
        try {
            return s == null ? UNPAID : ShareStatus.valueOf(s);
        } catch (IllegalArgumentException e) {
            return UNPAID;
        }
    }
}
