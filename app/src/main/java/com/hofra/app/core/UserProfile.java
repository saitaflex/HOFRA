package com.hofra.app.core;

import com.google.firebase.firestore.DocumentSnapshot;

/** users/{uid} */
public final class UserProfile {
    public final String uid;
    public final String name;
    public final String phone;
    public final Role role;
    public final String ownerId;   // for WORKER: the owner they work for
    public final boolean suspended;

    public UserProfile(String uid, String name, String phone, Role role, String ownerId, boolean suspended) {
        this.uid = uid;
        this.name = name;
        this.phone = phone;
        this.role = role;
        this.ownerId = ownerId;
        this.suspended = suspended;
    }

    public static UserProfile from(DocumentSnapshot d) {
        if (d == null || !d.exists()) return null;
        Boolean s = d.getBoolean(Fs.SUSPENDED);
        return new UserProfile(d.getId(), d.getString(Fs.NAME), d.getString(Fs.PHONE),
                Role.from(d.getString(Fs.ROLE)), d.getString(Fs.OWNER_ID), s != null && s);
    }
}
