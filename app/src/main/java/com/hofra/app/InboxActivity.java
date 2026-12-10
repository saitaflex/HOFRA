package com.hofra.app;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

public class InboxActivity extends AppCompatActivity {

    private RecyclerView rvReports;
    private TextView tvEmptyState;
    private ReportAdapter adapter;
    private FirebaseFirestore db;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_inbox);

        rvReports = findViewById(R.id.rvReports);
        tvEmptyState = findViewById(R.id.tvEmptyState);

        rvReports.setLayoutManager(new LinearLayoutManager(this));
        adapter = new ReportAdapter(report -> {
            Intent intent = new Intent(InboxActivity.this, ReportDetailActivity.class);
            intent.putExtra(ReportDetailActivity.EXTRA_REPORT_ID, report.getId());
            startActivity(intent);
        });
        rvReports.setAdapter(adapter);

        db = FirebaseFirestore.getInstance();
        loadReports();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (db != null) {
            loadReports();
        }
    }

    private void loadReports() {
        db.collection("reports")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .get()
                .addOnSuccessListener(queryDocumentSnapshots -> {
                    List<Report> list = new ArrayList<>();
                    for (DocumentSnapshot doc : queryDocumentSnapshots.getDocuments()) {
                        Report report = new Report();
                        report.setId(doc.getId());
                        report.setNote(doc.getString("note"));
                        report.setPhotoUrl(doc.getString("photoUrl"));

                        Double lat = doc.getDouble("latitude");
                        Double lng = doc.getDouble("longitude");
                        report.setLatitude(lat != null ? lat : 0.0);
                        report.setLongitude(lng != null ? lng : 0.0);

                        Timestamp ts = doc.getTimestamp("createdAt");
                        report.setCreatedAt(ts);

                        Boolean readVal = doc.getBoolean("read");
                        report.setRead(readVal != null && readVal);

                        list.add(report);
                    }

                    // Unread (false) first, then newest createdAt first
                    Collections.sort(list, new Comparator<Report>() {
                        @Override
                        public int compare(Report a, Report b) {
                            if (a.isRead() != b.isRead()) {
                                return a.isRead() ? 1 : -1;
                            }
                            long timeA = a.getCreatedAt() != null ? a.getCreatedAt().toDate().getTime() : 0L;
                            long timeB = b.getCreatedAt() != null ? b.getCreatedAt().toDate().getTime() : 0L;
                            return Long.compare(timeB, timeA);
                        }
                    });

                    adapter.setReports(list);
                    tvEmptyState.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
                })
                .addOnFailureListener(e -> {
                    Toast.makeText(
                            InboxActivity.this,
                            "Failed to load reports: " + e.getMessage(),
                            Toast.LENGTH_LONG
                    ).show();
                });
    }
}