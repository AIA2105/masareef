package com.instinct.masareef;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.os.Bundle;
import android.text.InputFilter;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.DatePicker;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.Calendar;
import java.util.Locale;

/**
 * Shared skeleton: a custom header (title on the right, back control at the top-right pointing
 * right, actions on the left), an optional scrolling page, and the app-lock gate.
 */
public abstract class BaseActivity extends Activity {

    protected Db db;
    protected LinearLayout page;      // scrolling column, when useScrollPage() is true
    protected FrameLayout content;    // host for screens that lay out their own content
    protected LinearLayout root;      // header + content
    protected Bar bar;                // the bottom bar, on screens that light a tab

    private LinearLayout headerActions;
    private TextView headerTitle;
    private String titleText = "";
    private android.widget.ScrollView scrollView;
    private boolean builtDark;

    @Override
    protected void attachBaseContext(Context base) {
        Configuration conf = new Configuration(base.getResources().getConfiguration());
        conf.setLayoutDirection(new Locale("ar"));
        super.attachBaseContext(base.createConfigurationContext(conf));
    }

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        db = Db.get(this);
        if (!Lock.gate(this)) return;
        // the palette is chosen before a single view exists, so nothing is drawn in the wrong one
        builtDark = wantsDark();
        // the framework draws some surfaces itself (dialogs, the date picker, toasts, the default
        // text colour of a field). Those follow the activity's theme, not our palette, so the
        // theme has to be swapped too or a dark screen opens a white dialog.
        setTheme(builtDark ? R.style.AppTheme_Dark : R.style.AppTheme);
        Ui.applyTheme(builtDark);
        getWindow().setBackgroundDrawable(
                new android.graphics.drawable.ColorDrawable(Ui.BG));
        applySystemBars();

        root = Ui.vertical(this);
        root.setBackgroundColor(Ui.BG);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        root.addView(buildHeader(), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        if (useScrollPage()) {
            ScrollView sv = new ScrollView(this);
            scrollView = sv;
            page = Ui.page(this, sv);
            root.addView(sv, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        } else {
            content = new FrameLayout(this);
            root.addView(content, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        }
        final int lit = litTab();
        if (lit >= 0) {
            // the same bar the root screen uses, laid under the scrolling area
            bar = new Bar(this, null, addAction());
            root.addView(bar.view(), new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 94)));
            bar.setLit(lit);
            bar.setBadges(db);
        }
        setContentView(root);
        build();
        if (saved != null && scrollView != null) {
            final int y = saved.getInt("page_scroll", 0);
            if (y > 0) {
                scrollView.post(new Runnable() {
                    @Override
                    public void run() {
                        scrollView.scrollTo(0, y);
                    }
                });
            }
        }
    }

    /** RTL header: back control first (so it lands on the right), then the title, actions left. */
    private LinearLayout buildHeader() {
        LinearLayout row = Ui.horizontal(this);
        // M3 top app bar: 64dp tall, surface container colour, no shadow, title on the right
        row.setMinimumHeight(Ui.dp(this, 68));
        row.setBackgroundColor(Ui.CARD);
        row.setPadding(Ui.dp(this, 16), Ui.dp(this, 4), Ui.dp(this, 12), Ui.dp(this, 4));
        if (!isRootScreen()) {
            FrameLayout back = Ui.iconButton(this, IconView.BACK, Ui.TEXT, Ui.CARD, v -> finish());
            back.setContentDescription("رجوع");
            LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(
                    Ui.dp(this, 36), Ui.dp(this, 36));
            row.addView(back, bp);
        }
        // M3 titleLarge; on a very narrow phone it steps down so a long title never clips
        float titleSp = getResources().getConfiguration().screenWidthDp < 360 ? 22f : Ui.T_PAGE_TITLE;
        headerTitle = Ui.text(this, titleText, titleSp, Ui.TEXT, true);
        headerTitle.setMaxLines(2);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tp.rightMargin = Ui.dp(this, 10);
        row.addView(headerTitle, tp);

        View spacer = new View(this);
        row.addView(spacer, new LinearLayout.LayoutParams(0, 1, 1f));

        headerActions = Ui.horizontal(this);
        row.addView(headerActions, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return row;
    }

    /** Adds an icon action to the left side of the header. */
    protected void headerAction(int glyph, View.OnClickListener l) {
        if (headerActions == null) return;
        FrameLayout b = Ui.iconButton(this, glyph, Ui.TEXT, Ui.CARD, l);
        b.setContentDescription(glyph == IconView.SEARCH ? "بحث"
                : glyph == IconView.SET ? "الإعدادات"
                : glyph == IconView.PENCIL ? "تعديل الكارت"
                : glyph == IconView.TRASH ? "حذف" : "زر");
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                Ui.dp(this, 36), Ui.dp(this, 36));
        p.leftMargin = Ui.dp(this, 8);
        headerActions.addView(b, p);
    }

    /** A dialog that says what went wrong and offers the one useful next step. */
    protected void alert(String title, String message, String action, final Runnable onAction) {
        new android.app.AlertDialog.Builder(this)
                .setTitle(title)
                .setMessage(message)
                .setPositiveButton(action, (d, w) -> onAction.run())
                .setNegativeButton("إلغاء", null)
                .show();
    }

    protected abstract void build();

    /** False for screens that lay out their own root (the tabbed shell). */
    protected boolean useScrollPage() {
        return true;
    }

    /** True only for the tabbed shell: it has no back control. */
    protected boolean isRootScreen() {
        return false;
    }

    /** Drops every header action, so a screen can offer only the ones its own job needs. */
    protected void clearHeaderActions() {
        if (headerActions != null) headerActions.removeAllViews();
    }

    protected void rebuild() {
        if (page == null) return;
        page.removeAllViews();
        if (headerActions != null) headerActions.removeAllViews();
        build();
        if (bar != null) bar.setBadges(db);
    }

    /**
     * Which tab this screen belongs to, so the bottom bar lights the way back: -1 draws no bar,
     * which is what the forms want.
     */
    protected int litTab() {
        return -1;
    }

    /** What the bar's add button does here; null draws no add button. */
    protected Runnable addAction() {
        return null;
    }

    protected boolean rebuildOnResume() {
        return true;
    }

    @Override
    protected void onResume() {
        super.onResume();
        // coming back from الإعدادات after a theme change: redraw this screen in the new palette
        if (wantsDark() != builtDark) {
            recreate();
            return;
        }
        if (rebuildOnResume()) rebuild();
    }

    /** Which palette this screen should be drawn in: his choice, or the phone's, by default. */
    protected boolean wantsDark() {
        String mode = db == null ? "system" : db.setting("theme", "system");
        if ("dark".equals(mode)) return true;
        if ("light".equals(mode)) return false;
        return (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
    }

    /** The system bars belong to the same palette as the page, or the screen looks cut in two. */
    private void applySystemBars() {
        getWindow().setStatusBarColor(Ui.BG);
        getWindow().setNavigationBarColor(Ui.BG);
        View v = getWindow().getDecorView();
        int flags = v.getSystemUiVisibility();
        if (builtDark) flags &= ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
        else flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
        if (android.os.Build.VERSION.SDK_INT >= 26) {
            if (builtDark) flags &= ~View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
            else flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        }
        v.setSystemUiVisibility(flags);
    }

    @Override
    protected void onSaveInstanceState(android.os.Bundle out) {
        super.onSaveInstanceState(out);
        if (scrollView != null) out.putInt("page_scroll", scrollView.getScrollY());
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        if (requestCode == Lock.RC) {
            if (resultCode == RESULT_OK) {
                Lock.stamp();
                recreate();
            } else {
                finish();
            }
            return;
        }
        super.onActivityResult(requestCode, resultCode, data);
    }

    @Override
    public void onBackPressed() {
        finish();
    }

    protected void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }

    protected void go(Class<?> target) {
        startActivity(new Intent(this, target));
    }

    protected void go(Class<?> target, String extraKey, long extraValue) {
        Intent i = new Intent(this, target);
        i.putExtra(extraKey, extraValue);
        startActivity(i);
    }

    protected void setTitleText(String s) {
        titleText = s;
        if (headerTitle != null) headerTitle.setText(s);
        setTitle(s);
    }

    protected EditText input(String hint, int inputType) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setInputType(inputType);
        // typed text and the placeholder are the palette's, never the widget's light default
        e.setTextColor(Ui.TEXT);
        e.setHintTextColor(Ui.FAINT);
        // a numeric field keeps digits and, when it takes them, a decimal separator. Everything
        // else is dropped as it arrives, including anything pasted in.
        if ((inputType & InputType.TYPE_MASK_CLASS) == InputType.TYPE_CLASS_NUMBER) {
            final boolean decimal = (inputType & InputType.TYPE_NUMBER_FLAG_DECIMAL) != 0;
            e.setFilters(new InputFilter[]{new InputFilter() {
                @Override
                public CharSequence filter(CharSequence src, int start, int end,
                                           android.text.Spanned dst, int dstart, int dend) {
                    if (src == null) return null;
                    String kept = Maths.keepNumeric(src.subSequence(start, end), decimal);
                    return kept.length() == src.subSequence(start, end).length() ? null : kept;
                }
            }});
        }
        e.setTextSize(16);
        e.setSingleLine(true);
        e.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        // M3 outlined text field: 1dp outline, 4dp corners, 56dp tall, 16dp side padding
        // a soft hairline instead of the dark M3 outline: on these pages a field should read
        // as a quiet card, not as a box drawn on top of them
        e.setBackground(Ui.roundStroke(Ui.CARD, Ui.LINE, Ui.FIELD_RADIUS, this));
        e.setMinHeight(Ui.dp(this, 56));
        e.setPadding(Ui.dp(this, 16), Ui.dp(this, 12), Ui.dp(this, 16), Ui.dp(this, 12));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.topMargin = Ui.dp(this, 8);
        e.setLayoutParams(p);
        return e;
    }

    /** An amount: the numeric keyboard, digits and one decimal separator, never a letter. */
    protected EditText moneyInput(String hint) {
        return input(hint, InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
    }

    public interface DatePicked {
        void onPicked(long ts);
    }

    protected void pickDate(long initial, final DatePicked cb) {
        Calendar k = Calendar.getInstance();
        k.setTimeInMillis(initial);
        DatePickerDialog d = new DatePickerDialog(this, new DatePickerDialog.OnDateSetListener() {
            @Override
            public void onDateSet(DatePicker view, int year, int month, int dayOfMonth) {
                cb.onPicked(Util.day(year, month, dayOfMonth));
            }
        }, k.get(Calendar.YEAR), k.get(Calendar.MONTH), k.get(Calendar.DAY_OF_MONTH));
        d.show();
    }

    protected AlertDialog.Builder dialog() {
        return new AlertDialog.Builder(this);
    }

    protected void prompt(String title, String hint, String initial, final OnText ok) {
        final EditText e = input(hint, InputType.TYPE_CLASS_TEXT);
        e.setText(initial);
        LinearLayout box = Ui.vertical(this);
        box.setPadding(Ui.dp(this, 18), Ui.dp(this, 8), Ui.dp(this, 18), 0);
        box.addView(e);
        dialog().setTitle(title).setView(box)
                .setPositiveButton("موافق", (d, w) -> ok.onText(e.getText().toString()))
                .setNegativeButton("إلغاء", null)
                .show();
    }

    public interface OnText {
        void onText(String s);
    }

    protected void confirm(String title, String message, final Runnable ok) {
        dialog().setTitle(title).setMessage(message)
                .setPositiveButton("أيوه", (d, w) -> ok.run())
                .setNegativeButton("لأ", null)
                .show();
    }

    protected void keyboard(EditText e) {
        e.requestFocus();
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE);
    }

    /** Section label used between blocks of a page. */
    protected TextView section(String s) {
        TextView t = Ui.text(this, s, 13.5f, Ui.MUTED, true);
        t.setPadding(Ui.dp(this, 4), Ui.dp(this, 14), 0, Ui.dp(this, 2));
        return t;
    }

    /** A small text chip at the left end of the header, for a control that belongs to the page. */
    protected TextView headerChip(CharSequence label, View.OnClickListener l) {
        TextView chip = Ui.text(this, label.toString(), 12, Ui.PRIMARY, true);
        chip.setBackground(Ui.round(Ui.SOFT, 999, this));
        chip.setPadding(Ui.dp(this, 12), Ui.dp(this, 6), Ui.dp(this, 12), Ui.dp(this, 6));
        chip.setOnClickListener(l);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.rightMargin = Ui.dp(this, 4);
        if (headerActions != null) headerActions.addView(chip, p);
        return chip;
    }

    protected View spacer(int dp) {
        View v = new View(this);
        v.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, dp)));
        return v;
    }

    protected LinearLayout.LayoutParams full() {
        return new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    protected static int gravityCenter() {
        return Gravity.CENTER;
    }
}
