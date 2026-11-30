package com.hofra.app.ticket;

import com.google.firebase.firestore.DocumentSnapshot;
import com.hofra.app.core.Fs;
import com.hofra.app.payment.PaymentMethod;

/** shares/{ticketId_citizenId} */
public final class Share {
    public String id, ticketId, citizenId, ownerId, receiptNumber;
    public double amount;
    public ShareStatus status;
    public PaymentMethod method;
    public boolean sandbox;

    public static Share from(DocumentSnapshot d) {
        Share s = new Share();
        s.id = d.getId();
        s.ticketId = d.getString("ticketId");
        s.citizenId = d.getString("citizenId");
        s.ownerId = d.getString("ownerId");
        Double a = d.getDouble("amount");
        s.amount = a == null ? 0 : a;
        s.status = ShareStatus.from(d.getString(Fs.STATUS));
        s.method = PaymentMethod.from(d.getString("method"));
        s.receiptNumber = d.getString("receiptNumber");
        s.sandbox = Boolean.TRUE.equals(d.getBoolean("sandbox"));
        return s;
    }
}
