package com.hofra.app;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.util.Log;
import android.widget.Button;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.google.firebase.messaging.FirebaseMessaging;

public class MainActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        Button btnOpenInbox = findViewById(R.id.btnOpenInbox);
        btnOpenInbox.setOnClickListener(v -> {
            Intent intent = new Intent(MainActivity.this, InboxActivity.class);
            startActivity(intent);
        });

        // Tapping a "new report" notification launches this activity with the
        // FCM data extras. Open the report right away instead of the home screen.
        openReportIfRequested(getIntent());

        HofraMessagingService.createChannel(this);

        if (Build.VERSION.SDK_INT >= 33
                && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(
                    this, new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
        }

        FirebaseMessaging.getInstance().getToken().addOnCompleteListener(task -> {
            if (task.isSuccessful()) {
                String token = task.getResult();
                Log.d("HofraFCM", "FCM token: " + token);
                HofraMessagingService.saveToken(token);
            } else {
                Log.w("HofraFCM", "Could not get FCM token", task.getException());
            }
        });
    }

    @Override
    protected void onNewIntent(@NonNull Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        openReportIfRequested(intent);
    }

    private void openReportIfRequested(Intent intent) {
        if (intent == null) {
            return;
        }
        String reportId = intent.getStringExtra("reportId");
        if (reportId == null || reportId.trim().isEmpty()) {
            return;
        }
        Intent detail = new Intent(this, ReportDetailActivity.class);
        detail.putExtra(ReportDetailActivity.EXTRA_REPORT_ID, reportId);
        startActivity(detail);
    }
}