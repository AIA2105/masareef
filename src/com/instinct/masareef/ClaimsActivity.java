package com.instinct.masareef;

import android.app.AlertDialog;
import android.content.Context;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * «مصاريف وديون الشركة»: work expenses the company owes him.
 *
 * The two kinds are two tabs, not two lists on one page: الاستردادات, his own money that is out
 * with the company and comes back to him, and المصاريف, money expected to arrive without him
 * paying anything. Each tab carries its own list and its own total, and the two totals are never added
 * together because they mean different things. A reimbursement is his own money coming back and
 * is never income; money from an اكسبنس claim is new money and is income in the month it lands.
 * Neither ever enters صرفت.
 */
public class ClaimsActivity extends BaseActivity {

    private boolean showSettled;
    // the fiscal year the totals row and the list are about; 0 until build() resolves it
    private long yearStart;
    // 0 = استرداد (he paid it, the money comes back), 1 = مصروف (no payment from him).
    // Opens on استرداد because that is the money the figure at the top is about.
    private int tab;

    @Override
    protected void build() {
        setTitleText("الشغل");
        yearStart = chosenYear();
        paint();
    }

    /**
     * The year the screen opens on: the one he last picked, as long as it still exists, otherwise
     * the fiscal year that holds today. Remembered so a review of an old year does not jump back
     * the moment he leaves the screen; the tag always says which year is on screen.
     */
    private long chosenYear() {
        long now = Util.fiscalStart(System.currentTimeMillis());
        long saved = 0;
        try {
            saved = Long.parseLong(db.setting("claim_year", "0"));
        } catch (NumberFormatException ignored) {
            saved = 0;
        }
        if (saved <= 0) return now;
        for (Long y : db.claimYears()) {
            if (y == saved) return y;
        }
        return now;
    }

    /** «26/27»: the two-digit years of the window that starts on the day given. */
    private String yearShort(long start) {
        int a = Util.cal(start).get(java.util.Calendar.YEAR) % 100;
        int b = (Util.cal(start).get(java.util.Calendar.YEAR) + 1) % 100;
        return a + "/" + b;
    }

    /** «السنة المالية 26/27», the words that say what the two figures beside it are about. */
    private String yearLabel(long start) {
        return "السنة المالية " + yearShort(start);
    }

    private void paint() {
        page.removeAllViews();

        // The same segmented control as النهاردة/الشهر on the home screen, so the two kinds are
        // places he switches between rather than two labels over two lists.
        page.addView(Ui.seg(this, new String[]{"استرداد", "مصروف"}, tab, i -> {
            tab = i;
            showSettled = false;
            paint();
        }), Rows.block(this, 4));

        final boolean paid = tab == 0;

        // Each tab carries one big number, in the same place and the same shape: on استرداد it
        // is work money he paid and is still waiting to get back (a مصروف is not part of it,
        // because no money of his left his pocket); on مصروف it is what is still expected to
        // come down. A zero is not drawn at all: a figure with nothing behind it is noise.
        final double headValue = paid ? db.claimsOut() : db.claimsIn();
        final Db.ClaimTotals totals = db.claimTotals(yearStart);
        final List<Long> years = db.claimYears();
        final boolean showHead = headValue > 0.004;
        final boolean showTotals = totals.cameBack > 0.004 || totals.expenses > 0.004;

        // The rows for this tab and this year, gathered before anything is drawn, because whether
        // the screen has content at all decides whether the year row is worth drawing.
        List<Db.Claim> open = new ArrayList<Db.Claim>();
        List<Db.Claim> settled = new ArrayList<Db.Claim>();
        double settledTotal = 0;
        for (Db.Claim k : db.claimsForYear(yearStart)) {
            if (k.isPaid() != paid) continue;
            if (k.isSettled()) {
                settled.add(k);
                settledTotal += k.amount;
            } else {
                open.add(k);
            }
        }
        // The row holds the year control, so it is drawn whenever the screen has anything on it.
        // Hiding it when the two totals are zero is what made the filter disappear on his data:
        // his money is out with the company, so nothing has come back yet and nothing is recorded
        // as a مصروف, which left the row with nothing to say - and the control with nowhere to be.
        final boolean showYearRow = showHead || showTotals || !open.isEmpty() || !settled.isEmpty()
                || years.size() > 1;

        if (showHead) {
            LinearLayout head = Ui.card(this);
            head.setBackground(Ui.round(paid ? Ui.GREEN_SOFT : Ui.SOFT, Ui.RADIUS_CARD, this));

            if (showHead) {
                head.addView(Ui.text(this, paid ? "ليا عند الشركة" : "مستني ينزل", 12.5f,
                        paid ? Ui.GREEN : Ui.PRIMARY, true));
                TextView headFigure = Ui.text(this, Util.num(headValue), 22,
                        paid ? Ui.GREEN : Ui.TEXT, true);
                headFigure.setPadding(0, Ui.dp(this, 4), 0, 0);
                Ui.ltr(headFigure);
                head.addView(headFigure);
                // where the money went out through. One
                // source is named without a figure, because that figure is the big one above it.
                if (paid) {
                    String src = sourcePhrase(this, db.openClaimSources());
                    if (src.length() > 0) {
                        TextView sl = Ui.text(this, src, 11.5f, Ui.MUTED, false);
                        sl.setPadding(0, Ui.dp(this, 6), 0, 0);
                        sl.setMaxLines(2);
                        head.addView(sl);
                    }
                }
            }

            page.addView(head, Rows.blockSmall(this));
        }

        // The totals row: the fiscal year it is about, then the two figures.
        if (showYearRow) {
            page.addView(yearRow(totals, years), Rows.blockSmall(this));
        }

        if (paid) {
            // The habit is his to change, and it is the only number left up here: how long each
            // item has been waiting now sits on that item's own row.
            final int usual = db.claimUsualDays();
            TextView habit = Ui.text(this, "المعتاد " + usual + " يوم · عدّل", 11.5f, Ui.MUTED, false);
            habit.setPadding(Ui.dp(this, 2), Ui.dp(this, 6), Ui.dp(this, 2), Ui.dp(this, 10));
            habit.setOnClickListener(v -> editUsual());
            page.addView(habit, Rows.blockSmall(this));
        }

        if (open.isEmpty()) {
            LinearLayout e = Ui.card(this);
            e.addView(Ui.muted(this, paid
                    ? "مفيش استردادات مفتوحة. أي مصروف للشغل بتدفعه وتسيب ورقه، تسجله هنا."
                    : "مفيش مصاريف مفتوحة. أي مبلغ مستني ينزلك من غير ما تدفع، تسجله هنا."));
            page.addView(e, Rows.blockSmall(this));
        } else {
            LinearLayout box = Ui.card(this);
            for (int i = 0; i < open.size(); i++) {
                if (i > 0) box.addView(divider());
                box.addView(claimRow(open.get(i)));
            }
            page.addView(box, Rows.blockSmall(this));
        }

        if (!settled.isEmpty()) {
            LinearLayout line = Ui.horizontal(this);
            line.setMinimumHeight(Ui.dp(this, 36));
            line.addView(Ui.muted(this, settled.size() == 1
                            ? "بند واحد نزل · " + Util.num(settledTotal)
                            : settled.size() + " بنود نزلت · " + Util.num(settledTotal), 11.5f),
                    new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            TextView link = Ui.text(this, showSettled ? "اخفي المقفول" : "شوف المقفول", 12,
                    Ui.PRIMARY, true);
            link.setPadding(Ui.dp(this, 8), Ui.dp(this, 6), Ui.dp(this, 2), Ui.dp(this, 6));
            link.setOnClickListener(v -> {
                showSettled = !showSettled;
                paint();
            });
            line.addView(link);
            page.addView(line, Rows.blockSmall(this));

            if (showSettled) {
                LinearLayout box = Ui.card(this);
                for (int i = 0; i < settled.size(); i++) {
                    if (i > 0) box.addView(divider());
                    box.addView(claimRow(settled.get(i)));
                }
                page.addView(box, Rows.blockSmall(this));
            }
        }


    }

    /** The usual wait is a habit, not a promise, so he sets it here in his own number. */
    private void editUsual() {
        prompt("الاسترداد بياخد عادة كام يوم؟", "عدد الأيام",
                String.valueOf(db.claimUsualDays()), s -> {
                    double v = Util.parseAmount(s);
                    if (Double.isNaN(v) || v <= 0) {
                        toast("اكتب عدد أيام");
                        return;
                    }
                    Db.get(ClaimsActivity.this).setClaimUsualDays((int) v);
                    paint();
                });
    }

    private View divider() {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 1));
        p.topMargin = Ui.dp(this, 10);
        p.bottomMargin = Ui.dp(this, 10);
        View v = new View(this);
        v.setBackgroundColor(Ui.LINE);
        v.setLayoutParams(p);
        return v;
    }

    /** One claim: its name and figure on the top line, its kind and state under it. */
    private LinearLayout claimRow(final Db.Claim k) {
        LinearLayout row = Ui.vertical(this);

        LinearLayout line = Ui.horizontal(this);
        line.addView(Ui.text(this, k.name, 15, Ui.TEXT, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView figure = Ui.text(this, Util.num(k.amount), 15, Ui.TEXT, true);
        Ui.ltr(figure);
        line.addView(figure);
        row.addView(line);

        LinearLayout sub = Ui.horizontal(this);
        sub.setPadding(0, Ui.dp(this, 3), 0, 0);
        // one order, everywhere: how many receipts, where the money came out through, then where
        // the item stands. The item page builds the same line the same way.
        StringBuilder second = new StringBuilder();
        int n = db.claimReceiptCount(k.id);
        if (n > 1) second.append(receiptPhrase(n)).append(" · ");
        if (k.isPaid()) {
            String src = sourcePhrase(this, db.claimSources(k.id));
            if (src.length() > 0) second.append(src).append(" · ");
        }
        // the meta line keeps the two facts about the money; the state word moved down to the
        // date line, where the count it belongs to is
        String meta = second.toString();
        if (meta.endsWith(" · ")) meta = meta.substring(0, meta.length() - 3);
        if (meta.length() > 0) {
            TextView subText = Ui.text(this, meta, 11.5f, Ui.FAINT, false);
            subText.setSingleLine(true);
            subText.setEllipsize(TextUtils.TruncateAt.END);
            sub.addView(subText);
        }
        row.addView(sub);

        // ---- the date, and where the item stands in the wait
        TextView when = Ui.text(this, Tabs.claimWhenText(this, k), 12.5f, Ui.MUTED, false);
        when.setPadding(0, Ui.dp(this, 2), 0, 0);
        when.setSingleLine(true);
        when.setEllipsize(TextUtils.TruncateAt.END);
        row.addView(when);

        // the row opens the item, not a menu: an item now holds receipts, and that page is
        // where they are added, edited and removed
        row.setOnClickListener(v -> go(ClaimDetailActivity.class, "id", k.id));
        Ui.press(row);
        return row;
    }

    /**
     * Where the money came out through, in one phrase: «خرج من الكارت» when one account carried
     * the whole thing, «خرج من الكارت 635 وكاش 240» when more than one did and the split is news.
     * The list, the band and the item page all read this, so the three can never drift apart.
     */
    static String sourcePhrase(Context c, LinkedHashMap<Long, Double> src) {
        if (src == null || src.isEmpty()) return "";
        Db db = Db.get(c);
        StringBuilder sb = new StringBuilder("خرج من ");
        int i = 0;
        for (Map.Entry<Long, Double> e : src.entrySet()) {
            Db.Account a = db.account(e.getKey());
            if (a == null) continue;
            if (i > 0) sb.append(" و");
            sb.append(a.name);
            if (src.size() > 1) sb.append(" ").append(Util.num(e.getValue()));
            i++;
        }
        return i == 0 ? "" : sb.toString();
    }

    /** A figure with the word that says what it counts, side by side. */
    private LinearLayout totalPair(String label, double value) {
        LinearLayout p = Ui.horizontal(this);
        p.addView(Ui.text(this, label, 11.5f, Ui.MUTED, false));
        TextView f = Ui.text(this, Util.num(value), 15, Ui.TEXT, true);
        f.setPadding(Ui.dp(this, 6), 0, 0, 0);
        Ui.ltr(f);
        p.addView(f);
        return p;
    }

    /**
     * One line under the band: the fiscal year as a control, then the two totals. The year is the
     * only thing here that can be tapped, and it says what the two figures beside it are about.
     */
    private LinearLayout yearRow(final Db.ClaimTotals totals, final List<Long> years) {
        LinearLayout row = Ui.horizontal(this);
        row.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout tag = Ui.horizontal(this);
        tag.setGravity(Gravity.CENTER_VERTICAL);
        tag.addView(Ui.text(this, yearLabel(totals.fromTs), 11, Ui.MUTED, false));
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cp.leftMargin = Ui.dp(this, 5);
        tag.addView(new Chev(this, false, Ui.MUTED), cp);
        tag.setPadding(Ui.dp(this, 2), Ui.dp(this, 4), Ui.dp(this, 2), Ui.dp(this, 4));
        tag.setOnClickListener(v -> pickYear(years));
        Ui.press(tag);
        row.addView(tag, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        row.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));

        if (totals.cameBack > 0.004) {
            row.addView(totalPair("نزل لي", totals.cameBack),
                    new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        if (totals.expenses > 0.004) {
            LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            pp.leftMargin = Ui.dp(this, 18);
            row.addView(totalPair("المصاريف", totals.expenses), pp);
        }
        if (!(totals.cameBack > 0.004) && !(totals.expenses > 0.004)) {
            // nothing has settled and nothing is recorded as a مصروف in this year. A pair of
            // zeros is noise, and silence over a year tag reads as a bug, so say it in words.
            TextView none = Ui.text(this, "لسه مفيش نزل ولا مصروف في السنة دي", 11.5f, Ui.MUTED, false);
            row.addView(none, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        return row;
    }

    /** The years he can look at, newest first, with the one on screen marked in its label. */
    private void pickYear(final List<Long> years) {
        String[] labels = new String[years.size()];
        for (int i = 0; i < years.size(); i++) {
            labels[i] = yearShort(years.get(i)) + (years.get(i) == yearStart ? " · بتشوفها" : "");
        }
        Ui.sheet(this, "السنة المالية", labels, idx -> {
            long picked = years.get(idx);
            if (picked == yearStart) return;
            yearStart = picked;
            db.setSetting("claim_year", String.valueOf(picked));
            showSettled = false;
            paint();
        });
    }

    /** How many receipts an item holds, in his words. */
    static String receiptPhrase(int n) {
        if (n <= 1) return "إيصال واحد";
        if (n == 2) return "إيصالين";
        if (n <= 10) return n + " إيصالات";
        return n + " إيصال";
    }

    @Override
    protected int litTab() {
        return 2;
    }

    @Override
    protected Runnable addAction() {
        // استرداد asks its kind first and then takes receipts inside the item; a مصروف is one
        // amount with a date, so it opens the form he already knows
        return () -> {
            if (tab == 1) {
                go(ClaimFormActivity.class, "free", 1);
            } else {
                Tabs.newClaimSheet(this, this::paint);
            }
        };
    }
}
