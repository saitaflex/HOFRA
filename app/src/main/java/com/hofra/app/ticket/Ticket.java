package com.hofra.app.ticket;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentSnapshot;
import com.hofra.app.core.Fs;
import com.hofra.app.report.TicketStatus;

import java.util.ArrayList;
import java.util.List;

/** tickets/{id}, read model used by every screen. */
public final class Ticket {
    public String id;
    public double latitude, longitude;
    public TicketStatus status;
    public String severity;
    public double cost;           // TND, 0 = not set
    public double fundedAmount;   // TND paid so far
    public int reportCount;
    public String ownerId, workerId, rejectReason, firstPhotoId, repairPhotoId;
    public boolean repairConfirmed, flagged;
    public List<String> reporterIds = new ArrayList<>();
    public Timestamp createdAt;

    @SuppressWarnings("unchecked")
    public static Ticket from(DocumentSnapshot d) {
        Ticket t = new Ticket();
        t.id = d.getId();
        t.latitude = num(d.getDouble(Fs.LATITUDE));
        t.longitude = num(d.getDouble(Fs.LONGITUDE));
        t.status = TicketStatus.fromString(d.getString(Fs.STATUS));
        if (t.status == null) t.status = TicketStatus.PENDING;
        t.severity = d.getString(Fs.SEVERITY);
        t.cost = num(d.getDouble(Fs.COST));
        t.fundedAmount = num(d.getDouble(Fs.FUNDED));
        Long rc = d.getLong(Fs.REPORT_COUNT);
        t.reportCount = rc == null ? 1 : rc.intValue();
        t.ownerId = d.getString(Fs.OWNER_ID);
        t.workerId = d.getString(Fs.WORKER_ID);
        t.rejectReason = d.getString(Fs.REJECT_REASON);
        t.firstPhotoId = d.getString(Fs.FIRST_PHOTO_ID);
        t.repairPhotoId = d.getString(Fs.REPAIR_PHOTO_ID);
        t.repairConfirmed = Boolean.TRUE.equals(d.getBoolean(Fs.REPAIR_CONFIRMED));
        t.flagged = Boolean.TRUE.equals(d.getBoolean(Fs.FLAGGED));
        Object ids = d.get(Fs.REPORTER_IDS);
        if (ids instanceof List) t.reporterIds = new ArrayList<>((List<String>) ids);
        t.createdAt = d.getTimestamp(Fs.CREATED_AT);
        return t;
    }

    /** 0..100 */
    public int fundingPercent() {
        if (cost <= 0) return 0;
        return (int) Math.min(100, Math.round(fundedAmount * 100 / cost));
    }

    public boolean isFullyFunded() {
        return cost > 0 && fundedAmount + 0.0005 >= cost;
    }

    private static double num(Double d) {
        return d == null ? 0 : d;
    }
}
