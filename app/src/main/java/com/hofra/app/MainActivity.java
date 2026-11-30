package com.hofra.app;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.util.Log;
import android.view.View;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.google.firebase.messaging.FirebaseMessaging;
import com.hofra.app.auth.LoginActivity;
import com.hofra.app.auth.SignUpActivity;
import com.hofra.app.core.Session;
import com.hofra.app.core.ui.Reveal;
import com.hofra.app.home.HomeActivity;
import com.hofra.app.report.ReportUploadWorker;

/** Launcher: welcome screen for visitors, or straight to the role's home when signed in. */
public class MainActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        HofraMessagingService.createChannel(this);

        View hero = findViewById(R.id.hero);
        View actions = findViewById(R.id.actions);
        findViewById(R.id.login_button).setOnClickListener(v ->
                Reveal.start(this, new Intent(this, LoginActivity.class), v));
        findViewById(R.id.sign_up_button).setOnClickListener(v ->
                Reveal.start(this, new Intent(this, SignUpActivity.class), v));

        if (Session.user() == null) {
            hero.post(() -> Reveal.show(hero));
            actions.setVisibility(View.VISIBLE);
            return;
        }
        actions.setVisibility(View.INVISIBLE);
        Session.load().addOnCompleteListener(this, t -> {
            if (t.isSuccessful()) {
                askNotificationPermission();
                registerPushToken();
                ReportUploadWorker.schedule(this); // send reports saved while offline
                startActivity(new Intent(this, HomeActivity.class));
                overridePendingTransition(0, 0);
                finish();
            } else {
                Session.signOut();
                Reveal.show(hero);
                actions.setVisibility(View.VISIBLE);
            }
        });
    }

    private void askNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33
                && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
        }
    }

    private void registerPushToken() {
        FirebaseMessaging.getInstance().getToken().addOnCompleteListener(task -> {
            if (task.isSuccessful()) HofraMessagingService.saveToken(task.getResult());
            else Log.w("HofraFCM", "Could not get FCM token", task.getException());
        });
    }
}
