package com.instinct.masareef;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.os.Build;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.List;

/**
 * The shell: four tabs in a bottom bar with a large centred add button, count badges, swipe
 * between tabs, and header actions. The full expenses list is a screen of its own now.
 */
public class MainActivity extends BaseActivity {

    static final String[] TITLES = {"الرئيسية", "الكارت", "ديون", "فواتير"};
    private static final int[] GLYPHS = {IconView.HOME, IconView.CARD, IconView.DEBT, IconView.BILL};
    private static final int TABS = 4;
    private static final int ADD_SLOT = 2;      // bar slot that holds the big add button

    // tab-local state that survives a tab switch
    int homePeriod = 1;        // 0 = today, 1 = cycle, restored from the last visit
    int billsFilter = 0;       // 0 = all, 1 = bills, 2 = subscriptions; opens on all
    boolean homeExpanded;      // the home card's second block, open or closed (not persisted)
    String debtDir = "in";
    String debtMode = "cash";     // ديون's two faces: فلوس, and نقط

    private Bar bar;                                     // the one bottom bar, built by Bar
    private int tab = 0;
    private View arcOverlay;
    private boolean askedNotifications;

    @Override
    protected boolean useScrollPage() {
        return false;
    }

    @Override
    protected boolean isRootScreen() {
        return true;
    }

    @Override
    protected boolean rebuildOnResume() {
        return false;
    }

    @Override
    protected void build() {
        // a cycle that has no salary yet gets one before anything is drawn, when auto is on
        Db.get(this).ensureSalaryPosted();
        setTitleText(TITLES[0]);
        // the header actions belong to the tab, not to the shell: see showTab

        LinearLayout shell = Ui.vertical(this);
        shell.setBackgroundColor(Ui.BG);
        shell.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);

        final SwipeHost host = new SwipeHost(this);
        shell.addView(host, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        bar = new Bar(this, this::showTab, this::addChooser);
        shell.addView(bar.view(), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 94)));

        content.removeAllViews();
        content.addView(shell, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        if (!askedNotifications) {
            askedNotifications = true;
            askNotifications();
        }
        // come back to the tab and the period he left, not always to the first one
        tab = 0;
        try {
            tab = Math.max(0, Math.min(4, Integer.parseInt(Db.get(this).setting("ui_tab", "0"))));
        } catch (NumberFormatException ignored) {
        }
        try {
            homePeriod = Integer.parseInt(Db.get(this).setting("ui_home_period", "1"));
        } catch (NumberFormatException ignored) {
        }
        // a launcher shortcut can ask for a tab: "سداد" opens the card
        String wanted = getIntent() == null ? null : getIntent().getStringExtra("tab");
        if (wanted != null) {
            try {
                tab = Math.max(0, Math.min(4, Integer.parseInt(wanted.trim())));
            } catch (NumberFormatException ignored) {
            }
        }
        showTab(host, tab);

        // a crash from the last run, on the screen where he can photograph it
        String crash = App.takeCrash(this);
        if (crash != null) {
            new android.app.AlertDialog.Builder(this)
                    .setTitle("آخر عطل")
                    .setMessage(crash.length() > 3500 ? crash.substring(crash.length() - 3500) : crash)
                    .setPositiveButton("تمام", null)
                    .show();
        }
    }

    /** A pushed screen's bar sends him here: land on the tab he tapped, in the running screen. */
    @Override
    protected void onNewIntent(android.content.Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        if (intent == null) return;
        String wanted = intent.getStringExtra("tab");
        if (wanted == null) return;
        try {
            showTab(Math.max(0, Math.min(TABS - 1, Integer.parseInt(wanted.trim()))));
        } catch (NumberFormatException ignored) {
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        db.ensureSalaryPosted();
        refreshTab();
        MasareefWidget.refresh(this);
    }

    /** Opens a tab from a screen that has no reference to the shell's host. */
    void showTab(int index) {
        View v = content == null ? null : content.getChildAt(0);
        if (v == null) return;
        LinearLayout shell = (LinearLayout) v;
        showTab((SwipeHost) shell.getChildAt(0), index);
    }

    void refreshTab() {
        View v = content == null ? null : content.getChildAt(0);
        if (v == null) return;
        LinearLayout shell = (LinearLayout) v;
        SwipeHost host = (SwipeHost) shell.getChildAt(0);
        showTab(host, tab);
    }

    private void showTab(SwipeHost host, int index) {
        Db.get(this).setSetting("ui_tab", String.valueOf(index));
        if (host == null) return;
        if (index < 0) index = 0;
        if (index >= TABS) index = TABS - 1;
        int previous = tab;
        tab = index;

        // one set of header actions per tab, so nothing on the bar is a dead end here
        clearHeaderActions();
        if (index == 1) {
            headerAction(IconView.PENCIL, v -> Tabs.editCardFromHeader(this));
        } else {
            headerAction(IconView.SEARCH, v -> go(SearchActivity.class));
            headerAction(IconView.SET, v -> go(SettingsActivity.class));
        }

        ScrollView sv = new ScrollView(this);
        LinearLayout col = Ui.page(this, sv);
        switch (index) {
            case 0:
                Tabs.home(this, col);
                break;
            case 1:
                Tabs.card(this, col);
                break;
            case 2:
                Tabs.debts(this, col);
                break;
            default:
                Tabs.bills(this, col);
                break;
        }

        host.removeAllViews();
        host.addView(sv, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // a short slide plus fade instead of the instant jump
        if (previous != index) {
            boolean toTheLeft = index > previous;   // RTL: later tabs sit further left
            sv.setAlpha(0.15f);
            sv.setTranslationX(Ui.dp(this, toTheLeft ? -26 : 26));
            sv.animate().alpha(1f).translationX(0f)
                    .setDuration(190).setInterpolator(new DecelerateInterpolator()).start();
        }

        // M3 navigation bar: the active item sits on a pill, nothing moves or lifts
        if (bar != null) bar.setLit(index);
        setTitleText(TITLES[index]);
        updateBadges();
    }


    /**
     * One place to add anything: three buttons laid out on a real circular arc around the plus,
     * evenly spaced on one radius, with no dimming over the page. Tapping anywhere else, or the
     * back gesture, closes it.
     */
    private void addChooser() {
        if (arcOverlay != null) {
            dismissArc();
            return;
        }
        // On a section page the plus already knows what he is adding: a bill on فواتير, a debt
        // on ديون, a card purchase on الكارت. Only the home tab asks, with the three.
        if (tab == 3) {
            Tabs.addBillForm(this);
            return;
        }
        if (tab == 2) {
            Tabs.addDebtForm(this);
            return;
        }
        if (tab == 1) {
            Db.Account card = db.card();
            if (card == null) {
                toast("مفيش كارت مسجل. ضيفه من الإعدادات الأول.");
                return;
            }
            startActivity(new Intent(this, AddExpenseActivity.class)
                    .putExtra("kind", 0).putExtra("account", card.id));
            return;
        }
        final FrameLayout overlay = new FrameLayout(this);
        overlay.setClickable(true);
        overlay.setOnClickListener(v -> dismissArc());
        arcOverlay = overlay;

        final int cx = getResources().getDisplayMetrics().widthPixels / 2;
        final int cy = Ui.dp(this, 67);        // centre of the plus, measured from the bottom

        // مصروف on the right, دين straight up, فاتورة على الشمال: 30 / 90 / 150 degrees
        addArcItem(overlay, IconView.LIST, "مصروف", cx, cy, 30,
                () -> startActivity(new Intent(this, AddExpenseActivity.class)
                        .putExtra("kind", 0)));
        addArcItem(overlay, IconView.DEBT, "دين", cx, cy, 90, () -> Tabs.addDebtForm(this));
        addArcItem(overlay, IconView.BILL, "فاتورة", cx, cy, 150, () -> Tabs.addBillForm(this));

        addContentView(overlay, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    /** One button of the arc: a filled circle with its label on a small plate under it. */
    private void addArcItem(FrameLayout overlay, int glyph, String label, int cx, int cy,
                            double degrees, final Runnable action) {
        final double rad = Math.toRadians(degrees);
        final int radius = Ui.dp(this, 116);
        int x = cx + (int) Math.round(radius * Math.cos(rad));
        int yFromBottom = cy + (int) Math.round(radius * Math.sin(rad));

        LinearLayout item = Ui.vertical(this);
        item.setGravity(Gravity.CENTER);

        FrameLayout circle = new FrameLayout(this);
        circle.setBackground(Ui.round(Ui.PRIMARY_FILL, 999, this));
        circle.setElevation(Ui.dp(this, 4));
        IconView icon = new IconView(this, glyph, 0xFFFFFFFF, 23);
        FrameLayout.LayoutParams ip = new FrameLayout.LayoutParams(
                Ui.dp(this, 23), Ui.dp(this, 23));
        ip.gravity = Gravity.CENTER;
        circle.addView(icon, ip);
        item.addView(circle, new LinearLayout.LayoutParams(Ui.dp(this, 56), Ui.dp(this, 56)));

        circle.setContentDescription(label);
        TextView t = Ui.text(this, label, 11.5f, Ui.TEXT, true);
        t.setGravity(Gravity.CENTER);
        t.setBackground(Ui.round(Ui.CARD, 999, this));
        t.setPadding(Ui.dp(this, 8), Ui.dp(this, 2), Ui.dp(this, 8), Ui.dp(this, 2));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(this, 6);
        item.addView(t, lp);

        item.setMinimumHeight(Ui.dp(this, Ui.TOUCH));
        int boxWidth = Ui.dp(this, 92);
        FrameLayout.LayoutParams fp = new FrameLayout.LayoutParams(boxWidth,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        fp.gravity = Gravity.BOTTOM | Gravity.LEFT;
        fp.leftMargin = x - boxWidth / 2;
        fp.bottomMargin = yFromBottom - Ui.dp(this, 54);
        overlay.addView(item, fp);

        item.setOnClickListener(v -> {
            dismissArc();
            action.run();
        });
        Ui.press(item);
    }

    private void dismissArc() {
        if (arcOverlay == null) return;
        ViewGroup parent = (ViewGroup) arcOverlay.getParent();
        if (parent != null) parent.removeView(arcOverlay);
        arcOverlay = null;
    }

    @Override
    public void onBackPressed() {
        if (arcOverlay != null) {
            dismissArc();
            return;
        }
        super.onBackPressed();
    }

    /** Live counts: open card items, open debts, unpaid bills this cycle. */
    void updateBadges() {
        if (bar != null) bar.setBadges(db);
    }


    private void askNotifications() {
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 42);
        }
    }

    /**
     * Swipe host. dispatchTouchEvent sees every touch before the page's ScrollView can take it,
     * so a horizontal drag is always noticed; vertical scrolling keeps working because those
     * gestures are never intercepted. A rightward swipe moves to the tab drawn on the right.
     */
    private class SwipeHost extends FrameLayout {

        private float downX;
        private float downY;
        private boolean horizontalDrag;

        SwipeHost(Context c) {
            super(c);
        }

        @Override
        public boolean dispatchTouchEvent(MotionEvent ev) {
            switch (ev.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    downX = ev.getX();
                    downY = ev.getY();
                    horizontalDrag = false;
                    break;
                case MotionEvent.ACTION_MOVE: {
                    float dx = ev.getX() - downX;
                    float dy = ev.getY() - downY;
                    if (!horizontalDrag
                            && Math.abs(dx) > Ui.dp(MainActivity.this, 20)
                            && Math.abs(dx) > Math.abs(dy) * 1.3f) {
                        horizontalDrag = true;
                    }
                    break;
                }
                case MotionEvent.ACTION_UP: {
                    float dx = ev.getX() - downX;
                    boolean switched = false;
                    if (horizontalDrag && Math.abs(dx) > Ui.dp(MainActivity.this, 60)) {
                        // his phone disagrees with the RTL assumption, so the mapping is fixed:
                        // a rightward swipe opens the next tab, a leftward swipe the previous one
                        int target = dx > 0 ? tab + 1 : tab - 1;
                        if (target != tab) {
                            showTab(this, target);
                            switched = true;
                        }
                    }
                    horizontalDrag = false;
                    if (switched) return true;
                    break;
                }
                case MotionEvent.ACTION_CANCEL:
                    horizontalDrag = false;
                    break;
                default:
                    break;
            }
            return super.dispatchTouchEvent(ev);
        }

        @Override
        public boolean onInterceptTouchEvent(MotionEvent ev) {
            return horizontalDrag && ev.getActionMasked() == MotionEvent.ACTION_MOVE;
        }

        @Override
        public boolean onTouchEvent(MotionEvent ev) {
            return true;
        }
    }
}
