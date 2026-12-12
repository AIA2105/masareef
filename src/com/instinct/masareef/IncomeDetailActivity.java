package com.instinct.masareef;

import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * The one-page summary. Every figure the app knows about, once each, with its own label: the
 * period's income and spend, what is left before and after settlement, then the figures that are
 * true right now (the balance and where it sits, the card, the debts), each marked as such so a
 * current-state number is never read as a month number.
 *
 * It follows the same period filter as the home screen and has no period control of its own.
 */
public class IncomeDetailActivity extends BaseActivity {

    @Override
    protected void build() {
        setTitleText("الملخص");

        long now = System.currentTimeMillis();
        int period = 0;
        try {
            period = Integer.parseInt(db.setting("ui_home_period", "0"));
        } catch (Exception ignored) {
            period = 0;
        }
        int startDay = db.cycleStartDay();
        long from = period == 0 ? Util.startOfDay(now) : Util.cycleStart(now, startDay);
        long to = period == 0 ? Util.endOfDay(now) : Util.cycleEnd(from, startDay);

        List<Db.Txn> all = db.txnsBetween(from, to);
        Db.Account card = db.card();
        double income = db.total(from, to, "income");
        double[] split = db.spendSplit(from, to);
        double cardDebt = card == null ? 0 : Math.max(0, card.outstanding);
        double debtsOwed = db.debtsTotal("out", true);
        double debtsToMe = db.debtsTotal("in", true);
        double[] net = Maths.netPeriod(income, split[0], split[1]);
        double beforeSettle = net[0];
        double afterSettle = net[1];
        double cash = db.totalPersonal();
        long due = card == null ? 0 : db.cardNextDue(card.id);

        // ---- the period: income, spend with and without the card, what is left either way
        // the same card system as every other screen: one hero, then white cards beside it
        page.addView(Ui.hero(this, "باقي من دخلك · بعد السداد", Util.num(afterSettle),
                (period == 0 ? "النهاردة" : "الشهر")
                        + (Math.abs(afterSettle - beforeSettle) > 0.004
                        ? " · قبل السداد " + Util.num(beforeSettle) : "")),
                Rows.blockSmall(this));

        LinearLayout pair = Ui.horizontal(this);
        pair.addView(Ui.statCard(this, "الدخل", Util.num(income), Ui.GREEN, null));
        pair.addView(Ui.spacer(this, 12));
        pair.addView(Ui.statCard(this, "صرفت · بالمديونية", Util.num(split[2]), Ui.RED,
                Math.abs(split[2] - split[0]) > 0.004
                        ? "من غير المديونية " + Util.num(split[0]) : null));
        page.addView(pair, Rows.blockSmall(this));
        page.addView(Ui.muted(this, "المصروف بيتحسب وقت الشراء، مش وقت الدفع. السداد بينقل فلوس، "
                + "مش بيصرف فلوس.", 11.5f), Rows.blockSmall(this));

        // ---- right now: the balance and where it sits
        page.addView(Rows.sectionHead(this, "دلوقتي · مش مربوط بالفترة", null, null));
        LinearLayout bal = Ui.card(this);
        statLine(bal, "فلوسك دلوقتي", cash, cash < 0 ? Ui.RED : Ui.PRIMARY, true);
        for (final Db.Account acc : db.accounts(true)) {
            if (acc.isCard()) continue;
            LinearLayout row = Ui.horizontal(this);
            row.setMinimumHeight(Ui.dp(this, 40));
            row.addView(Ui.text(this, acc.name, 13, Ui.MUTED, false),
                    new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            row.addView(Ui.money(this, acc.balance, 13.5f,
                    acc.balance < 0 ? Ui.RED : Ui.GREEN));
            row.setOnClickListener(x -> go(AccountDetailActivity.class, "account", acc.id));
            Ui.press(row);
            bal.addView(row);
        }
        bal.addView(Ui.muted(this, "الحسابات دي هي اللي بتجمع الرقم اللي فوق. الكارت مش جوّاه.",
                10.5f));
        page.addView(bal, Rows.blockSmall(this));

        // ---- right now: the card and the debts
        LinearLayout owed = Ui.card(this);
        statLine(owed, "عليك للكارت", cardDebt, cardDebt > 0.004 ? Ui.RED : Ui.GREEN, true);
        if (card != null && cardDebt > 0.004) {
            owed.addView(Ui.muted(this, db.cardUnsettledCount(card.id) + " بند مفتوح على "
                    + card.name + (due > 0 ? " · أول استحقاق " + Util.dateShort(due) : ""), 11));
        }
        statLine(owed, "ليا عند الناس", debtsToMe, Ui.GREEN, true);
        statLine(owed, "عليا للناس", debtsOwed, debtsOwed > 0.004 ? Ui.RED : Ui.GREEN, true);
        // the one total of this block: it is a sum of the three lines above, not a new number
        double settledNow = cash - cardDebt - debtsOwed;
        statLine(owed, "لو سددت كل اللي عليك دلوقتي", settledNow,
                settledNow >= 0 ? Ui.GREEN : Ui.RED, true);
        owed.addView(Ui.muted(this, "فلوسك دلوقتي ناقص الكارت والديون اللي عليك. اللي ليك عند "
                + "الناس مش محسوب هنا.", 10.5f));
        page.addView(owed, Rows.blockSmall(this));

        // ---- the movements behind the period figures, carrying no totals of their own
        List<Db.Txn> incomes = new ArrayList<Db.Txn>();
        for (Db.Txn t : all) {
            if ("income".equals(t.kind) && t.accounted && t.deletedTs == 0) incomes.add(t);
        }
        page.addView(Rows.sectionHead(this, "الدخل المسجل", null, null));
        if (incomes.isEmpty()) {
            page.addView(Ui.muted(this, "مفيش دخل مسجل في الفترة دي. لو المرتب لسه متسجلش، "
                    + "سجّله من الرئيسية.", 11.5f), Rows.blockSmall(this));
        }
        for (final Db.Txn t : incomes) {
            page.addView(Rows.txn(this, t, v -> Tabs.txnActions(this, t, this::rebuild)));
        }

        long cardId = card == null ? -1 : card.id;
        List<Db.Txn> out = new ArrayList<Db.Txn>();
        for (Db.Txn t : all) {
            if ("expense".equals(t.kind) && t.accounted && t.countNow && t.deletedTs == 0
                    && t.accountId != cardId) {
                out.add(t);
            }
        }
        page.addView(Rows.sectionHead(this, "المصاريف المدفوعة", null, null));
        if (out.isEmpty()) {
            page.addView(Ui.muted(this, "مفيش مصاريف مدفوعة من حساباتك في الفترة دي.", 11.5f),
                    Rows.blockSmall(this));
        }
        for (final Db.Txn t : out) {
            page.addView(Rows.txn(this, t, v -> Tabs.txnActions(this, t, this::rebuild)));
        }
    }

    /** One labelled figure: the label is the only name that quantity has on this page. */
    private void statLine(LinearLayout box, String label, double value, int color, boolean strong) {
        LinearLayout row = Ui.horizontal(this);
        row.addView(Ui.text(this, label, strong ? 13.5f : 12.5f, strong ? Ui.TEXT : Ui.MUTED,
                strong), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView v = Ui.money(this, value, strong ? 15 : 13.5f, color);
        row.addView(v);
        box.addView(row, Rows.blockSmall(this));
    }
}
