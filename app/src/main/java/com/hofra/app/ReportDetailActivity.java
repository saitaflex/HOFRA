package com.hofra.app;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.firestore.FirebaseFirestore;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Locale;
import java.util.concurrent.Executors;

public class ReportDetailActivity extends AppCompatActivity {

    public static final String EXTRA_REPORT_ID = "report_id";

    private TextView tvDetailStatus;
    private ImageView ivReportPhoto;
    private TextView tvDetailNote;
    private TextView tvDetailLocation;
    private TextView tvDetailPhotoUrl;
    private FirebaseFirestore db;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_report_detail);

        tvDetailStatus = findViewById(R.id.tvDetailStatus);
        ivReportPhoto = findViewById(R.id.ivReportPhoto);
        tvDetailNote = findViewById(R.id.tvDetailNote);
        tvDetailLocation = findViewById(R.id.tvDetailLocation);
        tvDetailPhotoUrl = findViewById(R.id.tvDetailPhotoUrl);

        String reportId = getIntent().getStringExtra(EXTRA_REPORT_ID);
        if (reportId == null || reportId.trim().isEmpty()) {
            Toast.makeText(this, "Missing report ID", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        db = FirebaseFirestore.getInstance();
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