package com.instinct.masareef;

import android.app.Activity;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * A strip along the bottom of the screen for five seconds: "deleted - undo".
 *
 * Deleting a movement changes a balance immediately, so the way back has to be as easy as the
 * way in. The trash still keeps the row for a month; this is the shortcut for the second
 * after he taps the wrong row.
 */
public final class Undo {

    private Undo() {}

    public static void show(final Activity a, String message, final Runnable undo) {
        if (a == null || a.isFinishing()) return;
        View rootView = a.findViewById(android.R.id.content);
        if (!(rootView instanceof FrameLayout)) return;
        final FrameLayout root = (FrameLayout) rootView;

        final LinearLayout bar = Ui.horizontal(a);
        bar.setBackground(Ui.round(0xFF1F2937, 16, a));
        bar.setPadding(Ui.dp(a, 16), Ui.dp(a, 8), Ui.dp(a, 8), Ui.dp(a, 8));
        bar.setGravity(Gravity.CENTER_VERTICAL);

        TextView text = Ui.text(a, message, 13, 0xFFFFFFFF, false);
        bar.addView(text, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView action = Ui.text(a, "تراجع", 13.5f, 0xFFBDB8FF, true);
        action.setGravity(Gravity.CENTER);
        action.setPadding(Ui.dp(a, 12), 0, Ui.dp(a, 12), 0);
        action.setMinWidth(Ui.dp(a, Ui.TOUCH));
        action.setMinHeight(Ui.dp(a, Ui.TOUCH));
        bar.addView(action);

        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.gravity = Gravity.BOTTOM;
        lp.setMargins(Ui.dp(a, 14), 0, Ui.dp(a, 14), Ui.dp(a, 18));
        root.addView(bar, lp);

        final Runnable dismiss = new Runnable() {
            @Override
            public void run() {
                if (bar.getParent() != null) root.removeView(bar);
            }
        };
        action.setOnClickListener(v -> {
            dismiss.run();
            undo.run();
        });
        bar.postDelayed(dismiss, 5000);
    }
}
