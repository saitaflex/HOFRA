package com.hofra.app.auth;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;

import com.google.firebase.auth.PhoneAuthCredential;
import com.google.firebase.auth.PhoneAuthProvider;
import com.hofra.app.R;
import com.hofra.app.core.Validators;
import com.hofra.app.core.ui.BaseActivity;
import com.hofra.app.core.ui.Reveal;

/** User → "Reset password" via SMS verification (US-13). */
public class ResetPasswordActivity extends BaseActivity {

    public static final String EXTRA_PHONE = "extra_phone";

    private EditText phone, code, password, confirm;
    private Button sendButton, resetButton;
    private View codePanel, progress;
    private TextView status;

    private final AuthRepository repo = new AuthRepository();
    private String verificationId, e164;
    private PhoneAuthProvider.ForceResendingToken resendToken;
    private PhoneAuthCredential autoCredential;   // set when Android reads the SMS by itself

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_reset_password);
        phone = findViewById(R.id.phone_input);
        code = findViewById(R.id.code_input);
        password = findViewById(R.id.password_input);
        confirm = findViewById(R.id.confirm_input);
        sendButton = findViewById(R.id.send_code_button);
        resetButton = findViewById(R.id.reset_button);
        codePanel = findViewById(R.id.code_panel);
        progress = findViewById(R.id.progress);
        status = findViewById(R.id.status_text);

        String extraPhone = getIntent().getStringExtra(EXTRA_PHONE);
        if (extraPhone != null) {
            phone.setText(extraPhone);
        }

        sendButton.setOnClickListener(v -> sendCode());
        resetButton.setOnClickListener(v -> resetPassword());
        findViewById(R.id.to_login).setOnClickListener(v -> finish());
    }

    private boolean validatePhone() {
        e164 = Validators.toE164Tunisia(phone.getText().toString());
        if (e164 == null) {
            phone.setError(getString(R.string.err_phone));
            return false;
        }
        return true;
    }

    private void sendCode() {
        if (!validatePhone()) return;
        busy(true, R.string.auth_sending_code);
        repo.sendCode(this, e164, resendToken, new AuthRepository.CodeCallbacks() {
            @Override
            public void onCodeSent(String id, PhoneAuthProvider.ForceResendingToken t) {
                verificationId = id;
                resendToken = t;
                busy(false, R.string.auth_code_sent);
                sendButton.setText(R.string.auth_resend_code);
                Reveal.show(codePanel);
                code.requestFocus();
            }

            @Override
            public void onAutoVerified(PhoneAuthCredential c) {
                // Android read the SMS itself: keep it and let the user type the new password.
                autoCredential = c;
                busy(false, R.string.auth_phone_verified);
                Reveal.show(codePanel);
                password.requestFocus();
            }

            @Override
            public void onFailed(Exception e) {
                busy(false, R.string.auth_code_failed);
            }
        });
    }

    private void resetPassword() {
        String c = code.getText().toString().trim();
        boolean useAuto = autoCredential != null && c.isEmpty();
        if (!useAuto && (verificationId == null || !Validators.isValidSmsCode(c))) {
            code.setError(getString(R.string.err_code));
            return;
        }
        String p = password.getText().toString();
        if (!Validators.isStrongPassword(p)) {
            password.setError(getString(R.string.err_password));
            return;
        }
        if (!p.equals(confirm.getText().toString())) {
            confirm.setError(getString(R.string.err_confirm));
            return;
        }
        doReset(useAuto ? autoCredential : AuthRepository.credentialFromCode(verificationId, c), p);
    }

    private void doReset(PhoneAuthCredential credential, String p) {
        busy(true, R.string.auth_resetting);
        repo.resetPassword(credential, p).addOnCompleteListener(this, task -> {
            if (task.isSuccessful()) {
                toast(R.string.auth_reset_success);
                Intent intent = new Intent(this, LoginActivity.class);
                intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                startActivity(intent);
                finish();
            } else {
                Exception e = task.getException();
                boolean noAccount = e != null && AuthRepository.NO_ACCOUNT.equals(e.getMessage());
                busy(false, noAccount ? R.string.auth_reset_no_account : R.string.auth_wrong_code);
            }
        });
    }

    private void busy(boolean on, int message) {
        progress.setVisibility(on ? View.VISIBLE : View.GONE);
        sendButton.setEnabled(!on);
        resetButton.setEnabled(!on);
        status.setText(message);
    }
}
