package com.hofra.app.auth;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.RadioGroup;
import android.widget.TextView;

import com.google.android.gms.tasks.Task;
import com.google.firebase.auth.FirebaseAuthUserCollisionException;
import com.google.firebase.auth.PhoneAuthCredential;
import com.google.firebase.auth.PhoneAuthProvider;
import com.hofra.app.MainActivity;
import com.hofra.app.R;
import com.hofra.app.core.Role;
import com.hofra.app.core.Session;
import com.hofra.app.core.Validators;
import com.hofra.app.core.ui.BaseActivity;
import com.hofra.app.core.ui.Reveal;

/** Visitor → "Create an account" «include» "Authenticate with SMS code" (US-13). */
public class SignUpActivity extends BaseActivity {

    private EditText name, phone, password, confirm, code;
    private RadioGroup roles;
    private Button sendButton, verifyButton;
    private View codePanel, progress;
    private TextView status;

    private final AuthRepository repo = new AuthRepository();
    private String verificationId, e164;
    private PhoneAuthProvider.ForceResendingToken resendToken;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_sign_up);
        name = findViewById(R.id.name_input);
        phone = findViewById(R.id.phone_input);
        password = findViewById(R.id.password_input);
        confirm = findViewById(R.id.confirm_input);
        code = findViewById(R.id.code_input);
        roles = findViewById(R.id.role_group);
        sendButton = findViewById(R.id.send_code_button);
        verifyButton = findViewById(R.id.verify_button);
        codePanel = findViewById(R.id.code_panel);
        progress = findViewById(R.id.progress);
        status = findViewById(R.id.status_text);

        sendButton.setOnClickListener(v -> sendCode());
        verifyButton.setOnClickListener(v -> verify());
        findViewById(R.id.to_login).setOnClickListener(v -> {
            Reveal.start(this, new Intent(this, LoginActivity.class), v);
            finish();
        });
    }

    private Role selectedRole() {
        int id = roles.getCheckedRadioButtonId();
        if (id == R.id.role_owner) return Role.OWNER;
        if (id == R.id.role_worker) return Role.WORKER;
        return Role.CITIZEN;
    }

    private boolean validateForm() {
        boolean ok = true;
        if (!Validators.isValidName(name.getText().toString())) { name.setError(getString(R.string.err_name)); ok = false; }
        e164 = Validators.toE164Tunisia(phone.getText().toString());
        if (e164 == null) { phone.setError(getString(R.string.err_phone)); ok = false; }
        String p = password.getText().toString();
        if (!Validators.isStrongPassword(p)) { password.setError(getString(R.string.err_password)); ok = false; }
        else if (!p.equals(confirm.getText().toString())) { confirm.setError(getString(R.string.err_confirm)); ok = false; }
        return ok;
    }

    private void sendCode() {
        if (!validateForm()) return;
        busy(true, R.string.auth_sending_code);
        repo.sendCode(this, e164, resendToken, new AuthRepository.CodeCallbacks() {
            @Override public void onCodeSent(String id, PhoneAuthProvider.ForceResendingToken t) {
                verificationId = id;
                resendToken = t;
                busy(false, R.string.auth_code_sent);
                sendButton.setText(R.string.auth_resend_code);
                Reveal.show(codePanel);
                code.requestFocus();
            }
            @Override public void onAutoVerified(PhoneAuthCredential c) { create(c); }
            @Override public void onFailed(Exception e) { busy(false, R.string.auth_code_failed); }
        });
    }

    private void verify() {
        String c = code.getText().toString().trim();
        if (verificationId == null || !Validators.isValidSmsCode(c)) { code.setError(getString(R.string.err_code)); return; }
        create(AuthRepository.credentialFromCode(verificationId, c));
    }

    private void create(PhoneAuthCredential credential) {
        busy(true, R.string.auth_creating);
        Task<?> t = repo.createAccount(credential, e164, name.getText().toString(),
                password.getText().toString(), selectedRole(), null);
        t.onSuccessTask(u -> Session.load()).addOnCompleteListener(this, r -> {
            if (r.isSuccessful()) {
                Intent i = new Intent(this, MainActivity.class);
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                startActivity(i);
                finish();
                return;
            }
            Exception e = r.getException();
            boolean exists = e instanceof FirebaseAuthUserCollisionException
                    || (e != null && "ACCOUNT_EXISTS".equals(e.getMessage()));
            if (exists) Session.signOut();
            busy(false, exists ? R.string.auth_account_exists : R.string.auth_wrong_code);
        });
    }

    private void busy(boolean on, int message) {
        progress.setVisibility(on ? View.VISIBLE : View.GONE);
        sendButton.setEnabled(!on);
        verifyButton.setEnabled(!on);
        status.setText(message);
    }
}
