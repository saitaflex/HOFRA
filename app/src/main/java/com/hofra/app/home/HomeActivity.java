package com.hofra.app.home;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.TextView;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.hofra.app.MainActivity;
import com.hofra.app.R;
import com.hofra.app.admin.AdminActivity;
import com.hofra.app.core.Fs;
import com.hofra.app.core.Role;
import com.hofra.app.core.Session;
import com.hofra.app.core.UserProfile;
import com.hofra.app.core.Validators;
import com.hofra.app.core.ui.BaseActivity;
import com.hofra.app.core.ui.Reveal;
import com.hofra.app.map.MapActivity;
import com.hofra.app.notify.NotificationsActivity;
import com.hofra.app.payment.PendingPaymentsActivity;
import com.hofra.app.report.ReportActivity;
import com.hofra.app.ticket.TicketListActivity;

import java.util.ArrayList;
import java.util.List;

/** One home per role (citizen, owner, construction worker, administrator), built from tiles. */
public class HomeActivity extends BaseActivity {

    private ViewGroup tiles;
    private TextView notifBadge;
    private ListenerRegistration notifListener;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (!requireSession()) return;
        setContentView(R.layout.activity_home);
        UserProfile me = Session.profile();
        TextView hello = findViewById(R.id.hello_text);
        hello.setText(getString(R.string.home_hello, me.name));
        hello.setOnClickListener(v -> editName(hello));
        ((TextView) findViewById(R.id.role_text)).setText(roleLabel(me.role));
        tiles = findViewById(R.id.tiles);
        notifBadge = findViewById(R.id.notif_badge);
        findViewById(R.id.notif_button).setOnClickListener(v -> open(NotificationsActivity.class, v));
        findViewById(R.id.logout_button).setOnClickListener(v -> confirmLogout());
        // HOFRA pin button: the potholes map (workers get their repair map).
        findViewById(R.id.locate_button).setOnClickListener(v ->
                map(me.role == Role.WORKER ? MapActivity.MODE_WORKER : MapActivity.MODE_CITIZEN, v));

        switch (me.role) {
            case CITIZEN:
                tile(R.string.tile_report, R.string.tile_report_desc, v -> open(ReportActivity.class, v), true);
                tile(R.string.tile_my_reports, R.string.tile_my_reports_desc, v -> list(TicketListActivity.MODE_MINE, v), false);
                tile(R.string.tile_map, R.string.tile_map_desc, v -> map(MapActivity.MODE_CITIZEN, v), false);
                break;
            case OWNER:
                tile(R.string.tile_inbox, R.string.tile_inbox_desc, v -> list(TicketListActivity.MODE_OWNER_PENDING, v), true);
                tile(R.string.tile_owner_all, R.string.tile_owner_all_desc, v -> list(TicketListActivity.MODE_OWNER_ALL, v), false);
                tile(R.string.tile_cash, R.string.tile_cash_desc, v -> open(PendingPaymentsActivity.class, v), false);
                break;
            case WORKER:
                if (me.ownerId == null) {
                    tile(R.string.tile_choose_owner, R.string.tile_choose_owner_desc, v -> chooseOwner(), true);
                } else {
                    tile(R.string.tile_repair_map, R.string.tile_repair_map_desc, v -> map(MapActivity.MODE_WORKER, v), true);
                    tile(R.string.tile_my_repairs, R.string.tile_my_repairs_desc, v -> list(TicketListActivity.MODE_WORKER, v), false);
                }
                break;
            case ADMIN:
                tile(R.string.tile_moderation, R.string.tile_moderation_desc, v -> open(AdminActivity.class, v), true);
                tile(R.string.tile_all_tickets, R.string.tile_all_tickets_desc, v -> list(TicketListActivity.MODE_ALL, v), false);
                tile(R.string.tile_map, R.string.tile_map_desc, v -> map(MapActivity.MODE_CITIZEN, v), false);
                break;
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (Session.uid() == null) return;
        notifListener = FirebaseFirestore.getInstance().collection(Fs.NOTIFICATIONS)
                .whereEqualTo("userId", Session.uid()).whereEqualTo("read", false)
                .addSnapshotListener(this, (snap, e) -> {
                    int n = snap == null ? 0 : snap.size();
                    notifBadge.setVisibility(n > 0 ? View.VISIBLE : View.GONE);
                    notifBadge.setText(n > 99 ? "99+" : String.valueOf(n));
                });
    }

    @Override
    protected void onStop() {
        if (notifListener != null) notifListener.remove();
        super.onStop();
    }

    private void tile(int title, int desc, View.OnClickListener click, boolean primary) {
        View v = LayoutInflater.from(this).inflate(primary ? R.layout.item_tile_primary : R.layout.item_tile, tiles, false);
        ((TextView) v.findViewById(R.id.tile_title)).setText(title);
        ((TextView) v.findViewById(R.id.tile_desc)).setText(desc);
        v.setOnClickListener(click);
        tiles.addView(v);
    }

    private void list(int mode, View origin) {
        Intent i = new Intent(this, TicketListActivity.class).putExtra(TicketListActivity.EXTRA_MODE, mode);
        Reveal.start(this, i, origin);
    }

    private void map(int mode, View origin) {
        Intent i = new Intent(this, MapActivity.class).putExtra(MapActivity.EXTRA_MODE, mode);
        Reveal.start(this, i, origin);
    }

    private int roleLabel(Role r) {
        switch (r) {
            case OWNER: return R.string.role_owner;
            case WORKER: return R.string.role_worker;
            case ADMIN: return R.string.role_admin;
            default: return R.string.role_citizen;
        }
    }

    /** A construction worker links their account to the owner they work for. */
    private void chooseOwner() {
        FirebaseFirestore.getInstance().collection(Fs.USERS).whereEqualTo(Fs.ROLE, Role.OWNER.name()).get()
                .addOnSuccessListener(this, snap -> {
                    List<String> ids = new ArrayList<>();
                    List<String> names = new ArrayList<>();
                    snap.forEach(d -> { ids.add(d.getId()); names.add(d.getString(Fs.NAME)); });
                    if (ids.isEmpty()) { toast(R.string.no_owner_yet); return; }
                    new MaterialAlertDialogBuilder(this).setTitle(R.string.tile_choose_owner)
                            .setItems(names.toArray(new String[0]), (d, which) ->
                                    FirebaseFirestore.getInstance().collection(Fs.USERS).document(Session.uid())
                                            .update(Fs.OWNER_ID, ids.get(which))
                                            .addOnSuccessListener(x -> Session.load().addOnSuccessListener(p -> recreate())))
                            .show();
                });
    }

    private void confirmLogout() {
        new MaterialAlertDialogBuilder(this).setMessage(R.string.logout_confirm)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.logout, (d, w) -> {
                    if (notifListener != null) notifListener.remove();   // stop listening before the token goes
                    Session.signOut();
                    Intent i = new Intent(this, MainActivity.class);
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                    startActivity(i);
                }).show();
    }

    /** Tap "Hi <name>" to change the display name (shown to owners, workers and in the chat). */
    private void editName(TextView hello) {
        EditText input = new EditText(this);
        input.setText(Session.profile().name);
        input.setSingleLine(true);
        input.selectAll();                     // typing replaces the old name
        input.requestFocus();
        int pad = Math.round(20 * getResources().getDisplayMetrics().density);
        android.widget.FrameLayout box = new android.widget.FrameLayout(this);
        box.setPadding(pad, pad / 2, pad, 0);
        box.addView(input);
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.edit_name)
                .setView(box)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.save, (d, w) -> {
                    String name = Validators.cleanText(input.getText().toString(), 60);
                    if (!Validators.isValidName(name)) { toast(R.string.err_name); return; }
                    FirebaseFirestore.getInstance().collection(Fs.USERS).document(Session.uid())
                            .update(Fs.NAME, name)
                            .addOnSuccessListener(x -> Session.load().addOnSuccessListener(p ->
                                    hello.setText(getString(R.string.home_hello, p.name))))
                            .addOnFailureListener(e -> toast(R.string.action_failed));
                })
                .show();
    }
}
