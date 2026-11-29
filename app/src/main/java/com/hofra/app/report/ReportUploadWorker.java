package com.hofra.app.report;

import android.content.Context;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.work.Constraints;
import androidx.work.Data;
import androidx.work.ExistingWorkPolicy;
import androidx.work.NetworkType;
import androidx.work.OneTimeWorkRequest;
import androidx.work.WorkManager;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import com.google.firebase.firestore.FirebaseFirestore;

import java.util.UUID;

/** Sends every queued report as soon as the phone is online; retries later on failure. */
public class ReportUploadWorker extends Worker {

    public static final String UNIQUE_NAME = "hofra-report-upload";
    public static final String OUT_SENT = "sent";
    public static final String OUT_LAST_TICKET = "lastTicketId";
    public static final String OUT_LAST_JOINED = "lastJoined";
    private static final String TAG = "HofraUpload";

    public ReportUploadWorker(@NonNull Context context, @NonNull WorkerParameters params) {
        super(context, params);
    }

    /** Queues an upload run; returns its id so the screen can follow this exact run. */
    public static UUID schedule(Context context) {
        OneTimeWorkRequest request = new OneTimeWorkRequest.Builder(ReportUploadWorker.class)
                .setConstraints(new Constraints.Builder()
                        .setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build();
        WorkManager.getInstance(context)
                .enqueueUniqueWork(UNIQUE_NAME, ExistingWorkPolicy.APPEND_OR_REPLACE, request);
        return request.getId();
    }

    @NonNull
    @Override
    public Result doWork() {
        OfflineReportQueue queue = new OfflineReportQueue(getApplicationContext());
        ReportRepository repo = new ReportRepository(FirebaseFirestore.getInstance());
        int sent = 0;
        String lastTicket = null;
        boolean lastJoined = false;
        for (ReportDraft draft : queue.pending()) {
            try {
                ReportRepository.Result r = repo.submit(draft);
                queue.remove(draft);
                sent++;
                lastTicket = r.ticketId;
                lastJoined = r.joinedExistingTicket;
                Log.d(TAG, "Report " + r.reportId + (r.joinedExistingTicket ? " joined " : " created ")
                        + "ticket " + r.ticketId);
            } catch (IllegalArgumentException e) {
                Log.w(TAG, "Invalid draft dropped: " + draft.id, e);
                queue.remove(draft);
            } catch (Exception e) {
                Log.w(TAG, "Upload failed, will retry: " + draft.id, e);
                return Result.retry();
            }
        }
        return Result.success(new Data.Builder()
                .putInt(OUT_SENT, sent)
                .putString(OUT_LAST_TICKET, lastTicket)
                .putBoolean(OUT_LAST_JOINED, lastJoined)
                .build());
    }
}
