package com.hofra.app.ticket;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;

import com.google.android.gms.tasks.Task;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.hofra.app.R;
import com.hofra.app.ai.PotholeDetector;
import com.hofra.app.ai.PotholeVerdict;
import com.hofra.app.chat.ChatActivity;
import com.hofra.app.core.Fs;
import com.hofra.app.core.Role;
import com.hofra.app.core.Session;
import com.hofra.app.core.ui.BaseActivity;
import com.hofra.app.core.ui.Reveal;
import com.hofra.app.payment.PaymentActivity;
import com.hofra.app.payment.ReceiptActivity;
import com.hofra.app.report.ImageCompressor;
import com.hofra.app.report.TicketStatus;

import java.io.File;
import java.io.IOException;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** One ticket, with the actions allowed for the current role and status (owner, citizen, worker, admin). */
public class TicketDetailActivity extends BaseActivity {

    public static final String EXTRA_ID = "ticket_id";

    private final TicketRepository repo = new TicketRepository();
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private ListenerRegistration ticketListener, shareListener;
    private Ticket ticket;
    private Share myShare;

    private TextView statusChip, title, info, fundingText, shareText;
    private ProgressBar fundingBar, progress;
    private ImageView photo, repairPhoto;
    private LinearLayout actions;
    private View fundingPanel, sharePanel, repairPanel;
    private File repairFile;

    private final ActivityResultLauncher<Uri> takeRepairPhoto =
            registerForActivityResult(new ActivityResultContracts.TakePicture(), ok -> {
                if (ok && repairFile != null && repairFile.length() > 0) checkAndUploadRepair();
            });

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (!requireSession()) return;
        setContentView(R.layout.activity_ticket_detail);
        statusChip = findViewById(R.id.status_chip);
        title = findViewById(R.id.ticket_title);
        info = findViewById(R.id.ticket_info);
        fundingPanel = findViewById(R.id.funding_panel);
        fundingBar = findViewById(R.id.funding_bar);
        fundingText = findViewById(R.id.funding_text);
        sharePanel = findViewById(R.id.share_panel);
        shareText = findViewById(R.id.share_text);
        repairPanel = findViewById(R.id.repair_panel);
        photo = findViewById(R.id.ticket_photo);
        repairPhoto = findViewById(R.id.repair_photo);
        actions = findViewById(R.id.actions);
        progress = findViewById(R.id.progress);
    }

    @Override
    protected void onStart() {
        super.onStart();
        String id = getIntent().getStringExtra(EXTRA_ID);
        if (id == null || Session.profile() == null) { finish(); return; }
        ticketListener = repo.ticket(id).addSnapshotListener(this, (snap, e) -> {
            if (snap == null || !snap.exists()) return;
            ticket = Ticket.from(snap);
            render();
        });
        shareListener = FirebaseFirestore.getInstance().collection(Fs.SHARES)
                .document(TicketRepository.shareId(id, Session.uid()))
                .addSnapshotListener(this, (snap, e) -> {
                    myShare = snap != null && snap.exists() ? Share.from(snap) : null;
                    if (ticket != null) render();
                });
    }

    @Override
    protected void onStop() {
        if (ticketListener != null) ticketListener.remove();
        if (shareListener != null) shareListener.remove();
        super.onStop();
    }

    @Override
    protected void onDestroy() {
        io.shutdown();
        super.onDestroy();
    }

    private void render() {
        Ticket t = ticket;
        statusChip.setText(StatusUi.label(t.status));
        statusChip.setBackgroundTintList(ColorStateList.valueOf(ContextCompat.getColor(this, StatusUi.color(t.status))));
        title.setText(getString(R.string.ticket_title, t.reportCount));
        StringBuilder sb = new StringBuilder();
        sb.append(getString(R.string.ticket_location, String.format(Locale.US, "%.5f, %.5f", t.latitude, t.longitude)));
        if (t.severity != null) sb.append('\n').append(getString(R.string.ticket_severity, t.severity));
        if (t.status == TicketStatus.REJECTED && t.rejectReason != null)
            sb.append('\n').append(getString(R.string.ticket_reject_reason, t.rejectReason));
        // Only the people who act on a flag see it (citizens would just be confused).
        Role me = com.hofra.app.core.Session.profile().role;
        if (t.flagged && me != Role.CITIZEN) sb.append('\n').append(getString(R.string.ticket_flagged));
        info.setText(sb);
        PhotoLoader.into(t.firstPhotoId, photo);

        fundingPanel.setVisibility(t.cost > 0 ? View.VISIBLE : View.GONE);
        if (t.cost > 0) {
            fundingBar.setProgress(t.fundingPercent());
            fundingText.setText(getString(R.string.funding_text,
                    String.format(Locale.US, "%.3f", t.fundedAmount), String.format(Locale.US, "%.3f", t.cost),
                    t.fundingPercent()));
        }
        repairPanel.setVisibility(t.repairPhotoId != null ? View.VISIBLE : View.GONE);
        if (t.repairPhotoId != null) PhotoLoader.into(t.repairPhotoId, repairPhoto);

        sharePanel.setVisibility(myShare != null ? View.VISIBLE : View.GONE);
        if (myShare != null) shareText.setText(shareLabel(myShare));

        renderActions();
    }

    private String shareLabel(Share s) {
        String amount = String.format(Locale.US, "%.3f TND", s.amount);
        switch (s.status) {
            case PAID: return getString(R.string.share_paid, amount, s.receiptNumber);
            case PENDING_CONFIRMATION: return getString(R.string.share_pending, amount);
            default: return getString(R.string.share_unpaid, amount);
        }
    }

    private void renderActions() {
        actions.removeAllViews();
        Ticket t = ticket;
        Role role = Session.profile().role;
        String me = Session.uid();
        boolean participant = t.reporterIds.contains(me) || me.equals(t.ownerId) || me.equals(t.workerId)
                || role == Role.ADMIN;

        if (role == Role.OWNER && me.equals(t.ownerId)) {
            if (t.status == TicketStatus.PENDING) {
                action(R.string.action_approve, true, v -> run(repo.approve(t), R.string.done_approved));
                action(R.string.action_reject, false, v -> askText(R.string.action_reject, R.string.reject_hint,
                        txt -> run(repo.reject(t, txt), R.string.done_rejected)));
            } else if (t.status == TicketStatus.APPROVED && t.cost <= 0) {
                action(R.string.action_set_cost, true, v -> askCost());
            } else if (t.status == TicketStatus.IN_REPAIR && t.repairConfirmed) {
                action(R.string.action_close, true, v -> run(repo.close(t), R.string.done_closed));
            }
        }
        if (myShare != null) {
            if (myShare.status == ShareStatus.UNPAID) {
                action(R.string.action_pay, true, v -> Reveal.start(this,
                        new Intent(this, PaymentActivity.class).putExtra(PaymentActivity.EXTRA_SHARE, myShare.id), v));
            } else if (myShare.status == ShareStatus.PAID) {
                action(R.string.action_receipt, false, v -> Reveal.start(this,
                        new Intent(this, ReceiptActivity.class).putExtra(ReceiptActivity.EXTRA_SHARE, myShare.id), v));
            }
        }
        if (role == Role.WORKER && t.ownerId != null && t.ownerId.equals(Session.profile().ownerId)) {
            if (t.status == TicketStatus.APPROVED && t.isFullyFunded()) {
                action(R.string.action_start_repair, true, v -> run(repo.startRepair(t), R.string.done_started));
            } else if (t.status == TicketStatus.IN_REPAIR && me.equals(t.workerId) && t.repairPhotoId == null) {
                action(R.string.action_repair_done, true, v -> takeRepair());
            }
        }
        if (role == Role.ADMIN && t.flagged) {
            action(t.repairPhotoId != null ? R.string.action_admin_approve_repair : R.string.action_admin_keep_report,
                    true, v -> run(repo.clearFlag(t), R.string.done_saved));
            action(R.string.action_admin_remove, false, v -> askText(R.string.action_admin_remove, R.string.reason_hint,
                    txt -> run(repo.deleteTicketContent(t, txt), R.string.done_saved)));
        }
        if (participant && t.status != TicketStatus.REJECTED) {
            action(R.string.action_chat, false, v -> Reveal.start(this,
                    new Intent(this, ChatActivity.class).putExtra(ChatActivity.EXTRA_TICKET, t.id), v));
        }
        action(R.string.action_directions, false, v -> startActivity(new Intent(Intent.ACTION_VIEW,
                Uri.parse(String.format(Locale.US, "geo:%f,%f?q=%f,%f(Pothole)", t.latitude, t.longitude, t.latitude, t.longitude)))));
    }

    private void action(int label, boolean primary, View.OnClickListener l) {
        Button btn = (Button) getLayoutInflater().inflate(primary ? R.layout.button_primary : R.layout.button_secondary,
                actions, false);
        btn.setText(label);
        btn.setOnClickListener(l);
        actions.addView(btn);
    }

    private void run(Task<Void> task, int successMsg) {
        progress.setVisibility(View.VISIBLE);
        task.addOnCompleteListener(this, r -> {
            progress.setVisibility(View.GONE);
            toast(r.isSuccessful() ? successMsg : R.string.action_failed);
        });
    }

    private interface TextResult { void on(String text); }

    private void askText(int titleRes, int hintRes, TextResult cb) {
        EditText input = new EditText(this);
        input.setHint(hintRes);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        new MaterialAlertDialogBuilder(this).setTitle(titleRes).setView(wrap(input))
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.confirm, (d, w) -> {
                    String s = input.getText().toString().trim();
                    if (s.length() < 3) { toast(R.string.err_reason); return; }
                    cb.on(s);
                }).show();
    }

    private void askCost() {
        EditText input = new EditText(this);
        input.setHint(R.string.cost_hint);
        input.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        new MaterialAlertDialogBuilder(this).setTitle(R.string.action_set_cost)
                .setMessage(getString(R.string.cost_split_info, ticket.reporterIds.size()))
                .setView(wrap(input))
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.confirm, (d, w) -> {
                    double cost;
                    try { cost = Double.parseDouble(input.getText().toString().replace(',', '.')); }
                    catch (NumberFormatException e) { toast(R.string.err_cost); return; }
                    if (!com.hofra.app.core.Validators.isValidCost(cost)) { toast(R.string.err_cost); return; }
                    run(repo.setCost(ticket, cost), R.string.done_cost);
                }).show();
    }

    private View wrap(View v) {
        LinearLayout box = new LinearLayout(this);
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        box.setPadding(pad, pad / 2, pad, 0);
        box.addView(v, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));
        return box;
    }

    // ----- US-17: construction worker marks the repair done with an AI-checked photo -----

    private void takeRepair() {
        try {
            File dir = new File(getFilesDir(), "photos");
            if (!dir.exists() && !dir.mkdirs()) throw new IOException();
            repairFile = File.createTempFile("repair_", ".jpg", dir);
            takeRepairPhoto.launch(FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", repairFile));
        } catch (IOException e) {
            toast(R.string.report_photo_error);
        }
    }

    private void checkAndUploadRepair() {
        progress.setVisibility(View.VISIBLE);
        toast(R.string.ai_checking);
        File f = repairFile;
        io.execute(() -> {
            android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND);
            try {
                PotholeVerdict v = PotholeDetector.get(this).analyse(f.getAbsolutePath());
                byte[] jpeg = ImageCompressor.compress(f.getAbsolutePath());
                runOnUiThread(() -> repo.markRepairDone(ticket, jpeg, v.isRepaired())
                        .addOnCompleteListener(this, r -> {
                            progress.setVisibility(View.GONE);
                            //noinspection ResultOfMethodCallIgnored
                            f.delete();
                            if (!r.isSuccessful()) { toast(R.string.action_failed); return; }
                            toast(v.isRepaired() ? R.string.ai_repair_confirmed : R.string.ai_repair_not_confirmed);
                        }));
            } catch (Exception e) {
                runOnUiThread(() -> { progress.setVisibility(View.GONE); toast(R.string.ai_failed); });
            }
        });
    }
}
