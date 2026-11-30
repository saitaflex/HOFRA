package com.hofra.app.report;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.location.Location;
import android.net.ConnectivityManager;
import android.net.NetworkCapabilities;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;
import androidx.work.WorkInfo;
import androidx.work.WorkManager;

import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;
import com.google.android.gms.tasks.CancellationTokenSource;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.hofra.app.R;
import com.hofra.app.ai.PotholeDetector;
import com.hofra.app.ai.PotholeVerdict;

import java.io.File;
import java.io.IOException;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.UUID;

/** US-01 "Report a pothole": take a photo, GPS is added automatically, optional note, submit. */
public class ReportActivity extends AppCompatActivity {

    private static final float MAX_ACCURACY_METERS = 50f;
    private static final String STATE_PHOTO = "photoPath";
    private static final String STATE_TAKEN = "photoTaken";

    private ImageView preview;
    private TextView locationText;
    private EditText noteInput;
    private Button submitButton;
    private ProgressBar progress;
    private TextView aiText;

    private File photoFile;
    private boolean photoTaken;
    private Location location;
    private FusedLocationProviderClient fused;
    private CancellationTokenSource locationCancel;
    private PotholeVerdict verdict;            // on-device AI result for the current photo
    private final ExecutorService ai = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(() -> {
            android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND);
            r.run();
        }, "hofra-ai");
        return t;
    });

    private final ActivityResultLauncher<Uri> takePicture =
            registerForActivityResult(new ActivityResultContracts.TakePicture(), ok -> {
                if (ok && photoFile != null && photoFile.length() > 0) {
                    photoTaken = true;
                    verdict = null;
                    showPreview();
                    requestLocation();
                    runAiCheck();
                } else {
                    toast(R.string.report_photo_cancelled);
                }
                refreshSubmit();
            });

    private final ActivityResultLauncher<String[]> locationPermission =
            registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), res -> {
                if (hasLocationPermission()) {
                    requestLocation();
                } else {
                    locationText.setText(R.string.report_location_denied);
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_report);
        preview = findViewById(R.id.photo_preview);
        locationText = findViewById(R.id.location_text);
        noteInput = findViewById(R.id.note_input);
        submitButton = findViewById(R.id.submit_button);
        progress = findViewById(R.id.progress);
        aiText = findViewById(R.id.ai_text);
        com.hofra.app.core.ui.Reveal.enter(this, findViewById(R.id.report_root));
        fused = LocationServices.getFusedLocationProviderClient(this);
        PotholeDetector.warmUp(this);   // load the AI model while the user frames the photo

        findViewById(R.id.take_photo_button).setOnClickListener(v -> takePhoto());
        submitButton.setOnClickListener(v -> submit());

        // Android may destroy this screen while the camera app is open: restore the photo path.
        if (savedInstanceState != null) {
            String path = savedInstanceState.getString(STATE_PHOTO);
            if (path != null) photoFile = new File(path);
            photoTaken = savedInstanceState.getBoolean(STATE_TAKEN, false);
            if (photoTaken && photoFile != null && photoFile.exists()) {
                showPreview();
                requestLocation();
            } else {
                photoTaken = false;
            }
        }
        refreshSubmit();

        if (!hasLocationPermission()) {
            locationPermission.launch(new String[]{
                    Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION});
        }
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle out) {
        super.onSaveInstanceState(out);
        if (photoFile != null) out.putString(STATE_PHOTO, photoFile.getAbsolutePath());
        out.putBoolean(STATE_TAKEN, photoTaken);
    }

    @Override
    protected void onDestroy() {
        if (locationCancel != null) locationCancel.cancel();
        ai.shutdown();
        super.onDestroy();
    }

    /** US-12: runs the YOLOv8n pothole model on the phone while the GPS position is being found. */
    private void runAiCheck() {
        File f = photoFile;
        aiText.setText(R.string.ai_checking);
        ai.execute(() -> {
            try {
                PotholeVerdict v = PotholeDetector.get(this).analyse(f.getAbsolutePath());
                runOnUiThread(() -> {
                    if (f != photoFile) return;
                    verdict = v;
                    aiText.setText(v.isPothole()
                            ? getString(R.string.ai_pothole_found, Math.round(v.confidence * 100), v.severity().name())
                            : getString(R.string.ai_no_pothole));
                });
            } catch (Exception e) {
                runOnUiThread(() -> aiText.setText(R.string.ai_failed));
            }
        });
    }

    private void takePhoto() {
        try {
            File dir = new File(getFilesDir(), "photos");
            if (!dir.exists() && !dir.mkdirs()) throw new IOException("Cannot create photo folder");
            if (photoFile != null && !photoTaken) //noinspection ResultOfMethodCallIgnored
                photoFile.delete();
            photoFile = File.createTempFile("report_", ".jpg", dir);
            photoTaken = false;
            Uri uri = FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", photoFile);
            takePicture.launch(uri);
        } catch (IOException e) {
            toast(R.string.report_photo_error);
        }
    }

    private void showPreview() {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inSampleSize = 4;
        Bitmap bmp = BitmapFactory.decodeFile(photoFile.getAbsolutePath(), o);
        if (bmp != null) {
            preview.setImageBitmap(bmp);
            preview.setVisibility(View.VISIBLE);
        }
    }

    private boolean hasLocationPermission() {
        return ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED
                || ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
    }

    @SuppressLint("MissingPermission") // checked by hasLocationPermission()
    private void requestLocation() {
        if (!hasLocationPermission()) {
            locationText.setText(R.string.report_location_denied);
            return;
        }
        locationText.setText(R.string.report_location_searching);
        if (locationCancel != null) locationCancel.cancel();
        locationCancel = new CancellationTokenSource();
        fused.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, locationCancel.getToken())
                .addOnSuccessListener(this, loc -> {
                    if (loc == null) {
                        locationText.setText(R.string.report_location_unavailable);
                        return;
                    }
                    location = loc;
                    String text = getString(R.string.report_location_found,
                            String.format(Locale.US, "%.5f, %.5f", loc.getLatitude(), loc.getLongitude()),
                            Math.round(loc.getAccuracy()));
                    if (loc.getAccuracy() > MAX_ACCURACY_METERS) {
                        text += "\n" + getString(R.string.report_location_weak);
                    }
                    locationText.setText(text);
                    refreshSubmit();
                })
                .addOnFailureListener(this, e -> locationText.setText(R.string.report_location_unavailable));
    }

    private void refreshSubmit() {
        submitButton.setEnabled(photoTaken && location != null);
    }

    private void submit() {
        if (!photoTaken || location == null) return;
        if (verdict != null && !verdict.isPothole()) {
            new MaterialAlertDialogBuilder(this).setTitle(R.string.ai_no_pothole_title)
                    .setMessage(R.string.ai_no_pothole_message)
                    .setNegativeButton(R.string.ai_retake, (d, w) -> takePhoto())
                    .setPositiveButton(R.string.ai_send_anyway, (d, w) -> enqueue())
                    .show();
            return;
        }
        enqueue();
    }

    private void enqueue() {
        String uid = com.hofra.app.core.Session.uid();
        if (uid == null) { finish(); return; }
        ReportDraft draft = ReportDraft.create(photoFile.getAbsolutePath(),
                location.getLatitude(), location.getLongitude(), location.getAccuracy(),
                noteInput.getText().toString(), uid,
                verdict == null ? -1f : verdict.confidence,
                verdict == null || !verdict.isPothole() ? null : verdict.severity().name());
        try {
            new OfflineReportQueue(this).add(draft);
        } catch (IOException e) {
            toast(R.string.report_save_error);
            return;
        }
        UUID runId = ReportUploadWorker.schedule(this);
        if (isOnline()) {
            progress.setVisibility(View.VISIBLE);
            submitButton.setEnabled(false);
            toast(R.string.report_sending);
            observeUpload(runId);
        } else {
            toast(R.string.report_queued_offline);
            finish();
        }
        photoFile = null; // now owned by the queue
        photoTaken = false;
    }

    /** Follows only the upload run started by this submit (not older runs). */
    private void observeUpload(UUID runId) {
        WorkManager.getInstance(this).getWorkInfoByIdLiveData(runId).observe(this, info -> {
            if (info == null) return;
            if (info.getState() == WorkInfo.State.SUCCEEDED) {
                boolean joined = info.getOutputData().getBoolean(ReportUploadWorker.OUT_LAST_JOINED, false);
                progress.setVisibility(View.GONE);
                toast(joined ? R.string.report_sent_joined : R.string.report_sent_new);
                finish();
            } else if (info.getState() == WorkInfo.State.ENQUEUED && info.getRunAttemptCount() > 0) {
                // The send failed once; WorkManager will retry. The report stays saved on the phone.
                progress.setVisibility(View.GONE);
                toast(R.string.report_retry_later);
                finish();
            }
        });
    }

    private boolean isOnline() {
        ConnectivityManager cm = getSystemService(ConnectivityManager.class);
        if (cm == null) return false;
        NetworkCapabilities caps = cm.getNetworkCapabilities(cm.getActiveNetwork());
        return caps != null && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
    }

    private void toast(int res) {
        Toast.makeText(this, res, Toast.LENGTH_LONG).show();
    }
}
