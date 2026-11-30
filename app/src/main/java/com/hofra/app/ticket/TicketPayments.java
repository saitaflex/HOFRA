package com.hofra.app.ticket;

import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.hofra.app.payment.PaymentMethod;

/** Bridge so the payment package can mark a sandbox payment without exposing markPaid publicly. */
public final class TicketPayments {
    private TicketPayments() { }

    public static Task<Void> markPaidSandbox(Share share, PaymentMethod method) {
        if (!method.online || share.status != ShareStatus.UNPAID) return Tasks.forException(new IllegalStateException());
        return new TicketRepository().markPaid(share, method, true);
    }
}
