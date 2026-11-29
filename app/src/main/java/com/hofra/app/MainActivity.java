package com.hofra.app;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.util.Log;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.google.firebase.messaging.FirebaseMessaging;
import com.hofra.app.report.ReportActivity;
import com.hofra.app.report.ReportUploadWorker;

public class MainActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        findViewById(R.id.report_button).setOnClickListener(
                v -> startActivity(new Intent(this, ReportActivity.class)));
        // Send any report that was saved while offline.
        ReportUploadWorker.schedule(this);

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
}