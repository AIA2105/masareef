package com.instinct.masareef;

import android.app.Activity;
import android.content.Intent;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.graphics.Typeface;

import java.util.List;

/**
 * The bottom bar, built once here so the root screen and every pushed screen draw the same one.
 * On the root screen a tab switches in place; on a pushed screen it opens the root screen on that
 * tab and finishes the pushed one, which is what the bar means from there.
 */
public final class Bar {

    static final String[] TITLES = {"الرئيسية", "الكارت", "ديون", "فواتير"};
    static final int TABS = 4;
    static final int ADD_SLOT = 2;
    private static final int[] GLYPHS = {IconView.HOME, IconView.CARD, IconView.DEBT, IconView.BILL};

    public interface OnTab {
        void open(int index);
    }

    private final Activity host;
    private final OnTab onTab;      // null on a pushed screen: the tap leaves for the root screen
    private final Runnable onAdd;   // the root screen's add sheet; null draws no add button
    private final TextView[] badges = new TextView[TABS];
    private final IconView[] icons = new IconView[TABS];
    private final TextView[] labels = new TextView[TABS];
    private final View[] pills = new View[TABS];
    private int lit = -1;

    public Bar(Activity host, OnTab onTab, Runnable onAdd) {
        this.host = host;
        this.onTab = onTab;
        this.onAdd = onAdd;
    }

    /** The bar itself. The floating add button belongs to the root screen only. */
    public View view() {
        FrameLayout outer = new FrameLayout(host);
        outer.setBackgroundColor(Ui.BG);
        outer.setClipChildren(true);

        LinearLayout bar = Ui.horizontal(host);
        bar.setBackground(Ui.roundStroke(Ui.CARD, Ui.LINE, 24, host));
        bar.setElevation(Ui.dp(host, 2));
        bar.setGravity(Gravity.CENTER);
        bar.setClipChildren(true);
        bar.setClipToPadding(true);
        bar.setPadding(Ui.dp(host, 4), Ui.dp(host, 4), Ui.dp(host, 4), Ui.dp(host, 4));

        FrameLayout.LayoutParams barParams = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(host, 62));
        barParams.gravity = Gravity.BOTTOM;
        barParams.leftMargin = Ui.dp(host, 10);
        barParams.rightMargin = Ui.dp(host, 10);
        barParams.bottomMargin = Ui.dp(host, 8);
        outer.addView(bar, barParams);

        for (int slot = 0; slot < 5; slot++) {
            if (slot == ADD_SLOT) {
                bar.addView(new View(host), new LinearLayout.LayoutParams(0, 1, 1f));
                continue;
            }
            final int index = slot < ADD_SLOT ? slot : slot - 1;

            LinearLayout item = Ui.vertical(host);
            item.setGravity(Gravity.CENTER);

            FrameLayout wrap = new FrameLayout(host);
            wrap.setClipChildren(true);
            View pill = new View(host);
            pill.setLayoutParams(new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            wrap.addView(pill);
            pills[index] = pill;

            IconView icon = new IconView(host, GLYPHS[index], Ui.MUTED, 21);
            FrameLayout.LayoutParams ip = new FrameLayout.LayoutParams(
                    Ui.dp(host, 21), Ui.dp(host, 21));
            ip.gravity = Gravity.CENTER;
            wrap.addView(icon, ip);

            TextView badge = Ui.text(host, "", 8.5f, Ui.CARD, true);
            badge.setGravity(Gravity.CENTER);
            badge.setBackground(Ui.round(Ui.SLATE, 999, host));
            badge.setVisibility(View.GONE);
            badge.setMinWidth(Ui.dp(host, 15));
            badge.setMinHeight(Ui.dp(host, 15));
            badge.setPadding(Ui.dp(host, 3), 0, Ui.dp(host, 3), 0);
            FrameLayout.LayoutParams bp = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(host, 15));
            bp.gravity = Gravity.TOP | Gravity.END;
            wrap.addView(badge, bp);

            TextView label = Ui.text(host, TITLES[index], 11, Ui.MUTED, false);
            label.setGravity(Gravity.CENTER);
            label.setMaxLines(1);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.topMargin = Ui.dp(host, 2);
            LinearLayout.LayoutParams wp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(host, 32));
            wp.leftMargin = Ui.dp(host, 4);
            wp.rightMargin = Ui.dp(host, 4);
            item.addView(wrap, wp);
            item.addView(label, lp);
            item.setOnClickListener(v -> tap(index));

            icons[index] = icon;
            labels[index] = label;
            badges[index] = badge;
            bar.addView(item, new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        }

        if (onAdd != null) {
            FrameLayout.LayoutParams fp = new FrameLayout.LayoutParams(
                    Ui.dp(host, 54), Ui.dp(host, 54));
            fp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
            outer.addView(addButton(), fp);
        }
        setLit(lit);
        return outer;
    }

    private void tap(int index) {
        if (onTab != null) {
            onTab.open(index);
            return;
        }
        Intent i = new Intent(host, MainActivity.class);
        i.putExtra("tab", String.valueOf(index));
        i.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        host.startActivity(i);
        host.finish();
    }

    /** The big add button, floating over the middle of the bar. */
    private View addButton() {
        FrameLayout disc = new FrameLayout(host);
        disc.setBackground(Ui.round(Ui.PRIMARY_FILL, 999, host));
        disc.setElevation(Ui.dp(host, 12));

        IconView plus = new IconView(host, IconView.PLUS, 0xFFFFFFFF, 26);
        FrameLayout.LayoutParams pp = new FrameLayout.LayoutParams(
                Ui.dp(host, 26), Ui.dp(host, 26));
        pp.gravity = Gravity.CENTER;
        disc.addView(plus, pp);
        disc.setContentDescription("إضافة");
        disc.setOnClickListener(v -> onAdd.run());
        return disc;
    }

    /** Lights one tab: the pill, the icon and the label. -1 lights none. */
    public void setLit(int index) {
        lit = index;
        for (int i = 0; i < TABS; i++) {
            boolean on = i == index;
            if (icons[i] != null) icons[i].setTint(on ? Ui.PRIMARY : Ui.MUTED);
            if (pills[i] != null) pills[i].setBackground(on ? Ui.round(Ui.SOFT, 999, host) : null);
            if (labels[i] != null) {
                labels[i].setTextColor(on ? Ui.PRIMARY : Ui.MUTED);
                labels[i].setTypeface(Ui.face(host, on));
            }
        }
    }

    public void setBadge(int index, int count) {
        if (index < 0 || index >= TABS) return;
        TextView b = badges[index];
        if (b == null) return;
        if (count <= 0) {
            b.setVisibility(View.GONE);
            b.setText("");
        } else {
            b.setText(count > 99 ? "99+" : String.valueOf(count));
            b.setVisibility(View.VISIBLE);
        }
    }

    /** The same three counts the root screen shows, so a pushed screen's badges cannot drift. */
    public void setBadges(Db db) {
        int cardCount = 0;
        Db.Account card = db.card();
        if (card != null) cardCount = db.cardUnsettledCount(card.id);
        int debtCount = 0;
        for (Db.Debt d : db.debts(null)) {
            if (!d.done) debtCount++;
        }
        int billCount = 0;
        String monthKey = Util.monthKey(System.currentTimeMillis());
        List<Db.Recur> recurs = db.recurring();
        for (Db.Recur r : recurs) {
            if (r.active && !db.recurSettledIn(r, monthKey)) billCount++;
        }
        setBadge(1, cardCount);
        setBadge(2, debtCount);
        setBadge(3, billCount);
    }
}
