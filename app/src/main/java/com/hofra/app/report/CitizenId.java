package com.hofra.app.report;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.UUID;

/**
 * Temporary citizen identity until login (US-13, Soulaimen) is merged: one random id per install.
 * Replace {@link #get(Context)} with the logged-in user's id when authentication lands.
 */
public final class CitizenId {

    private static final String PREFS = "hofra_identity";
    private static final String KEY = "citizen_id";

    private CitizenId() { }

    public static synchronized String get(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String id = prefs.getString(KEY, null);
        if (id == null) {
            id = "local-" + UUID.randomUUID();
            prefs.edit().putString(KEY, id).apply();
        }
        return id;
    }
}
