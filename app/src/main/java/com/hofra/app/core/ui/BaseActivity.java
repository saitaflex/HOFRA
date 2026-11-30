package com.hofra.app.core.ui;

import android.content.Intent;
import android.view.View;
import android.widget.Toast;

import androidx.annotation.StringRes;
import androidx.appcompat.app.AppCompatActivity;

import com.hofra.app.MainActivity;
import com.hofra.app.core.Session;

/** Common behaviour: reveal entrance, short toasts, and "must be signed in" guard. */
public abstract class BaseActivity extends AppCompatActivity {

    @Override
    public void setContentView(int layoutResID) {
        super.setContentView(layoutResID);
        View root = findViewById(android.R.id.content);
        if (root instanceof android.view.ViewGroup && ((android.view.ViewGroup) root).getChildCount() > 0) {
            Reveal.enter(this, ((android.view.ViewGroup) root).getChildAt(0));
        }
    }

    /** Screens that need a signed-in user call this first in onCreate; returns false and closes otherwise. */
    protected boolean requireSession() {
        if (Session.user() == null || Session.profile() == null) {
            Intent i = new Intent(this, MainActivity.class);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(i);
            finish();
            return false;
        }
        return true;
    }

    protected void open(Class<?> screen, View origin) {
        Reveal.start(this, new Intent(this, screen), origin);
    }

    protected void toast(@StringRes int res) {
        Toast.makeText(this, res, Toast.LENGTH_LONG).show();
    }

    protected void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_LONG).show();
    }
}
