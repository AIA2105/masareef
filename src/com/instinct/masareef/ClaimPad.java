package com.instinct.masareef;

import android.content.Context;
import android.graphics.Color;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * The amount field he already knows from إضافة مصروف, on its own: type a sum, or add several
 * with + and = and take the result. One pad, used by the receipt sheet, so a receipt is added
 * with the same gestures as any other amount in the app.
 */
class ClaimPad {

    private final StringBuilder expr = new StringBuilder();
    private final TextView display;
    private final TextView hint;
    private final LinearLayout box;
    private Runnable onChange = () -> { };

    ClaimPad(Context c) {
        this(c, null);
    }

    /** With a currency, the figure under the keypad says what it is counted in. */
    ClaimPad(Context c, String currency) {
        box = Ui.vertical(c);

        hint = Ui.text(c, "", 13, Ui.MUTED, false);
        hint.setGravity(android.view.Gravity.CENTER);
        hint.setMinHeight(Ui.dp(c, 20));
        box.addView(hint);

        display = Ui.text(c, "0", 30, Ui.TEXT, true);
        display.setTypeface(Ui.face(c, true));
        display.setGravity(android.view.Gravity.CENTER);
        box.addView(display, Rows.blockSmall(c));

        if (currency != null && currency.length() > 0) {
            TextView cur = Ui.text(c, currency, 12, Ui.MUTED, false);
            cur.setGravity(android.view.Gravity.CENTER);
            cur.setPadding(0, 0, 0, Ui.dp(c, 6));
            box.addView(cur);
        }

        String[][] rows = {
                {"7", "8", "9", "÷"},
                {"4", "5", "6", "×"},
                {"1", "2", "3", "-"},
                {"0", ".", "⌫", "+"},
        };
        for (String[] keys : rows) {
            LinearLayout row = Ui.horizontal(c);
            row.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
            for (final String k : keys) {
                Button b = new Button(c);
                b.setText(k);
                b.setTextSize(18);
                b.setAllCaps(false);
                boolean op = "+-×÷".contains(k) && k.length() == 1;
                b.setTextColor(op ? Ui.PRIMARY : Ui.TEXT);
                b.setBackground(Ui.round(op ? Ui.SOFT : Ui.CARD, 16, c));
                b.setPadding(0, Ui.dp(c, 4), 0, Ui.dp(c, 4));
                b.setOnClickListener(v -> key(k));
                LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, Ui.dp(c, 44), 1f);
                p.leftMargin = Ui.dp(c, 3);
                p.rightMargin = Ui.dp(c, 3);
                p.topMargin = Ui.dp(c, 4);
                row.addView(b, p);
            }
            box.addView(row);
        }
        Button eq = new Button(c);
        eq.setText("=");
        eq.setTextSize(17);
        eq.setAllCaps(false);
        eq.setTextColor(Color.WHITE);
        eq.setBackground(Ui.round(Ui.PRIMARY_FILL, 16, c));
        eq.setOnClickListener(v -> equals());
        LinearLayout.LayoutParams ep = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(c, 46));
        ep.topMargin = Ui.dp(c, 6);
        box.addView(eq, ep);
    }

    LinearLayout view() {
        return box;
    }

    void setOnChange(Runnable r) {
        onChange = r == null ? () -> { } : r;
    }

    /** The number the pad is showing: what a save would record. */
    double value() {
        double v = Calc.eval(expr.toString());
        return Double.isNaN(v) ? 0 : v;
    }

    boolean hasValue() {
        return expr.length() > 0 && !Double.isNaN(Calc.eval(expr.toString()));
    }

    /** Opens with a figure already in it, for correcting a receipt rather than adding one. */
    void set(String amount) {
        expr.setLength(0);
        if (amount != null) expr.append(amount);
        refresh();
    }

    private void key(String k) {
        if ("⌫".equals(k)) {
            if (expr.length() > 0) expr.deleteCharAt(expr.length() - 1);
        } else {
            expr.append(k);
        }
        refresh();
    }

    private void equals() {
        double v = Calc.eval(expr.toString());
        if (Double.isNaN(v)) {
            hint.setText("الصيغة مش مظبوطة");
            return;
        }
        expr.setLength(0);
        expr.append(trim(v));
        refresh();
    }

    private void refresh() {
        String raw = expr.toString();
        display.setText(raw.length() == 0 ? "0" : raw);
        double v = Calc.eval(raw);
        boolean hasOp = raw.replaceAll("[0-9.]", "").length() > 0;
        hint.setText(raw.length() == 0 || Double.isNaN(v) || !hasOp ? "" : "= " + trim(v));
        onChange.run();
    }

    static String trim(double v) {
        if (Math.abs(v - Math.rint(v)) < 0.000001) return String.valueOf((long) Math.rint(v));
        return String.format(java.util.Locale.US, "%.2f", v);
    }
}
