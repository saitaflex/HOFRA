package com.hofra.app.notify;

import android.content.Intent;
import android.os.Bundle;
import android.text.format.DateUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.WriteBatch;
import com.hofra.app.R;
import com.hofra.app.core.Fs;
import com.hofra.app.core.Session;
import com.hofra.app.core.ui.BaseActivity;
import com.hofra.app.ticket.TicketDetailActivity;

import java.util.ArrayList;
import java.util.List;

/** In-app notifications (status changes, cost set, payments, repairs). Opening the list marks them read. */
public class NotificationsActivity extends BaseActivity {

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (!requireSession()) return;
        setContentView(R.layout.activity_simple_list);
        ((TextView) findViewById(R.id.title_text)).setText(R.string.notifications);
        ViewGroup list = findViewById(R.id.items);
        TextView empty = findViewById(R.id.empty_text);
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        db.collection(Fs.NOTIFICATIONS).whereEqualTo("userId", Session.uid()).get().addOnSuccessListener(this, snap -> {
            List<DocumentSnapshot> docs = new ArrayList<>(snap.getDocuments());
            docs.sort((a, c) -> Long.compare(ms(c.getTimestamp("sentAt")), ms(a.getTimestamp("sentAt"))));
            WriteBatch batch = db.batch();
            int unread = 0;
            for (DocumentSnapshot d : docs.subList(0, Math.min(100, docs.size()))) {
                View row = LayoutInflater.from(this).inflate(R.layout.item_notification, list, false);
                ((TextView) row.findViewById(R.id.message)).setText(d.getString("message"));
                Timestamp ts = d.getTimestamp("sentAt");
                ((TextView) row.findViewById(R.id.when)).setText(ts == null ? "" :
                        DateUtils.getRelativeTimeSpanString(ts.toDate().getTime()));
                if (!Boolean.TRUE.equals(d.getBoolean("read"))) {
                    row.findViewById(R.id.unread_dot).setVisibility(View.VISIBLE);
                    batch.update(d.getReference(), "read", true);
                    unread++;
                }
                String ticketId = d.getString("ticketId");
                if (ticketId != null) row.setOnClickListener(v -> startActivity(
                        new Intent(this, TicketDetailActivity.class).putExtra(TicketDetailActivity.EXTRA_ID, ticketId)));
                list.addView(row);
            }
            if (unread > 0) batch.commit();
            empty.setVisibility(docs.isEmpty() ? View.VISIBLE : View.GONE);
        });
    }

    private static long ms(Timestamp t) {
        return t == null ? 0 : t.toDate().getTime();
    }
}
