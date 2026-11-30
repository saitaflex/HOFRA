package com.hofra.app.core;

import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;

/** The signed-in user and their profile (role decides which screens they see). */
public final class Session {

    private static UserProfile current;

    private Session() { }

    public static FirebaseUser user() {
        return FirebaseAuth.getInstance().getCurrentUser();
    }

    public static String uid() {
        FirebaseUser u = user();
        return u == null ? null : u.getUid();
    }

    public static UserProfile profile() {
        return current;
    }

    /** Loads users/{uid}; fails when not signed in, profile missing, or the account is suspended. */
    public static Task<UserProfile> load() {
        String uid = uid();
        if (uid == null) return Tasks.forException(new IllegalStateException("Not signed in"));
        return FirebaseFirestore.getInstance().collection(Fs.USERS).document(uid).get()
                .continueWith(t -> {
                    UserProfile p = UserProfile.from(t.getResult());
                    if (p == null) throw new IllegalStateException("Profile missing");
                    if (p.suspended) {
                        signOut();
                        throw new SecurityException("Account suspended");
                    }
                    current = p;
                    return p;
                });
    }

    public static void signOut() {
        current = null;
        FirebaseAuth.getInstance().signOut();
    }
}
