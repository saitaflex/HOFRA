package com.hofra.app.ticket;

import com.hofra.app.R;
import com.hofra.app.report.TicketStatus;

/** Labels and colours for ticket statuses. */
public final class StatusUi {
    private StatusUi() { }

    public static int label(TicketStatus s) {
        switch (s) {
            case APPROVED: return R.string.status_approved;
            case REJECTED: return R.string.status_rejected;
            case IN_REPAIR: return R.string.status_in_repair;
            case FIXED: return R.string.status_fixed;
            default: return R.string.status_pending;
        }
    }

    public static int color(TicketStatus s) {
        switch (s) {
            case APPROVED: return R.color.status_approved;
            case REJECTED: return R.color.status_rejected;
            case IN_REPAIR: return R.color.status_in_repair;
            case FIXED: return R.color.status_fixed;
            default: return R.color.status_pending;
        }
    }
}
