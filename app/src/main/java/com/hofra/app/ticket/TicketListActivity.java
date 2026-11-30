package com.hofra.app.ticket;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.text.format.DateUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;
import com.hofra.app.R;
import com.hofra.app.core.Fs;
import com.hofra.app.core.Session;
import com.hofra.app.core.ui.BaseActivity;
import com.hofra.app.core.ui.Reveal;
import com.hofra.app.report.TicketStatus;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/** Ticket lists: my reports, owner inbox, owner tickets, worker repairs, all tickets (admin). Live updates. */
public class TicketListActivity extends BaseActivity {

    public static final String EXTRA_MODE = "mode";
    public static final int MODE_MINE = 0, MODE_OWNER_PENDING = 1, MODE_OWNER_ALL = 2, MODE_WORKER = 3, MODE_ALL = 4;

    private int mode;
    private final List<Ticket> items = new ArrayList<>();
    private Adapter adapter;
    private TextView empty;
    private ListenerRegistration listener;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (!requireSession()) return;
        setContentView(R.layout.activity_list);
        mode = getIntent().getIntExtra(EXTRA_MODE, MODE_MINE);
        ((TextView) findViewById(R.id.title_text)).setText(title());
        empty = findViewById(R.id.empty_text);
        RecyclerView list = findViewById(R.id.list);
        list.setLayoutManager(new LinearLayoutManager(this));
        adapter = new Adapter();
        list.setAdapter(adapter);
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (Session.profile() == null) return;
        listener = query().addSnapshotListener(this, (snap, e) -> {
            if (snap == null) return;
            items.clear();
            snap.forEach(d -> {
                Ticket t = Ticket.from(d);
                if (keep(t)) items.add(t);
            });
            Collections.sort(items, (a, c) -> {
                long ta = a.createdAt == null ? Long.MAX_VALUE : a.createdAt.toDate().getTime();
                long tc = c.createdAt == null ? Long.MAX_VALUE : c.createdAt.toDate().getTime();
                return Long.compare(tc, ta); // newest first
            });
            adapter.notifyDataSetChanged();
            empty.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
        });
    }

    @Override
    protected void onStop() {
        if (listener != null) listener.remove();
        super.onStop();
    }

    private int title() {
        switch (mode) {
            case MODE_OWNER_PENDING: return R.string.tile_inbox;
            case MODE_OWNER_ALL: return R.string.tile_owner_all;
            case MODE_WORKER: return R.string.tile_my_repairs;
            case MODE_ALL: return R.string.tile_all_tickets;
            default: return R.string.tile_my_reports;
        }
    }

    /** Single-field queries only (no composite index needed); finer filtering in keep(). */
    private Query query() {
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        switch (mode) {
            case MODE_OWNER_PENDING:
            case MODE_OWNER_ALL:
                return db.collection(Fs.TICKETS).whereEqualTo(Fs.OWNER_ID, Session.uid());
            case MODE_WORKER:
                return db.collection(Fs.TICKETS).whereEqualTo(Fs.OWNER_ID, Session.profile().ownerId);
            case MODE_ALL:
                return db.collection(Fs.TICKETS).limit(300);
            default:
                return db.collection(Fs.TICKETS).whereArrayContains(Fs.REPORTER_IDS, Session.uid());
        }
    }

    private boolean keep(Ticket t) {
        switch (mode) {
            case MODE_OWNER_PENDING: return t.status == TicketStatus.PENDING;
            case MODE_WORKER:
                return (t.status == TicketStatus.APPROVED && t.isFullyFunded())
                        || (t.status == TicketStatus.IN_REPAIR && Session.uid().equals(t.workerId));
            default: return true;
        }
    }

    private class Adapter extends RecyclerView.Adapter<Holder> {
        @NonNull @Override
        public Holder onCreateViewHolder(@NonNull ViewGroup p, int type) {
            return new Holder(LayoutInflater.from(p.getContext()).inflate(R.layout.item_ticket, p, false));
        }

        @Override
        public void onBindViewHolder(@NonNull Holder h, int pos) {
            Ticket t = items.get(pos);
            h.status.setText(StatusUi.label(t.status));
            h.status.setBackgroundTintList(ColorStateList.valueOf(ContextCompat.getColor(h.itemView.getContext(),
                    StatusUi.color(t.status))));
            h.title.setText(getString(R.string.ticket_title, t.reportCount));
            h.when.setText(t.createdAt == null ? getString(R.string.just_now)
                    : DateUtils.getRelativeTimeSpanString(t.createdAt.toDate().getTime()));
            h.place.setText(String.format(Locale.US, "%.4f, %.4f", t.latitude, t.longitude));
            if (t.cost > 0) {
                h.funding.setVisibility(View.VISIBLE);
                h.funding.setProgress(t.fundingPercent());
            } else {
                h.funding.setVisibility(View.GONE);
            }
            h.photo.setImageDrawable(null);
            PhotoLoader.into(t.firstPhotoId, h.photo);
            h.itemView.setOnClickListener(v -> Reveal.start(TicketListActivity.this,
                    new Intent(TicketListActivity.this, TicketDetailActivity.class)
                            .putExtra(TicketDetailActivity.EXTRA_ID, t.id), v));
        }

        @Override public int getItemCount() { return items.size(); }
    }

    private static class Holder extends RecyclerView.ViewHolder {
        final TextView status, title, when, place;
        final ImageView photo;
        final ProgressBar funding;

        Holder(View v) {
            super(v);
            status = v.findViewById(R.id.status_chip);
            title = v.findViewById(R.id.ticket_title);
            when = v.findViewById(R.id.ticket_when);
            place = v.findViewById(R.id.ticket_place);
            photo = v.findViewById(R.id.ticket_photo);
            funding = v.findViewById(R.id.funding_bar);
        }
    }
}
