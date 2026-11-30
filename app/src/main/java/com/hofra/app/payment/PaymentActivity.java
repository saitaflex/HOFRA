package com.hofra.app.payment;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;

import com.google.firebase.firestore.FirebaseFirestore;
import com.hofra.app.BuildConfig;
import com.hofra.app.R;
import com.hofra.app.core.Fs;
import com.hofra.app.core.Session;
import com.hofra.app.core.ui.BaseActivity;
import com.hofra.app.ticket.Share;
import com.hofra.app.ticket.ShareStatus;
import com.hofra.app.ticket.TicketRepository;

import java.util.Locale;

/** US-06 / US-07: pay my share with Flouci, Konnect, D17, bank card, cash or in person. */
public class PaymentActivity extends BaseActivity {

    public static final String EXTRA_SHARE = "share_id";

    private Share share;
    private RadioGroup methods;
    private Button payButton;
    private View progress;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (!requireSession()) return;
        setContentView(R.layout.activity_payment);
        methods = findViewById(R.id.methods);
        payButton = findViewById(R.id.pay_button);
        progress = findViewById(R.id.progress);
        findViewById(R.id.sandbox_banner).setVisibility(BuildConfig.PAYMENTS_SANDBOX ? View.VISIBLE : View.GONE);

        for (PaymentMethod m : PaymentMethod.values()) {
            RadioButton r = (RadioButton) getLayoutInflater().inflate(R.layout.item_payment_method, methods, false);
            r.setId(View.generateViewId());
            r.setTag(m);
            r.setText(getString(m.label) + "\n" + getString(m.description));
            methods.addView(r);
        }
        methods.setOnCheckedChangeListener((g, id) -> payButton.setEnabled(id != View.NO_ID));
        payButton.setEnabled(false);
        payButton.setOnClickListener(v -> pay());

        String id = getIntent().getStringExtra(EXTRA_SHARE);
        FirebaseFirestore.getInstance().collection(Fs.SHARES).document(id).get().addOnSuccessListener(this, d -> {
            if (!d.exists()) { finish(); return; }
            share = Share.from(d);
            if (!Session.uid().equals(share.citizenId) || share.status != ShareStatus.UNPAID) { finish(); return; }
            ((TextView) findViewById(R.id.amount_text)).setText(String.format(Locale.US, "%.3f TND", share.amount));
        });
    }

    private PaymentMethod selected() {
        View v = methods.findViewById(methods.getCheckedRadioButtonId());
        return v == null ? null : (PaymentMethod) v.getTag();
    }

    private void pay() {
        PaymentMethod m = selected();
        if (m == null || share == null) return;
        busy(true);
        if (!m.online) {
            new TicketRepository().declareOfflinePayment(share, m).addOnCompleteListener(this, r -> {
                busy(false);
                toast(r.isSuccessful() ? R.string.pay_offline_done : R.string.action_failed);
                if (r.isSuccessful()) finish();
            });
            return;
        }
        PaymentGateway.create().pay(this, share, m, new PaymentGateway.Callback() {
            @Override public void onPaid(String receipt) {
                busy(false);
                startActivity(new Intent(PaymentActivity.this, ReceiptActivity.class)
                        .putExtra(ReceiptActivity.EXTRA_SHARE, share.id));
                finish();
            }
            @Override public void onPendingRedirect() {
                busy(false);
                toast(R.string.pay_redirected);
                finish();
            }
            @Override public void onFailed(Exception e) {
                busy(false);
                if (!(e instanceof InterruptedException)) toast(R.string.pay_failed);
            }
        });
    }

    private void busy(boolean on) {
        progress.setVisibility(on ? View.VISIBLE : View.GONE);
        payButton.setEnabled(!on);
    }
}
