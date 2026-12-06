package com.hofra.app.ticket;

import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.firestore.Blob;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.WriteBatch;
import com.hofra.app.core.Fs;
import com.hofra.app.core.Session;
import com.hofra.app.core.UserProfile;
import com.hofra.app.core.Validators;
import com.hofra.app.payment.CostSplitter;
import com.hofra.app.payment.PaymentMethod;
import com.hofra.app.payment.ReceiptNumber;
import com.hofra.app.report.TicketStatus;

import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Every state change of a ticket, one method per use case. Rules in firestore.rules enforce who may call what. */
public final class TicketRepository {

    public static final int MAX_REASON = 300;
    public static final int MAX_MESSAGE = 500;

    private final FirebaseFirestore db = FirebaseFirestore.getInstance();

    public DocumentReference ticket(String id) {
        return db.collection(Fs.TICKETS).document(id);
    }

    public static String shareId(String ticketId, String citizenId) {
        return ticketId + "_" + citizenId;
    }

    // ---------- Owner (US-03, US-05, US-07, US-09) ----------

    public Task<Void> approve(Ticket t) {
        WriteBatch b = db.batch();
        b.update(ticket(t.id), Fs.STATUS, TicketStatus.APPROVED.name(), Fs.UPDATED_AT, FieldValue.serverTimestamp());
        notifyAll(b, t.reporterIds, "Your pothole report was approved.", t.id);
        return b.commit();
    }

    public Task<Void> reject(Ticket t, String reason) {
        String r = Validators.cleanText(reason, MAX_REASON);
        if (r.length() < 3) return Tasks.forException(new IllegalArgumentException("A reason is required"));
        WriteBatch b = db.batch();
        b.update(ticket(t.id), Fs.STATUS, TicketStatus.REJECTED.name(), Fs.REJECT_REASON, r,
                Fs.UPDATED_AT, FieldValue.serverTimestamp());
        notifyAll(b, t.reporterIds, "Your pothole report was rejected: " + r, t.id);
        return b.commit();
    }

    /** Sets the cost and creates one share per reporting citizen (equal split, exact to the millime). */
    public Task<Void> setCost(Ticket t, double cost) {
        if (!Validators.isValidCost(cost)) return Tasks.forException(new IllegalArgumentException("Invalid cost"));
        if (t.status != TicketStatus.APPROVED) return Tasks.forException(new IllegalStateException("Approve first"));
        if (t.cost > 0) return Tasks.forException(new IllegalStateException("Cost already set"));
        List<String> people = t.reporterIds;
        if (people.isEmpty()) return Tasks.forException(new IllegalStateException("No participants"));
        List<Double> amounts = CostSplitter.split(cost, people.size());
        WriteBatch b = db.batch();
        b.update(ticket(t.id), Fs.COST, cost, Fs.FUNDED, 0d, Fs.UPDATED_AT, FieldValue.serverTimestamp());
        for (int i = 0; i < people.size(); i++) {
            Map<String, Object> s = new HashMap<>();
            s.put("ticketId", t.id);
            s.put("citizenId", people.get(i));
            s.put("ownerId", t.ownerId);
            s.put("amount", amounts.get(i));
            s.put(Fs.STATUS, ShareStatus.UNPAID.name());
            s.put(Fs.CREATED_AT, FieldValue.serverTimestamp());
            b.set(db.collection(Fs.SHARES).document(shareId(t.id, people.get(i))), s);
        }
        notifyAll(b, people, String.format(java.util.Locale.US,
                "Repair cost set: %.3f TND. Your share is ready to pay.", cost), t.id);
        return b.commit();
    }

    /** US-07: the owner confirms a cash / in-person payment. */
    public Task<Void> confirmOfflinePayment(Share share) {
        if (share.status != ShareStatus.PENDING_CONFIRMATION) return Tasks.forException(new IllegalStateException());
        return markPaid(share, share.method, false);
    }

    public Task<Void> close(Ticket t) {
        if (!t.repairConfirmed) return Tasks.forException(new IllegalStateException("Repair not confirmed by AI"));
        WriteBatch b = db.batch();
        b.update(ticket(t.id), Fs.STATUS, TicketStatus.FIXED.name(), Fs.UPDATED_AT, FieldValue.serverTimestamp());
        notifyAll(b, t.reporterIds, "The pothole was fixed. See the before/after photos.", t.id);
        return b.commit();
    }

    // ---------- Construction worker (US-16, US-17) ----------

    public Task<Void> startRepair(Ticket t) {
        if (t.status != TicketStatus.APPROVED || !t.isFullyFunded())
            return Tasks.forException(new IllegalStateException("Ticket not approved and funded"));
        WriteBatch b = db.batch();
        b.update(ticket(t.id), Fs.STATUS, TicketStatus.IN_REPAIR.name(), Fs.WORKER_ID, Session.uid(),
                Fs.UPDATED_AT, FieldValue.serverTimestamp());
        notifyAll(b, t.reporterIds, "The repair has started.", t.id);
        notify(b, t.ownerId, "A construction worker started the repair.", t.id);
        return b.commit();
    }

    /** Uploads the "after" photo with the on-device AI verdict; unconfirmed repairs are flagged for review. */
    public Task<Void> markRepairDone(Ticket t, byte[] jpeg, boolean aiConfirmed) {
        if (t.status != TicketStatus.IN_REPAIR) return Tasks.forException(new IllegalStateException());
        DocumentReference photo = db.collection(Fs.PHOTOS).document();
        Map<String, Object> p = new HashMap<>();
        p.put("data", Blob.fromBytes(jpeg));
        p.put("ticketId", t.id);
        p.put("kind", "REPAIR");
        p.put("uploaderId", Session.uid());
        p.put(Fs.CREATED_AT, FieldValue.serverTimestamp());
        WriteBatch b = db.batch();
        b.set(photo, p);
        b.update(ticket(t.id), Fs.REPAIR_PHOTO_ID, photo.getId(), Fs.REPAIR_CONFIRMED, aiConfirmed,
                Fs.FLAGGED, !aiConfirmed, Fs.UPDATED_AT, FieldValue.serverTimestamp());
        notify(b, t.ownerId, aiConfirmed ? "Repair done and confirmed by AI. You can close the ticket."
                : "Repair photo could not be confirmed by AI; sent to the administrator.", t.id);
        return b.commit();
    }

    // ---------- Citizen payment (US-06, US-07) ----------

    /** Cash / in person: waits for the owner. Online methods are handled by the PaymentGateway. */
    public Task<Void> declareOfflinePayment(Share share, PaymentMethod method) {
        if (method.online || share.status != ShareStatus.UNPAID) return Tasks.forException(new IllegalStateException());
        WriteBatch b = db.batch();
        b.update(db.collection(Fs.SHARES).document(share.id), Fs.STATUS, ShareStatus.PENDING_CONFIRMATION.name(),
                "method", method.name(), Fs.UPDATED_AT, FieldValue.serverTimestamp());
        notify(b, share.ownerId, "A citizen will pay a share " + (method == PaymentMethod.CASH ? "in cash." : "in person."),
                share.ticketId);
        return b.commit();
    }

    /** Marks a share paid, adds it to the ticket's funding, writes the payment + receipt. */
    Task<Void> markPaid(Share share, PaymentMethod method, boolean sandbox) {
        String receipt = ReceiptNumber.create(new Date());
        WriteBatch b = db.batch();
        Map<String, Object> s = new HashMap<>();
        s.put(Fs.STATUS, ShareStatus.PAID.name());
        s.put("method", method.name());
        s.put("receiptNumber", receipt);
        s.put("sandbox", sandbox);
        s.put("paidAt", FieldValue.serverTimestamp());
        b.update(db.collection(Fs.SHARES).document(share.id), s);
        b.update(ticket(share.ticketId), Fs.FUNDED, FieldValue.increment(share.amount));
        Map<String, Object> pay = new HashMap<>();
        pay.put("shareId", share.id);
        pay.put("ticketId", share.ticketId);
        pay.put("citizenId", share.citizenId);
        pay.put("amount", share.amount);
        pay.put("method", method.name());
        pay.put("receiptNumber", receipt);
        pay.put("sandbox", sandbox);
        pay.put("confirmedBy", Session.uid());
        pay.put("confirmedAt", FieldValue.serverTimestamp());
        b.set(db.collection(Fs.PAYMENTS).document(share.id), pay);
        notify(b, share.citizenId, "Payment received. Receipt " + receipt, share.ticketId);
        notify(b, share.ownerId, String.format(java.util.Locale.US, "A share of %.3f TND was paid.", share.amount),
                share.ticketId);
        return b.commit();
    }

    // ---------- Chat (US-10) and moderation (US-15) ----------

    public Task<Void> sendMessage(String ticketId, String text) {
        String t = Validators.cleanText(text, MAX_MESSAGE);
        if (t.isEmpty()) return Tasks.forException(new IllegalArgumentException());
        UserProfile me = Session.profile();
        Map<String, Object> m = new HashMap<>();
        m.put("senderId", Session.uid());
        m.put("senderName", me == null ? "?" : me.name);
        m.put("text", t);
        m.put(Fs.FLAGGED, false);
        m.put(Fs.CREATED_AT, FieldValue.serverTimestamp());
        return ticket(ticketId).collection(Fs.MESSAGES).document().set(m);
    }

    public Task<Void> flagMessage(String ticketId, String messageId) {
        return ticket(ticketId).collection(Fs.MESSAGES).document(messageId).update(Fs.FLAGGED, true);
    }

    public Task<Void> deleteMessage(String ticketId, String messageId, String reason) {
        WriteBatch b = db.batch();
        b.delete(ticket(ticketId).collection(Fs.MESSAGES).document(messageId));
        logModeration(b, "DELETE_MESSAGE", ticketId + "/" + messageId, reason);
        return b.commit();
    }

    public Task<Void> deleteTicketContent(Ticket t, String reason) {
        WriteBatch b = db.batch();
        b.update(ticket(t.id), Fs.STATUS, TicketStatus.REJECTED.name(), Fs.REJECT_REASON,
                "Removed by moderation: " + Validators.cleanText(reason, MAX_REASON), Fs.FLAGGED, false);
        logModeration(b, "REMOVE_TICKET", t.id, reason);
        return b.commit();
    }

    /**
     * Admin clears an AI flag. A flagged repair photo becomes a confirmed repair; a flagged report
     * photo is only kept (it must never count as a repair, or the owner could close an unrepaired pothole).
     */
    public Task<Void> clearFlag(Ticket t) {
        WriteBatch b = db.batch();
        if (t.repairPhotoId != null) {
            b.update(ticket(t.id), Fs.FLAGGED, false, Fs.REPAIR_CONFIRMED, true);
            logModeration(b, "APPROVE_REPAIR", t.id, "Repair photo checked by administrator");
        } else {
            b.update(ticket(t.id), Fs.FLAGGED, false);
            logModeration(b, "KEEP_REPORT", t.id, "Report photo checked by administrator");
        }
        return b.commit();
    }

    public Task<Void> setSuspended(String userId, boolean suspended, String reason) {
        WriteBatch b = db.batch();
        b.update(db.collection(Fs.USERS).document(userId), Fs.SUSPENDED, suspended);
        logModeration(b, suspended ? "SUSPEND_ACCOUNT" : "RESTORE_ACCOUNT", userId, reason);
        return b.commit();
    }

    private void logModeration(WriteBatch b, String action, String target, String reason) {
        Map<String, Object> m = new HashMap<>();
        m.put("adminId", Session.uid());
        m.put("action", action);
        m.put("target", target);
        m.put("reason", Validators.cleanText(reason, MAX_REASON));
        m.put("date", FieldValue.serverTimestamp());
        b.set(db.collection(Fs.MODERATION).document(), m);
    }

    // ---------- Notifications ----------

    void notifyAll(WriteBatch b, List<String> userIds, String message, String ticketId) {
        for (String u : userIds) notify(b, u, message, ticketId);
    }

    void notify(WriteBatch b, String userId, String message, String ticketId) {
        if (userId == null || userId.equals(Session.uid())) return;
        Map<String, Object> n = new HashMap<>();
        n.put("userId", userId);
        n.put("message", message);
        n.put("ticketId", ticketId);
        n.put("read", false);
        n.put("sentAt", FieldValue.serverTimestamp());
        b.set(db.collection(Fs.NOTIFICATIONS).document(), n);
    }
}
