package com.hofra.app;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.core.app.NotificationCompat;

import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.SetOptions;
import com.google.firebase.messaging.FirebaseMessagingService;
import com.google.firebase.messaging.RemoteMessage;

import java.util.HashMap;
import java.util.Map;

public class HofraMessagingService extends FirebaseMessagingService {

    public static final String CHANNEL_ID = "new_reports";
    private static final String TAG = "HofraFCM";

    public static void createChannel(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID, "New reports", NotificationManager.IMPORTANCE_HIGH);
            NotificationManager manager = context.getSystemService(NotificationManager.class);
            manager.createNotificationChannel(channel);
        }
    }

    // Saves the phone's token so the backend knows where to send notifications.
    // For now there is a single owner document: users/owner
    public static void saveToken(String token) {
        Map<String, Object> data = new HashMap<>();
        data.put("fcmToken", token);
        FirebaseFirestore.getInstance()
                .collection("users")
                .document("owner")
                .set(data, SetOptions.merge())
                .addOnSuccessListener(unused -> Log.d(TAG, "Token saved to Firestore"))
                .addOnFailureListener(e -> Log.w(TAG, "Could not save token", e));
    }

    @Override
    public void onNewToken(@NonNull String token) {
        Log.d(TAG, "New FCM token: " + token);
        saveToken(token);
    }

    @Override
    public void onMessageReceived(@NonNull RemoteMessage message) {
        String title = "New report";
        String body = "A new pothole report was submitted";
        if (message.getNotification() != null) {
            if (message.getNotification().getTitle() != null) {
                title = message.getNotification().getTitle();
            }
            if (message.getNotification().getBody() != null) {
                body = message.getNotification().getBody();
            }
        }

        createChannel(this);

        // If the push carries a reportId, tapping it opens that report directly.
        String reportId = message.getData().get("reportId");
        Intent intent;
        if (reportId != null && !reportId.trim().isEmpty()) {
            intent = new Intent(this, ReportDetailActivity.class);
            intent.putExtra(ReportDetailActivity.EXTRA_REPORT_ID, reportId);
        } else {
            intent = new Intent(this, MainActivity.class);
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pendingIntent = PendingIntent.getActivity(
                this, 0, intent, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);

        NotificationCompat.Builder builder = new NotificationCompat.Builder(this, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle(title)
                .setContentText(body)
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setContentIntent(pendingIntent);

        NotificationManager manager = getSystemService(NotificationManager.class);
        manager.notify((int) System.currentTimeMillis(), builder.build());
    }
}