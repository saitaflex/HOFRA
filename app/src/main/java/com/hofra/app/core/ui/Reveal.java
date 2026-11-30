package com.hofra.app.core.ui;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.app.Activity;
import android.content.Intent;
import android.view.View;
import android.view.ViewAnimationUtils;
import android.view.ViewTreeObserver;
import android.view.animation.PathInterpolator;

/**
 * "Clip-path reveal" design: each new screen opens as a circle that grows from the point the user
 * tapped (Android's circular reveal = CSS clip-path: circle()). Respects "remove animations".
 */
public final class Reveal {

    public static final String EXTRA_X = "reveal_x";
    public static final String EXTRA_Y = "reveal_y";
    private static final long DURATION_MS = 520;
    private static final PathInterpolator EASE = new PathInterpolator(0.65f, 0f, 0.35f, 1f);

    private Reveal() { }

    /** Starts {@code intent} so that the next screen reveals from the centre of {@code origin}. */
    public static void start(Activity from, Intent intent, View origin) {
        if (origin != null) {
            int[] loc = new int[2];
            origin.getLocationInWindow(loc);
            intent.putExtra(EXTRA_X, loc[0] + origin.getWidth() / 2);
            intent.putExtra(EXTRA_Y, loc[1] + origin.getHeight() / 2);
        }
        from.startActivity(intent);
        from.overridePendingTransition(0, 0);
    }

    /** Call in onCreate after setContentView: reveals {@code root} from the tap point (or the centre). */
    public static void enter(Activity activity, View root) {
        if (!animationsEnabled(activity)) return;
        root.setVisibility(View.INVISIBLE);
        root.getViewTreeObserver().addOnGlobalLayoutListener(new ViewTreeObserver.OnGlobalLayoutListener() {
            @Override
            public void onGlobalLayout() {
                root.getViewTreeObserver().removeOnGlobalLayoutListener(this);
                int cx = activity.getIntent().getIntExtra(EXTRA_X, root.getWidth() / 2);
                int cy = activity.getIntent().getIntExtra(EXTRA_Y, root.getHeight() / 2);
                circle(root, cx, cy, true, null);
            }
        });
    }

    /** Reveals any view (a card, a result panel) from its centre. */
    public static void show(View v) {
        v.setVisibility(View.VISIBLE);
        if (!v.isAttachedToWindow() || !animationsEnabled(v.getContext())) return;
        circle(v, v.getWidth() / 2, v.getHeight() / 2, true, null);
    }

    private static void circle(View v, int cx, int cy, boolean open, Runnable end) {
        float radius = (float) Math.hypot(Math.max(cx, v.getWidth() - cx), Math.max(cy, v.getHeight() - cy));
        Animator a = ViewAnimationUtils.createCircularReveal(v, cx, cy, open ? 0 : radius, open ? radius : 0);
        a.setDuration(DURATION_MS);
        a.setInterpolator(EASE);
        v.setVisibility(View.VISIBLE);
        if (end != null) a.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator animation) { end.run(); }
        });
        a.start();
    }

    private static boolean animationsEnabled(android.content.Context c) {
        try {
            return android.provider.Settings.Global.getFloat(c.getContentResolver(),
                    android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) != 0f;
        } catch (Exception e) {
            return true;
        }
    }
}
