package com.hofra.app.payment;

import android.app.Activity;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.firestore.FirebaseFirestore;
import com.hofra.app.R;
import com.hofra.app.core.Fs;
import com.hofra.app.ticket.Share;
import com.hofra.app.ticket.TicketPayments;

import java.util.Locale;

/** Demo checkout: shows a TEST MODE confirmation, then marks the share paid with sandbox = true. */
final class SandboxPaymentGateway implements PaymentGateway {

    @Override
    public void pay(Activity activity, Share share, PaymentMethod method, Callback cb) {
        String msg = activity.getString(R.string.pay_sandbox_message,
                activity.getString(method.label), String.format(Locale.US, "%.3f", share.amount));
        new MaterialAlertDialogBuilder(activity)
                .setTitle(R.string.pay_sandbox_title)
                .setMessage(msg)
                .setNegativeButton(R.string.cancel, (d, w) -> cb.onFailed(new InterruptedException("cancelled")))
                .setPositiveButton(R.string.pay_sandbox_confirm, (d, w) ->
                        TicketPayments.markPaidSandbox(share, method).addOnCompleteListener(activity, t -> {
                            if (!t.isSuccessful()) { cb.onFailed(t.getException()); return; }
                            FirebaseFirestore.getInstance().collection(Fs.SHARES).document(share.id).get()
                                    .addOnSuccessListener(s -> cb.onPaid(s.getString("receiptNumber")))
                                    .addOnFailureListener(cb::onFailed);
                        }))
                .show();
    }
}
