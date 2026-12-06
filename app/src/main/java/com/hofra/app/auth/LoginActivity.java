package com.hofra.app.auth;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;

import com.hofra.app.MainActivity;
import com.hofra.app.R;
import com.hofra.app.core.Session;
import com.hofra.app.core.Validators;
import com.hofra.app.core.ui.BaseActivity;
import com.hofra.app.core.ui.Reveal;

/** User → "Log in" with phone + password (no SMS after the first time). */
public class LoginActivity extends BaseActivity {

    private EditText phone, password;
    private Button loginButton;
    private View progress;
    private TextView status;
    private final AuthRepository repo = new AuthRepository();

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_login);
        phone = findViewById(R.id.phone_input);
        password = findViewById(R.id.password_input);
        loginButton = findViewById(R.id.login_button);
        progress = findViewById(R.id.progress);
        status = findViewById(R.id.status_text);
        loginButton.setOnClickListener(v -> login());
        findViewById(R.id.to_sign_up).setOnClickListener(v -> {
            Reveal.start(this, new Intent(this, SignUpActivity.class), v);
            finish();
        });
        // Forgot password
        findViewById(R.id.forgot_password).setOnClickListener(v -> {
            Intent intent = new Intent(this, ResetPasswordActivity.class);
            String p = phone.getText().toString().trim();
            if (!p.isEmpty()) {
                intent.putExtra(ResetPasswordActivity.EXTRA_PHONE, p);
            }
            Reveal.start(this, intent, v);
        });
    }

    private void login() {
        String e164 = Validators.toE164Tunisia(phone.getText().toString());
        if (e164 == null) { phone.setError(getString(R.string.err_phone)); return; }
        String p = password.getText().toString();
        if (p.isEmpty()) { password.setError(getString(R.string.err_password)); return; }
        progress.setVisibility(View.VISIBLE);
        loginButton.setEnabled(false);
        repo.login(e164, p).onSuccessTask(u -> Session.load()).addOnCompleteListener(this, r -> {
            progress.setVisibility(View.GONE);
            loginButton.setEnabled(true);
            if (r.isSuccessful()) {
                Intent i = new Intent(this, MainActivity.class);
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                startActivity(i);
                finish();
            } else if (r.getException() instanceof SecurityException) {
                status.setText(R.string.auth_suspended);
            } else {
                // Same message for unknown phone and wrong password (no account enumeration).
                status.setText(R.string.auth_login_failed);
            }
        });
    }
}
