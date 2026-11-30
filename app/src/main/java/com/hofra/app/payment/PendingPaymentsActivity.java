package com.hofra.app.payment;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.hofra.app.R;
import com.hofra.app.core.Fs;
import com.hofra.app.core.Session;
import com.hofra.app.core.ui.BaseActivity;
import com.hofra.app.ticket.Share;
import com.hofra.app.ticket.ShareStatus;
import com.hofra.app.ticket.TicketRepository;

import java.util.Locale;

/** US-07: the owner confirms cash and in-person payments. */
public class PendingPaymentsActivity extends BaseActivity {

    private ViewGroup list;
    private TextView empty;
    private ListenerRegistration listener;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (!requireSession()) return;
        setContentView(R.layout.activity_simple_list);
        ((TextView) findViewById(R.id.title_text)).setText(R.string.tile_cash);
        list = findViewById(R.id.items);
        empty = findViewById(R.id.empty_text);
    }

    @Override
    protected void onStart() {
        super.onStart();
        listener = FirebaseFirestore.getInstance().collection(Fs.SHARES).whereEqualTo(Fs.OWNER_ID, Session.uid())
                .addSnapshotListener(this, (snap, e) -> {
                    if (snap == null) return;
                    list.removeAllViews();
                    int n = 0;
                    for (com.google.firebase.firestore.DocumentSnapshot d : snap.getDocuments()) {
                        Share s = Share.from(d);
                        if (s.status != ShareStatus.PENDING_CONFIRMATION) continue;
                        n++;
                        View row = LayoutInflater.from(this).inflate(R.layout.item_action_row, list, false);
                        String method = s.method == null ? "" : getString(s.method.label);
                        ((TextView) row.findViewById(R.id.row_text)).setText(getString(R.string.cash_row,
                                String.format(Locale.US, "%.3f TND", s.amount), method));
                        TextView btn = row.findViewById(R.id.row_button);
                        btn.setText(R.string.action_confirm_payment);
                        btn.setOnClickListener(v -> new TicketRepository().confirmOfflinePayment(s)
                                .addOnCompleteListener(this, r -> toast(r.isSuccessful()
                                        ? R.string.done_payment_confirmed : R.string.action_failed)));
                        list.addView(row);
                    }
                    empty.setVisibility(n == 0 ? View.VISIBLE : View.GONE);
                });
    }

    @Override
    protected void onStop() {
        if (listener != null) listener.remove();
        super.onStop();
    }
}
