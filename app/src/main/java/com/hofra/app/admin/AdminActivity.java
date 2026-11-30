package com.hofra.app.admin;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.hofra.app.R;
import com.hofra.app.core.Fs;
import com.hofra.app.core.Role;
import com.hofra.app.core.UserProfile;
import com.hofra.app.core.ui.BaseActivity;
import com.hofra.app.ticket.Ticket;
import com.hofra.app.ticket.TicketDetailActivity;
import com.hofra.app.ticket.TicketRepository;

/** US-15: flagged tickets (AI could not confirm) and accounts to suspend or restore. */
public class AdminActivity extends BaseActivity {

    private final TicketRepository repo = new TicketRepository();
    private ViewGroup list;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (!requireSession()) return;
        if (com.hofra.app.core.Session.profile().role != Role.ADMIN) { finish(); return; }
        setContentView(R.layout.activity_simple_list);
        ((TextView) findViewById(R.id.title_text)).setText(R.string.tile_moderation);
        list = findViewById(R.id.items);
        findViewById(R.id.empty_text).setVisibility(View.GONE);
    }

    @Override
    protected void onStart() {
        super.onStart();
        list.removeAllViews();
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        header(R.string.admin_flagged);
        db.collection(Fs.TICKETS).whereEqualTo(Fs.FLAGGED, true).get().addOnSuccessListener(this, snap -> {
            if (snap.isEmpty()) row(getString(R.string.admin_none), null, null);
            for (DocumentSnapshot d : snap.getDocuments()) {
                Ticket t = Ticket.from(d);
                row(getString(R.string.admin_flagged_row, t.reportCount, t.id.substring(0, 6)), getString(R.string.open),
                        v -> startActivity(new Intent(this, TicketDetailActivity.class).putExtra(TicketDetailActivity.EXTRA_ID, t.id)));
            }
            header(R.string.admin_accounts);
            db.collection(Fs.USERS).limit(200).get().addOnSuccessListener(this, users -> {
                for (DocumentSnapshot u : users.getDocuments()) {
                    UserProfile p = UserProfile.from(u);
                    if (p == null || p.role == Role.ADMIN) continue;
                    row(p.name + " · " + p.role.name() + (p.suspended ? " · " + getString(R.string.suspended) : ""),
                            getString(p.suspended ? R.string.restore : R.string.suspend), v -> confirmSuspend(p));
                }
            });
        });
    }

    private void confirmSuspend(UserProfile p) {
        new MaterialAlertDialogBuilder(this)
                .setMessage(getString(p.suspended ? R.string.restore_confirm : R.string.suspend_confirm, p.name))
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.confirm, (d, w) -> repo.setSuspended(p.uid, !p.suspended, "Admin decision")
                        .addOnCompleteListener(this, r -> {
                            toast(r.isSuccessful() ? R.string.done_saved : R.string.action_failed);
                            onStart();
                        }))
                .show();
    }

    private void header(int res) {
        TextView h = (TextView) LayoutInflater.from(this).inflate(R.layout.item_section_header, list, false);
        h.setText(res);
        list.addView(h);
    }

    private void row(String text, String button, View.OnClickListener l) {
        View r = LayoutInflater.from(this).inflate(R.layout.item_action_row, list, false);
        ((TextView) r.findViewById(R.id.row_text)).setText(text);
        TextView btn = r.findViewById(R.id.row_button);
        if (button == null) btn.setVisibility(View.GONE);
        else { btn.setText(button); btn.setOnClickListener(l); }
        list.addView(r);
    }
}
