package com.hofra.app.auth;

import android.app.Activity;

import androidx.annotation.NonNull;

import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.FirebaseException;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.EmailAuthProvider;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.PhoneAuthCredential;
import com.google.firebase.auth.PhoneAuthOptions;
import com.google.firebase.auth.PhoneAuthProvider;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.hofra.app.core.Fs;
import com.hofra.app.core.Role;
import com.hofra.app.core.Validators;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * US-13: "Create an account" «include» "Authenticate with SMS code" (once), then "Log in" with phone + password.
 * The phone is verified with Firebase Phone Auth, then an email/password credential (phone-based id) is
 * linked to the same account so later logins need no SMS.
 */
public final class AuthRepository {

    public interface CodeCallbacks {
        void onCodeSent(String verificationId, PhoneAuthProvider.ForceResendingToken token);
        void onAutoVerified(PhoneAuthCredential credential);
        void onFailed(Exception e);
    }

    private final FirebaseAuth auth = FirebaseAuth.getInstance();
    private final FirebaseFirestore db = FirebaseFirestore.getInstance();

    public void sendCode(Activity activity, String e164, PhoneAuthProvider.ForceResendingToken resend,
                         CodeCallbacks cb) {
        PhoneAuthOptions.Builder b = PhoneAuthOptions.newBuilder(auth)
                .setPhoneNumber(e164)
                .setTimeout(60L, TimeUnit.SECONDS)
                .setActivity(activity)
                .setCallbacks(new PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
                    @Override public void onVerificationCompleted(@NonNull PhoneAuthCredential c) { cb.onAutoVerified(c); }
                    @Override public void onVerificationFailed(@NonNull FirebaseException e) { cb.onFailed(e); }
                    @Override public void onCodeSent(@NonNull String id, @NonNull PhoneAuthProvider.ForceResendingToken t) {
                        cb.onCodeSent(id, t);
                    }
                });
        if (resend != null) b.setForceResendingToken(resend);
        PhoneAuthProvider.verifyPhoneNumber(b.build());
    }

    public static PhoneAuthCredential credentialFromCode(String verificationId, String code) {
        return PhoneAuthProvider.getCredential(verificationId, code);
    }

    /** Signs in with the verified phone, links the password, and creates users/{uid}. */
    public Task<FirebaseUser> createAccount(PhoneAuthCredential phoneCredential, String e164, String name,
                                            String password, Role role, String ownerIdForWorker) {
        if (!role.selfAssignable()) return Tasks.forException(new SecurityException("Role not allowed"));
        AuthCredential passwordCredential =
                EmailAuthProvider.getCredential(Validators.loginIdForPhone(e164), password);
        return auth.signInWithCredential(phoneCredential)
                .onSuccessTask(r -> {
                    FirebaseUser u = r.getUser();
                    if (u == null) throw new IllegalStateException("No user");
                    if (hasPassword(u)) throw new IllegalStateException("ACCOUNT_EXISTS");
                    return u.linkWithCredential(passwordCredential);
                })
                .onSuccessTask(r -> {
                    FirebaseUser u = r.getUser();
                    Map<String, Object> profile = new HashMap<>();
                    profile.put(Fs.NAME, Validators.cleanText(name, 60));
                    profile.put(Fs.PHONE, e164);
                    profile.put(Fs.ROLE, role.name());
                    if (role == Role.WORKER && ownerIdForWorker != null) profile.put(Fs.OWNER_ID, ownerIdForWorker);
                    profile.put(Fs.SUSPENDED, false);
                    profile.put(Fs.CREATED_AT, FieldValue.serverTimestamp());
                    return db.collection(Fs.USERS).document(u.getUid()).set(profile).continueWith(t -> u);
                });
    }

    public Task<FirebaseUser> login(String e164, String password) {
        return auth.signInWithEmailAndPassword(Validators.loginIdForPhone(e164), password)
                .continueWith(t -> t.getResult().getUser());
    }

    /** Password reset reuses the SMS check: verify the phone again, then set a new password. */
    public Task<Void> resetPassword(PhoneAuthCredential phoneCredential, String newPassword) {
        return auth.signInWithCredential(phoneCredential)
                .continueWithTask(t -> {
                    if (!t.isSuccessful()) throw t.getException();   // wrong or expired code
                    FirebaseUser u = t.getResult().getUser();
                    if (u == null) throw new IllegalStateException("No user");
                    if (!hasPassword(u)) {
                        // Unknown number: the SMS sign-in just created an empty account. Remove it.
                        return u.delete().continueWithTask(d -> {
                            auth.signOut();
                            return Tasks.forException(new IllegalStateException(NO_ACCOUNT));
                        });
                    }
                    return u.updatePassword(newPassword);
                })
                .addOnCompleteListener(t -> auth.signOut());   // log in again with the new password
    }

    public static final String NO_ACCOUNT = "NO_ACCOUNT";

    private static boolean hasPassword(FirebaseUser u) {
        for (com.google.firebase.auth.UserInfo info : u.getProviderData()) {
            if (EmailAuthProvider.PROVIDER_ID.equals(info.getProviderId())) return true;
        }
        return false;
    }
}
