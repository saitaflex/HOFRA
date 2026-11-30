package com.hofra.app.core;

/** Firestore collection and field names, in one place (matches the class diagram). */
public final class Fs {
    private Fs() { }

    public static final String USERS = "users";
    public static final String TICKETS = "tickets";
    public static final String REPORTS = "reports";
    public static final String PHOTOS = "photos";
    public static final String SHARES = "shares";
    public static final String PAYMENTS = "payments";
    public static final String MESSAGES = "messages";          // sub-collection of tickets/{id}
    public static final String NOTIFICATIONS = "notifications";
    public static final String MODERATION = "moderationActions";

    // users
    public static final String NAME = "name";
    public static final String PHONE = "phone";
    public static final String ROLE = "role";
    public static final String OWNER_ID = "ownerId";
    public static final String SUSPENDED = "suspended";
    public static final String FCM_TOKEN = "fcmToken";
    public static final String CREATED_AT = "createdAt";

    // tickets
    public static final String STATUS = "status";
    public static final String LATITUDE = "latitude";
    public static final String LONGITUDE = "longitude";
    public static final String REPORTER_IDS = "reporterIds";
    public static final String REPORT_COUNT = "reportCount";
    public static final String COST = "cost";
    public static final String FUNDED = "fundedAmount";
    public static final String SEVERITY = "severity";
    public static final String WORKER_ID = "workerId";
    public static final String REJECT_REASON = "rejectReason";
    public static final String REPAIR_PHOTO_ID = "repairPhotoId";
    public static final String REPAIR_CONFIRMED = "repairConfirmed";
    public static final String FLAGGED = "flagged";
    public static final String FIRST_PHOTO_ID = "firstPhotoId";
    public static final String LAST_REPORT_AT = "lastReportAt";
    public static final String UPDATED_AT = "updatedAt";
}
