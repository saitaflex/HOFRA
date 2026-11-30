package com.hofra.app.payment;

import android.content.Intent;
import android.os.Bundle;
import android.widget.TextView;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.FirebaseFirestore;
import com.hofra.app.R;
import com.hofra.app.core.Fs;
import com.hofra.app.core.ui.BaseActivity;
import com.hofra.app.ticket.Share;

import java.text.DateFormat;
import java.util.Locale;

/** US-08: receipt as proof of payment, shareable as text. */
public class ReceiptActivity extends BaseActivity {

    public static final String EXTRA_SHARE = "share_id";

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (!requireSession()) return;
        setContentView(R.layout.activity_receipt);
        String id = getIntent().getStringExtra(EXTRA_SHARE);
        FirebaseFirestore.getInstance().collection(Fs.SHARES).document(id).get().addOnSuccessListener(this, d -> {
            if (!d.exists()) { finish(); return; }
            Share s = Share.from(d);
            Timestamp paidAt = d.getTimestamp("paidAt");
            String when = paidAt == null ? "" : DateFormat.getDateTimeInstance().format(paidAt.toDate());
            String method = s.method == null ? "" : getString(s.method.label);
            String text = getString(R.string.receipt_body, s.receiptNumber, String.format(Locale.US, "%.3f TND", s.amount),
                    method, when, s.ticketId) + (s.sandbox ? "\n\n" + getString(R.string.receipt_sandbox) : "");
            ((TextView) findViewById(R.id.receipt_number)).setText(s.receiptNumber);
            ((TextView) findViewById(R.id.receipt_body)).setText(text);
            findViewById(R.id.share_button).setOnClickListener(v -> startActivity(Intent.createChooser(
                    new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,
                            getString(R.string.app_name) + "\n" + text), getString(R.string.receipt_share))));
        });
    }
}
