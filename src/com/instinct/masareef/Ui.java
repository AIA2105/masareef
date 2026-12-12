package com.instinct.masareef;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Design tokens and the shared building blocks of every screen. */
public final class Ui {

    // palette: blue is the only accent; green and red are reserved for numbers and balances.
    // These are set by applyTheme() before a screen is built, so no colour is baked into a view
    // and the same screen can be drawn light or dark with the same meanings.
    public static int BG, CARD, PRIMARY, PRIMARY_DARK, ACCENT, SOFT, TEXT, MUTED, FAINT, RED,
            RED_SOFT, GREEN, GREEN_SOFT, AMBER, SLATE, SEG, LINE, OUTLINE, STATE_LAYER;
    /**
     * The summary block's own ink. The block is the accent's quiet surface (SOFT), not the solid
     * fill, so everything drawn on it is named here instead of being written as a literal on one
     * screen: red holds on the quiet surface and would disappear on the fill, which is why the
     * fill is left to actions alone.
     */
    public static int ON_SOFT, ON_SOFT_MID, ON_SOFT_DIM, ON_SOFT_FAINT, ON_SOFT_BAR,
            ON_SOFT_TRACK, ON_SOFT_BAR_INK, ON_SOFT_BAR_INK_PALE, ON_SOFT_RULE;
    /**
     * PRIMARY is the accent used as ink on a card; PRIMARY_FILL is the same accent used as a
     * filled surface that white text sits on. In the dark palette the ink has to lift to stay
     * readable, while the fill stays saturated so white on it does not turn into a smudge.
     */
    public static int PRIMARY_FILL = 0xFF4F46E5;
    public static int ON_PRIMARY = 0xFFFFFFFF;

    private static boolean dark = false;

    /**
     * The app's own face: Noto Kufi Arabic, the font the design was drawn in, bundled in assets
     * under the SIL Open Font License 1.1 (OFL.txt sits beside it). Two weights only, mapped the
     * way the design uses them: regular for text, bold for titles and every figure. It has no
     * Latin letters, no parentheses and no middle dot; those characters fall back to the system
     * font, which is what the design shows too. Digits are covered in both forms.
     */
    private static Typeface FACE_REG, FACE_BOLD;

    public static Typeface face(Context c, boolean bold) {
        if (FACE_REG == null) {
            try {
                FACE_REG = Typeface.createFromAsset(c.getAssets(),
                        "fonts/NotoKufiArabic-Regular.ttf");
                FACE_BOLD = Typeface.createFromAsset(c.getAssets(),
                        "fonts/NotoKufiArabic-Bold.ttf");
            } catch (RuntimeException e) {
                FACE_REG = Typeface.DEFAULT;
                FACE_BOLD = Typeface.DEFAULT_BOLD;
            }
        }
        return bold ? FACE_BOLD : FACE_REG;
    }

    static {
        applyTheme(false);
    }

    public static boolean isDark() {
        return dark;
    }

    /**
     * The dark palette keeps every rule: green still means money owed to him or a surplus, red
     * still means money that must go out, blue is still the only accent, and a zero is still
     * neutral. The hues move lighter so they carry on a dark surface, and the card sits one step
     * above the page so it never merges into the background.
     */
    public static void applyTheme(boolean darkMode) {
        dark = darkMode;
        if (darkMode) {
            BG = 0xFF0F1218;          // the page: near-black, a touch of blue
            CARD = 0xFF1E242E;        // the card: clearly above the page, not white
            TEXT = 0xFFECEDF2;
            MUTED = 0xFF9AA3B2;
            FAINT = 0xFF8891A2;
            LINE = 0xFF2A3140;        // a hairline that is visible on the card
            SEG = 0xFF2A3342;
            SOFT = 0xFF2B3163;        // indigo-tinted container, the accent's quiet form
            PRIMARY = 0xFF9BA1FB;
            PRIMARY_FILL = 0xFF4F46E5;
            ON_PRIMARY = 0xFFFFFFFF;   // white stays white: the fill under it did not lift
            PRIMARY_DARK = 0xFF6F70E8;
            ACCENT = 0xFF8B8CF8;
            RED = 0xFFFF7A7A;
            RED_SOFT = 0xFF3A1F22;
            GREEN = 0xFF3FD9A0;
            GREEN_SOFT = 0xFF123027;
            AMBER = 0xFFF0B94A;       // a bill part paid: still owed, but no longer untouched
            SLATE = 0xFF8A93A5;
            OUTLINE = 0xFF6B7280;
            STATE_LAYER = 0x24FFFFFF;  // a press is lighter here, not darker
            ON_SOFT = 0xFFFFFFFF;      // the figure the block exists for
            ON_SOFT_MID = 0xFFDCDAFF;  // its label and its caption
            ON_SOFT_DIM = 0xFFC9C6F5;  // a second figure beside a bar
            ON_SOFT_FAINT = 0xFFA9A4E0; // the closed block: present, not asking
            ON_SOFT_BAR = 0xFFFFFFFF;
            ON_SOFT_TRACK = 0x59FFFFFF;
            ON_SOFT_BAR_INK = 0xFF8B8CF8;
            ON_SOFT_BAR_INK_PALE = 0xFFDCDAFF;
            ON_SOFT_RULE = 0x2EFFFFFF;
        } else {
            BG = 0xFFF4F5F9;
            CARD = 0xFFFFFFFF;
            TEXT = 0xFF0F172A;
            MUTED = 0xFF5A6678;   // darker than it was: on the segment track the old grey read 3.9:1
            FAINT = 0xFF77808F;
            LINE = 0xFFE7E9F0;
            SEG = 0xFFE7E9F0;
            SOFT = 0xFFEEF0FF;
            PRIMARY = 0xFF4F46E5;
            PRIMARY_FILL = 0xFF4F46E5;
            ON_PRIMARY = 0xFFFFFFFF;
            PRIMARY_DARK = 0xFF3F38C9;
            ACCENT = 0xFF4F46E5;
            RED = 0xFFC81E1E;     // 5.0:1 on its own soft container, where the old red read 4.2
            RED_SOFT = 0xFFFDECEC;
            GREEN = 0xFF047857;   // 4.9:1 on its own soft container, where the old green read 3.4
            GREEN_SOFT = 0xFFE7F6EF;
            AMBER = 0xFFA16207;   // 4.9:1 on white, the same weight as the red and the green
            SLATE = 0xFF334155;
            OUTLINE = 0xFF79747E;
            STATE_LAYER = 0x1F000000;
            ON_SOFT = 0xFF0F172A;      // on the pale lavender the ink has to be dark
            ON_SOFT_MID = 0xFF5A6678;
            ON_SOFT_DIM = 0xFF334155;
            ON_SOFT_FAINT = 0xFF77808F;
            ON_SOFT_BAR = 0xFF4F46E5;
            ON_SOFT_TRACK = 0x1F0F172A;
            ON_SOFT_BAR_INK = 0xFFFFFFFF;
            ON_SOFT_BAR_INK_PALE = 0xFF4F46E5;
            ON_SOFT_RULE = 0x1A0F172A;
        }
    }

    // ---- Material 3 roles, mapped onto the palette above. PRIMARY is colorPrimary, SOFT is
    // secondaryContainer, CARD is surface, BG is surfaceContainerLowest, TEXT/MUTED are
    // onSurface/onSurfaceVariant, LINE is outlineVariant. Dynamic colour (Material You) is
    // deliberately NOT adopted: the accent has to stay blue on every phone.
    public static final int RADIUS_CARD = 16;
    // ---- the card system: one set of numbers for every card in the app
    public static final int PAD_H = 16;          // inside a card, left and right
    public static final int PAD_V = 14;          // inside a card, top and bottom
    public static final int GAP = 12;            // between two cards
    public static final int GAP_SMALL = 10;      // inside a card, between its own lines
    public static final int GAP_TITLE = 8;       // between a section title and its card
    public static final float T_PAGE_TITLE = 24; // the page title: the biggest thing on screen
    public static final float T_SECTION = 17;
    public static final float T_ROW = 15;
    public static final float T_ROW_2 = 12.5f;
    public static final float T_ROW_3 = 11.5f;
    public static final float T_MAIN_FIGURE = 28;
    public static final int MAIN_CARD_MIN_H = 96;              // the app's secondary card
    public static final int RADIUS_LARGE = 16;             // M3 large card / hero block
    public static final int RADIUS_FULL = 20;              // M3 filled button, segmented button
    public static final int FIELD_RADIUS = 4;              // M3 outlined text field

    private Ui() {}

    public static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    public static GradientDrawable round(int color, float radiusDp, Context c) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(c, radiusDp));
        return g;
    }

    public static GradientDrawable roundStroke(int color, int strokeColor, float radiusDp, Context c) {
        GradientDrawable g = round(color, radiusDp, c);
        g.setStroke(dp(c, 1), strokeColor);
        return g;
    }

    public static TextView text(Context c, String s, float sizeSp, int color, boolean bold) {
        TextView t = textRaw(c, s, sizeSp, color, bold);
        // a bare number keeps its own direction inside an RTL screen
        if (s != null && s.matches("^[-+]?[0-9][0-9,. ]*$")) ltr(t);
        return t;
    }

    private static TextView textRaw(Context c, String s, float sizeSp, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sizeSp);
        t.setTextColor(color);
        t.setTypeface(face(c, bold));
        t.setLineSpacing(dp(c, 3), 1f);
        return t;
    }

    public static TextView title(Context c, String s) {
        return text(c, s, 18, TEXT, true);
    }

    public static TextView body(Context c, String s) {
        return text(c, s, 15, TEXT, false);
    }

    /** A chip's two states: the accent's quiet surface when chosen, the quiet segment when not. */
    public static void chipInk(TextView chip, boolean on) {
        chip.setTextColor(on ? PRIMARY : MUTED);
        chip.setBackground(round(on ? SOFT : SEG, 999, chip.getContext()));
    }

    public static TextView muted(Context c, String s) {
        return text(c, s, T_SMALL, MUTED, false);
    }

    public static TextView muted(Context c, String s, float sizeSp) {
        return text(c, s, sizeSp, MUTED, false);
    }

    public static TextView money(Context c, double v, float sizeSp, int color) {
        TextView t = text(c, Util.num(v), sizeSp, color, true);
        t.setTypeface(face(c, true));
        ltr(t);
        return t;
    }

    /** Numbers read left-to-right even inside an RTL screen, so a minus stays on the left. */
    /**
     * Material 3 state layer: while a card, row or button is held, a 12% onSurface overlay is
     * drawn over its own surface and clipped to its own shape. It is the same feedback the app
     * always had (the colour deepens) done the M3 way: no shadow, no lift, no movement.
     */
    public static void press(final View v) {
        if (v == null) return;
        android.graphics.drawable.Drawable bg = v.getBackground();
        if (bg instanceof android.graphics.drawable.RippleDrawable) return;
        if (bg == null) {
            // a borderless row has nothing to tint, so the state layer is its whole background
            v.setBackground(new android.graphics.drawable.RippleDrawable(
                    android.content.res.ColorStateList.valueOf(STATE_LAYER), null,
                    new android.graphics.drawable.ColorDrawable(0xFFFFFFFF)));
            return;
        }
        // the mask is a copy of the component's own shape, so the layer cannot spill past a corner
        android.graphics.drawable.Drawable mask = bg.getConstantState() != null
                ? bg.getConstantState().newDrawable() : null;
        v.setBackground(new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(STATE_LAYER), bg, mask));
    }

    /** Keeps a figure on one line: shrink it rather than wrap or clip. */
    public static float fitSize(String value, float big, float small) {
        int n = value == null ? 0 : value.length();
        if (n <= 7) return big;
        if (n <= 9) return big - 4;
        if (n <= 11) return small;
        return small - 2;
    }

    /** A rounded rect with only its top corners rounded: the M3 bottom sheet panel. */
    public static GradientDrawable roundTop(int color, float radiusDp, Context c) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        float r = dp(c, radiusDp);
        g.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
        return g;
    }

    public interface SheetPick {
        void onPick(int index);
    }

    /** M3 modal bottom sheet: 28dp top corners, a drag handle, then one 56dp row per action. */
    public static void sheet(final Context c, String title, String[] items, final SheetPick cb) {
        final android.app.Dialog d = new android.app.Dialog(c);
        d.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
        LinearLayout panel = vertical(c);
        panel.setBackground(roundTop(CARD, 28, c));
        panel.setPadding(dp(c, 8), 0, dp(c, 8), dp(c, 16));

        View handle = new View(c);
        handle.setBackground(round(0xFFC9C7D2, 999, c));
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(dp(c, 32), dp(c, 4));
        hp.gravity = Gravity.CENTER_HORIZONTAL;
        hp.topMargin = dp(c, 10);
        panel.addView(handle, hp);

        if (title != null) {
            LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            tp.leftMargin = dp(c, 16);
            tp.rightMargin = dp(c, 16);
            tp.topMargin = dp(c, 16);
            tp.bottomMargin = dp(c, 4);
            panel.addView(text(c, title, 16, TEXT, true), tp);
        }
        for (int i = 0; i < items.length; i++) {
            final int idx = i;
            LinearLayout row = horizontal(c);
            row.setMinimumHeight(dp(c, 56));
            row.setPadding(dp(c, 16), dp(c, 14), dp(c, 16), dp(c, 14));
            row.addView(text(c, items[i], 15, TEXT, false),
                    new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            row.setOnClickListener(v -> {
                d.dismiss();
                if (cb != null) cb.onPick(idx);
            });
            press(row);
            panel.addView(row);
        }
        d.setContentView(panel);
        android.view.Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            w.setGravity(Gravity.BOTTOM);
        }
        d.show();
    }

    public static TextView ltr(TextView t) {
        t.setTextDirection(View.TEXT_DIRECTION_LTR);
        t.setGravity(t.getGravity());
        return t;
    }

    public static LinearLayout vertical(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        return l;
    }

    public static LinearLayout horizontal(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        l.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        return l;
    }

    public static LinearLayout card(Context c) {
        LinearLayout l = vertical(c);
        l.setBackground(round(CARD, RADIUS_CARD, c));
        l.setPadding(dp(c, PAD_H), dp(c, PAD_V), dp(c, PAD_H), dp(c, PAD_V));
        // M3 filled card: no shadow. The surface sits on the container colour instead.
        l.setElevation(0);
        return l;
    }

    /** A fixed gap for horizontal rows, so every row has the same rhythm. */
    public static View spacer(Context c, int widthDp) {
        View v = new View(c);
        v.setLayoutParams(new LinearLayout.LayoutParams(dp(c, widthDp), 1));
        return v;
    }

    public static View gap(Context c, int dp) {
        View v = new View(c);
        v.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(c, dp)));
        return v;
    }

    public static View line(Context c) {
        View v = new View(c);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(c, 1)));
        p.topMargin = dp(c, 8);
        p.bottomMargin = dp(c, 8);
        v.setLayoutParams(p);
        v.setBackgroundColor(LINE);
        return v;
    }

    public static Button button(Context c, String label, View.OnClickListener l) {
        Button b = new Button(c);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextSize(14);                 // M3 labelLarge
        b.setTextColor(Color.WHITE);
        b.setBackground(round(PRIMARY_FILL, RADIUS_FULL, c));
        b.setPadding(dp(c, 16), dp(c, 12), dp(c, 16), dp(c, 12));
        b.setMinHeight(dp(c, 48));
        b.setOnClickListener(l);
        press(b);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.topMargin = dp(c, 10);
        b.setLayoutParams(p);
        return b;
    }

    public static Button ghostButton(Context c, String label, View.OnClickListener l) {
        Button b = button(c, label, l);
        b.setTextColor(TEXT);
        b.setBackground(round(CARD, RADIUS_FULL, c));
        return b;
    }

    public static Button softButton(Context c, String label, View.OnClickListener l) {
        Button b = button(c, label, l);
        b.setTextColor(PRIMARY);
        b.setBackground(round(SOFT, RADIUS_FULL, c));
        return b;
    }

    /** Rounded square with a line icon inside. */
    /** The type scale: six steps, and nothing between them. */
    public static final float T_CAPTION = 11f;
    public static final float T_SMALL = 12.5f;
    public static final float T_BODY = 13.5f;
    public static final float T_TITLE = 15f;
    public static final float T_FIGURE = 20f;
    public static final float T_HERO = 34f;

    /** The spacing scale: 4-based. */
    public static final int S1 = 4;
    public static final int S2 = 8;
    public static final int S3 = 12;
    public static final int S4 = 16;
    public static final int S5 = 24;

    /** Minimum touch target, whatever the visual size of the control is. */
    public static final int TOUCH = 48;

    /** How many lines a figure may take: at a large system font one line would clip it. */
    public static int linesFor(Context c) {
        return c.getResources().getConfiguration().fontScale >= 1.3f ? 2 : 1;
    }

    /**
     * An icon control. The tile stays 36dp so nothing looks different, but it sits inside a
     * 48dp touch area, which is the smallest a finger can reliably hit.
     */
    public static FrameLayout iconButton(Context c, int glyph, int tint, int bg, View.OnClickListener l) {
        FrameLayout outer = new FrameLayout(c);
        FrameLayout tile = new FrameLayout(c);
        tile.setBackground(round(bg, 14, c));
        IconView icon = new IconView(c, glyph, tint, 20);
        FrameLayout.LayoutParams ip = new FrameLayout.LayoutParams(dp(c, 20), dp(c, 20));
        ip.gravity = Gravity.CENTER;
        tile.addView(icon, ip);
        FrameLayout.LayoutParams tp = new FrameLayout.LayoutParams(dp(c, 36), dp(c, 36));
        tp.gravity = Gravity.CENTER;
        outer.addView(tile, tp);
        outer.setMinimumWidth(dp(c, TOUCH));
        outer.setMinimumHeight(dp(c, TOUCH));
        if (l != null) {
            // both take the tap: the tile for the visual press, the padding around it too
            tile.setOnClickListener(l);
            outer.setOnClickListener(l);
            press(tile);
        }
        return outer;
    }

    public static TextView badge(Context c, String s) {
        TextView t = text(c, s, 11, 0xFFFFFFFF, true);
        t.setBackground(round(SLATE, 999, c));
        t.setPadding(dp(c, 7), dp(c, 2), dp(c, 7), dp(c, 2));
        t.setGravity(Gravity.CENTER);
        return t;
    }

    public static TextView pill(Context c, String s, int bg, int fg) {
        TextView t = text(c, s, 11, fg, true);
        t.setBackground(round(bg, 999, c));
        t.setPadding(dp(c, 9), dp(c, 4), dp(c, 9), dp(c, 4));
        return t;
    }

    public static LinearLayout.LayoutParams wide(Context c) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.topMargin = dp(c, 10);
        return p;
    }

    /** Blue headline block: one big number, a label, and an optional caption underneath. */
    /**
     * The one card a screen exists for: full blue, white text, a 34sp figure and one detail line
     * under it. There is exactly one of these per screen, and it carries the number the eye
     * should land on first.
     */
    public static LinearLayout hero(Context c, String label, String value, String detail) {
        LinearLayout box = vertical(c);
        box.setBackground(round(SOFT, RADIUS_LARGE, c));
        box.setPadding(dp(c, 20), dp(c, 18), dp(c, 20), dp(c, 18));
        box.addView(text(c, label, 12.5f, ON_SOFT_MID, false));
        LinearLayout row = horizontal(c);
        String shown = value == null ? "" : value;
        TextView v = text(c, shown, fitSize(shown, 34, 24), ON_SOFT, true);
        v.setTypeface(face(c, true));
        v.setMaxLines(1);
        ltr(v);
        row.addView(v);
        TextView cur = text(c, " " + Db.get(c).currency(), 13, ON_SOFT_MID, false);
        cur.setPadding(0, dp(c, 8), 0, 0);
        row.addView(cur);
        box.addView(row);
        if (detail != null && detail.length() > 0) {
            TextView d = text(c, detail, 11, ON_SOFT_MID, false);
            d.setMaxLines(2);
            d.setPadding(0, dp(c, 6), 0, 0);
            box.addView(d);
        }
        return box;
    }

    /**
     * A white secondary card: a small label above, one 24sp figure, an optional line under it.
     * The caller places it, so it works full width or inside a row of two.
     */
    public static LinearLayout figureCard(Context c, String label, String value, int color,
                                          String sub) {
        LinearLayout box = card(c);
        box.addView(text(c, label, 12.5f, MUTED, false));
        String shown = value == null ? "" : value;
        TextView v = text(c, shown, fitSize(shown, 24, 19), color, true);
        v.setTypeface(face(c, true));
        v.setPadding(0, dp(c, 4), 0, 0);
        v.setMaxLines(1);
        ltr(v);
        box.addView(v);
        if (sub != null && sub.length() > 0) {
            TextView s = text(c, sub, 11, FAINT, false);
            s.setMaxLines(2);
            s.setPadding(0, dp(c, 3), 0, 0);
            box.addView(s);
        }
        return box;
    }

    /** White card with a small label and one number. */
    public static LinearLayout statCard(Context c, String label, String value, int color, String sub) {
        LinearLayout box = card(c);
        box.addView(text(c, label, 12.5f, MUTED, false));
        TextView v = text(c, value, T_MAIN_FIGURE, color, true);
        v.setTypeface(face(c, true));
        v.setPadding(0, dp(c, 4), 0, 0);
        ltr(v);
        box.addView(v);
        if (sub != null && sub.length() > 0) {
            box.addView(text(c, sub, 10.5f, FAINT, false));
        }
        box.setMinimumHeight(dp(c, MAIN_CARD_MIN_H));
        // WRAP_CONTENT, never MATCH_PARENT: inside a wrap_content row a MATCH_PARENT child is
        // re-measured to the height the row has not worked out yet, which comes out as zero and
        // leaves an empty band on a real phone (the browser renders it happily either way).
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        box.setLayoutParams(p);
        return box;
    }

    /** Home shortcut: icon tile, label and an optional count badge. */
    public static LinearLayout hubTile(Context c, int glyph, String label, int count,
                                       View.OnClickListener l) {
        LinearLayout box = vertical(c);
        box.setGravity(Gravity.CENTER);
        box.setBackground(round(CARD, 18, c));
        box.setPadding(dp(c, 4), dp(c, 10), dp(c, 4), dp(c, 9));

        FrameLayout wrap = new FrameLayout(c);
        FrameLayout inner = new FrameLayout(c);
        inner.setBackground(round(SOFT, 12, c));
        IconView icon = new IconView(c, glyph, PRIMARY, 19);
        FrameLayout.LayoutParams ip = new FrameLayout.LayoutParams(dp(c, 19), dp(c, 19));
        ip.gravity = Gravity.CENTER;
        inner.addView(icon, ip);
        FrameLayout.LayoutParams wp = new FrameLayout.LayoutParams(dp(c, 34), dp(c, 34));
        wp.gravity = Gravity.CENTER_HORIZONTAL;
        wrap.addView(inner, wp);
        if (count > 0) {
            TextView b = text(c, count > 99 ? "99+" : String.valueOf(count), 9, CARD, true);
            b.setBackground(round(SLATE, 999, c));
            b.setGravity(Gravity.CENTER);
            b.setPadding(dp(c, 4), 0, dp(c, 4), 0);
            FrameLayout.LayoutParams bp = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, dp(c, 14));
            bp.gravity = Gravity.TOP | Gravity.START;
            wrap.addView(b, bp);
        }
        box.addView(wrap);
        TextView t = text(c, label, 11, MUTED, true);
        t.setGravity(Gravity.CENTER);
        t.setPadding(0, dp(c, 6), 0, 0);
        box.addView(t);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        box.setLayoutParams(p);
        if (l != null) {
            box.setOnClickListener(l);
            press(box);
        }
        return box;
    }

    /** Tappable card with a title, a subtitle and an optional trailing value. */
    public static LinearLayout tile(Context c, String title, String subtitle, String value,
                                    View.OnClickListener l) {
        return tile(c, title, subtitle, value, PRIMARY, l);
    }

    /** The same row with a third line, for the lists that have one more fact to give. */
    public static LinearLayout tile(Context c, String title, String subtitle, String sub2,
                                    String value, int valueColor, View.OnClickListener l) {
        LinearLayout row = tile(c, title, subtitle, value, valueColor, l);
        if (sub2 != null && sub2.length() > 0) {
            TextView third = text(c, sub2, T_ROW_3, FAINT, false);
            third.setPadding(0, dp(c, 2), 0, 0);
            // the tile's column is the second child of the row it just built
            for (int i = 0; i < row.getChildCount(); i++) {
                if (row.getChildAt(i) instanceof LinearLayout) {
                    ((LinearLayout) row.getChildAt(i)).addView(third);
                    break;
                }
            }
        }
        return row;
    }

    public static LinearLayout tile(Context c, String title, String subtitle, String value,
                                    int valueColor, View.OnClickListener l) {
        LinearLayout row = horizontal(c);
        row.setBackground(round(CARD, 18, c));
        row.setPadding(dp(c, 14), dp(c, 12), dp(c, 14), dp(c, 12));

        LinearLayout col = vertical(c);
        col.addView(text(c, title, 14.5f, TEXT, true));
        if (subtitle != null && subtitle.length() > 0) {
            TextView s = text(c, subtitle, 11.5f, MUTED, false);
            s.setPadding(0, dp(c, 2), 0, 0);
            col.addView(s);
        }
        row.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        if (value != null && value.length() > 0) {
            TextView v = text(c, value, 14, valueColor, true);
            v.setGravity(Gravity.CENTER);
            v.setPadding(dp(c, 8), 0, 0, 0);
            ltr(v);
            row.addView(v);
        }
        if (l != null) {
            row.setOnClickListener(l);
            press(row);
        }
        return row;
    }

    public interface Picked {
        void onPick(int index);
    }

    /** M3 connected segmented button: one outlined track, the picked segment filled. */
    public static LinearLayout seg(Context c, String[] labels, int selected, final Picked cb) {
        final Context ctx = c;
        final LinearLayout row = horizontal(c);
        row.setBackground(roundStroke(CARD, LINE, RADIUS_FULL, c));
        row.setPadding(dp(c, 3), dp(c, 3), dp(c, 3), dp(c, 3));
        row.setMinimumHeight(dp(c, 40));
        final int[] current = {selected};
        for (int i = 0; i < labels.length; i++) {
            final int idx = i;
            final TextView t = text(c, labels[i], 13,
                    idx == selected ? PRIMARY : MUTED, idx == selected);
            t.setGravity(Gravity.CENTER);
            t.setPadding(0, dp(c, 8), 0, dp(c, 8));
            if (idx == selected) t.setBackground(round(SOFT, RADIUS_FULL - 3, c));
            t.setOnClickListener(v -> {
                if (idx == current[0]) return;
                current[0] = idx;
                // repaint the whole row so the tap is visible even inside a dialog
                for (int j = 0; j < row.getChildCount(); j++) {
                    TextView child = (TextView) row.getChildAt(j);
                    boolean on = j == idx;
                    child.setTextColor(on ? PRIMARY : MUTED);
                    child.setTypeface(face(ctx, on));
                    child.setBackground(on ? round(SOFT, RADIUS_FULL - 3, ctx) : null);
                }
                if (cb != null) cb.onPick(idx);
            });
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            row.addView(t, p);
        }
        return row;
    }

    /** Horizontal progress track. */
    public static LinearLayout progress(Context c, double fraction, int color, float heightDp) {
        return progress(c, fraction, color, 0xFFEFF1F6, heightDp);
    }

    /** The same track on a coloured surface, where the empty part needs its own colour. */
    public static LinearLayout progress(Context c, double fraction, int color, int trackColor,
                                        float heightDp) {
        LinearLayout track = horizontal(c);
        track.setBackground(round(trackColor, 999, c));
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(c, heightDp));
        track.setLayoutParams(tp);
        View fill = new View(c);
        double f = Math.max(0, Math.min(1, fraction));
        fill.setBackground(round(color, 999, c));
        LinearLayout.LayoutParams fp = new LinearLayout.LayoutParams(0, dp(c, heightDp), (float) f);
        track.addView(fill, fp);
        if (f < 1) {
            View rest = new View(c);
            track.addView(rest, new LinearLayout.LayoutParams(0, dp(c, heightDp), (float) (1 - f)));
        }
        return track;
    }

    /** Root: a scrolling column with padding, on the app background. */
    public static LinearLayout page(Context c, ScrollView scrollOut) {
        LinearLayout col = vertical(c);
        col.setPadding(dp(c, 16), dp(c, 8), dp(c, 16), dp(c, 24));
        scrollOut.addView(col, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        scrollOut.setBackgroundColor(BG);
        scrollOut.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        scrollOut.setFillViewport(true);
        scrollOut.setClipToPadding(false);
        return col;
    }
}
