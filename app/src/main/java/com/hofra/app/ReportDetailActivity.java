package com.hofra.app;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Bundle;
import android.text.InputFilter;
import android.text.InputType;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.Executors;

public class ReportDetailActivity extends AppCompatActivity {

    public static final String EXTRA_REPORT_ID = "report_id";
    private static final int MAX_REASON_LENGTH = 500;

    private TextView tvDetailStatus;
    private ImageView ivReportPhoto;
    private TextView tvDetailNote;
    private TextView tvDetailLocation;
    private TextView tvDetailPhotoUrl;
    private TextView tvDecision;
    private Button btnApprove;
    private Button btnReject;
    private FirebaseFirestore db;
    private String reportId;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_report_detail);

        tvDetailStatus = findViewById(R.id.tvDetailStatus);
        ivReportPhoto = findViewById(R.id.ivReportPhoto);
        tvDetailNote = findViewById(R.id.tvDetailNote);
        tvDetailLocation = findViewById(R.id.tvDetailLocation);
        tvDetailPhotoUrl = findViewById(R.id.tvDetailPhotoUrl);
        tvDecision = findViewById(R.id.tvDecision);
        btnApprove = findViewById(R.id.btnApprove);
        btnReject = findViewById(R.id.btnReject);

        reportId = getIntent().getStringExtra(EXTRA_REPORT_ID);
        if (reportId == null || reportId.trim().isEmpty()) {
            Toast.makeText(this, "Missing report ID", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        db = FirebaseFirestore.getInstance();

        btnApprove.setOnClickListener(v -> submitDecision(Report.STATUS_APPROVED, null));
        btnReject.setOnClickListener(v -> showRejectDialog());

        loadAndMarkRead(reportId);
    }

    private void loadAndMarkRead(String reportId) {
        db.collection("reports")
                .document(reportId)
                .get()
                .addOnSuccessListener(doc -> {
                    if (!doc.exists()) {
                        Toast.makeText(this, "Report not found", Toast.LENGTH_SHORT).show();
                        finish();
                        return;
                    }

                    String note = doc.getString("note");
                    String photoUrl = doc.getString("photoUrl");
                    Double lat = doc.getDouble("latitude");
                    Double lng = doc.getDouble("longitude");
                    Boolean readVal = doc.getBoolean("read");
                    boolean wasRead = readVal != null && readVal;

                    tvDetailStatus.setText(wasRead ? "Status: READ" : "Status: UNREAD (marking as READ)");
                    tvDetailNote.setText((note == null || note.trim().isEmpty()) ? "(No note)" : note);

                    double latitude = lat != null ? lat : 0.0;
                    double longitude = lng != null ? lng : 0.0;
                    tvDetailLocation.setText(String.format(
                            Locale.US,
                            "Location: %.6f, %.6f",
                            latitude,
                            longitude
                    ));

                    if (photoUrl != null && !photoUrl.trim().isEmpty()) {
                        tvDetailPhotoUrl.setText("Photo: " + photoUrl);
                        loadImageFromUrl(photoUrl.trim());
                    } else {
                        tvDetailPhotoUrl.setText("Photo: (none)");
                        ivReportPhoto.setVisibility(View.GONE);
                    }

                    // US-03: show Approve/Reject for pending reports, or the decision otherwise
                    renderDecision(doc.getString("status"), doc.getString("rejectionReason"));

                    if (!wasRead) {
                        doc.getReference()
                                .update("read", true)
                                .addOnSuccessListener(unused -> tvDetailStatus.setText("Status: READ"));
                    }
                })
                .addOnFailureListener(e -> {
                    Toast.makeText(
                            this,
                            "Failed to load report: " + e.getMessage(),
                            Toast.LENGTH_LONG
                    ).show();
                });
    }

    // ---------------------------------------------------------------------
    // US-03: approve / reject
    // ---------------------------------------------------------------------

    private void renderDecision(String status, String reason) {
        boolean pending = status == null
                || status.trim().isEmpty()
                || Report.STATUS_PENDING.equals(status);

        btnApprove.setVisibility(pending ? View.VISIBLE : View.GONE);
        btnReject.setVisibility(pending ? View.VISIBLE : View.GONE);
        setButtonsEnabled(true);

        if (pending) {
            tvDecision.setVisibility(View.GONE);
            return;
        }

        String text = "Decision: " + status;
        if (Report.STATUS_REJECTED.equals(status) && reason != null && !reason.trim().isEmpty()) {
            text += "\nReason: " + reason;
        }
        tvDecision.setText(text);
        tvDecision.setVisibility(View.VISIBLE);
    }

    private void setButtonsEnabled(boolean enabled) {
        btnApprove.setEnabled(enabled);
        btnReject.setEnabled(enabled);
    }

    // Reject requires a reason: the dialog stays open until the reason is not empty.
    private void showRejectDialog() {
        final EditText input = new EditText(this);
        input.setHint("Reason for rejection (required)");
        input.setInputType(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        input.setMinLines(2);
        input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(MAX_REASON_LENGTH)});

        FrameLayout container = new FrameLayout(this);
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        container.setPadding(pad, pad / 2, pad, 0);
        container.addView(input, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        final AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Reject report")
                .setView(container)
                .setPositiveButton("Reject", null) // listener set below so it does not auto-dismiss
                .setNegativeButton("Cancel", null)
                .create();

        dialog.setOnShowListener(d ->
                dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                    String reason = input.getText().toString().trim();
                    if (reason.isEmpty()) {
                        input.setError("A reason is required");
                        return;
                    }
                    dialog.dismiss();
                    submitDecision(Report.STATUS_REJECTED, reason);
                }));

        dialog.show();
    }

    // Updates the report in a transaction so a report that was already decided
    // (e.g. from another phone) cannot be decided twice.
    private void submitDecision(String newStatus, String reason) {
        if (Report.STATUS_REJECTED.equals(newStatus)
                && (reason == null || reason.trim().isEmpty())) {
            Toast.makeText(this, "A reason is required to reject", Toast.LENGTH_SHORT).show();
            return;
        }

        setButtonsEnabled(false);
        final DocumentReference ref = db.collection("reports").document(reportId);

        db.runTransaction(transaction -> {
            DocumentSnapshot snap = transaction.get(ref);
            String current = snap.getString("status");
            if (current != null && !current.isEmpty() && !Report.STATUS_PENDING.equals(current)) {
                throw new FirebaseFirestoreException(
                        "Already decided", FirebaseFirestoreException.Code.ABORTED);
            }

            Map<String, Object> updates = new HashMap<>();
            updates.put("status", newStatus);
            updates.put("decidedAt", FieldValue.serverTimestamp());
            updates.put("decidedBy", "owner"); // single owner for now (see users/owner)
            if (Report.STATUS_REJECTED.equals(newStatus)) {
                updates.put("rejectionReason", reason.trim());
            }
            transaction.update(ref, updates);
            return null;
        }).addOnSuccessListener(unused -> {
            Toast.makeText(
                    this,
                    Report.STATUS_APPROVED.equals(newStatus) ? "Report approved" : "Report rejected",
                    Toast.LENGTH_SHORT
            ).show();
            renderDecision(newStatus, reason);
        }).addOnFailureListener(e -> {
            boolean alreadyDecided = e instanceof FirebaseFirestoreException
                    && ((FirebaseFirestoreException) e).getCode()
                    == FirebaseFirestoreException.Code.ABORTED;
            Toast.makeText(
                    this,
                    alreadyDecided
                            ? "This report was already decided"
                            : "Could not save decision: " + e.getMessage(),
                    Toast.LENGTH_LONG
            ).show();
            if (alreadyDecided) {
                loadAndMarkRead(reportId); // refresh to show the existing decision
            } else {
                setButtonsEnabled(true);
            }
        });
    }

    private void loadImageFromUrl(String imageUrl) {
        Executors.newSingleThreadExecutor().execute(() -> {
            HttpURLConnection connection = null;
            try {
                URL url = new URL(imageUrl);
                connection = (HttpURLConnection) url.openConnection();
                connection.setConnectTimeout(8000);
                connection.setReadTimeout(8000);
                connection.setInstanceFollowRedirects(true);
                connection.connect();

                try (InputStream input = connection.getInputStream()) {
                    Bitmap bitmap = BitmapFactory.decodeStream(input);
                    runOnUiThread(() -> {
                        if (bitmap != null) {
                            ivReportPhoto.setImageBitmap(bitmap);
                            ivReportPhoto.setVisibility(View.VISIBLE);
                        } else {
                            ivReportPhoto.setVisibility(View.GONE);
                        }
                    });
                }
            } catch (Exception ignored) {
                runOnUiThread(() -> ivReportPhoto.setVisibility(View.GONE));
            } finally {
                if (connection != null) {
                    connection.disconnect();
                }
            }
        });
    }
}
