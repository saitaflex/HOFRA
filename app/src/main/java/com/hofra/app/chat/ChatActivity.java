package com.hofra.app.chat;

import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;
import com.hofra.app.R;
import com.hofra.app.core.Fs;
import com.hofra.app.core.Role;
import com.hofra.app.core.Session;
import com.hofra.app.core.ui.BaseActivity;
import com.hofra.app.ticket.TicketRepository;

/** US-10: problem chat of one ticket (reporters, owner, worker). Long-press to report or (admin) delete. */
public class ChatActivity extends BaseActivity {

    public static final String EXTRA_TICKET = "ticket_id";

    private final TicketRepository repo = new TicketRepository();
    private String ticketId;
    private LinearLayout messages;
    private ScrollView scroll;
    private EditText input;
    private ListenerRegistration listener;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (!requireSession()) return;
        setContentView(R.layout.activity_chat);
        ticketId = getIntent().getStringExtra(EXTRA_TICKET);
        messages = findViewById(R.id.messages);
        scroll = findViewById(R.id.scroll);
        input = findViewById(R.id.message_input);
        findViewById(R.id.send_button).setOnClickListener(v -> send());
    }

    @Override
    protected void onStart() {
        super.onStart();
        listener = repo.ticket(ticketId).collection(Fs.MESSAGES).orderBy(Fs.CREATED_AT, Query.Direction.ASCENDING)
                .limitToLast(200).addSnapshotListener(this, (snap, e) -> {
                    if (snap == null) return;
                    messages.removeAllViews();
                    for (DocumentSnapshot d : snap.getDocuments()) addBubble(d);
                    scroll.post(() -> scroll.fullScroll(View.FOCUS_DOWN));
                });
    }

    @Override
    protected void onStop() {
        if (listener != null) listener.remove();
        super.onStop();
    }

    private void addBubble(DocumentSnapshot d) {
        boolean mine = Session.uid().equals(d.getString("senderId"));
        View v = LayoutInflater.from(this).inflate(mine ? R.layout.item_message_mine : R.layout.item_message, messages, false);
        ((TextView) v.findViewById(R.id.sender)).setText(mine ? getString(R.string.chat_you) : d.getString("senderName"));
        ((TextView) v.findViewById(R.id.text)).setText(d.getString("text"));
        LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) v.getLayoutParams();
        lp.gravity = mine ? Gravity.END : Gravity.START;
        v.setOnLongClickListener(x -> { moderate(d.getId(), mine); return true; });
        messages.addView(v);
    }

    private void moderate(String messageId, boolean mine) {
        boolean admin = Session.profile().role == Role.ADMIN;
        if (!admin && mine) return;
        new MaterialAlertDialogBuilder(this)
                .setMessage(admin ? R.string.chat_delete_confirm : R.string.chat_report_confirm)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(admin ? R.string.delete : R.string.chat_report, (dlg, w) ->
                        (admin ? repo.deleteMessage(ticketId, messageId, "Inappropriate message")
                                : repo.flagMessage(ticketId, messageId))
                                .addOnCompleteListener(this, r -> toast(r.isSuccessful()
                                        ? R.string.done_saved : R.string.action_failed)))
                .show();
    }

    private void send() {
        String text = input.getText().toString();
        if (text.trim().isEmpty()) return;
        input.setText("");
        repo.sendMessage(ticketId, text).addOnFailureListener(this, e -> toast(R.string.action_failed));
    }
}
