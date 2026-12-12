package com.instinct.masareef;

import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.View;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

/** Contents of the five tabs. */
public final class Tabs {

    private static final long DAY = 24L * 60 * 60 * 1000L;



    /**
     * A date he can change, in the same shape the claim and point dialogs already use: a quiet
     * label and a bordered field that opens the picker. Every dialog that records money carries
     * one, so a payment made days ago lands on the day it happened, not the day he typed it in.
     */
    static void addDateField(final BaseActivity a, LinearLayout box, final long[] holder) {
        box.addView(Ui.text(a, "التاريخ", 13, Ui.MUTED, false), Rows.blockSmall(a));
        final TextView day = Ui.text(a, dateText(holder[0]), 14.5f, Ui.TEXT, true);
        day.setBackground(Ui.roundStroke(Ui.CARD, Ui.LINE, 14, a));
        day.setPadding(Ui.dp(a, 14), Ui.dp(a, 12), Ui.dp(a, 14), Ui.dp(a, 12));
        day.setOnClickListener(v -> a.pickDate(holder[0], ts -> {
            holder[0] = ts;
            day.setText(dateText(ts));
        }));
        box.addView(day, Rows.blockSmall(a));
    }

    /** Day and month, with the year only when it is not this one. */
    static String dateText(long ts) {
        Calendar now = Calendar.getInstance();
        Calendar then = Calendar.getInstance();
        then.setTimeInMillis(ts);
        return now.get(Calendar.YEAR) == then.get(Calendar.YEAR)
                ? Util.date(ts) : Util.dateWithYear(ts);
    }

    private Tabs() {}

    /** How a settlement or payment is allowed to touch the accounts. */
    interface MoneyChoice {
        void onChoice(int mode, Db.Account account);
    }

    // ================================================================= home
    public static void home(final MainActivity a, LinearLayout col) {
        final Db db = Db.get(a);
        long now = System.currentTimeMillis();
        int startDay = db.cycleStartDay();
        long cycStart = Util.cycleStart(now, startDay);
        long cycEnd = Util.cycleEnd(cycStart, startDay);

        final Db.Account card = db.card();

        col.addView(Ui.seg(a, new String[]{"النهاردة", "الشهر"}, Math.min(a.homePeriod, 1), i -> {
            a.homePeriod = i;
            Db.get(a).setSetting("ui_home_period", String.valueOf(i));
            a.refreshTab();
        }), Rows.block(a, 4));

        long from = a.homePeriod == 0 ? Util.startOfDay(now) : cycStart;
        long to = a.homePeriod == 0 ? Util.startOfDay(now) + DAY : cycEnd;
        double[] split = db.spendSplit(from, to);      // [his own accounts, the card, both]
        double pocket = split[0];
        double cardSpend = split[1];
        double income = db.total(from, to, "income");
        // the pair is one income minus one spend: the card is the only difference between them
        double[] net = Maths.netPeriod(income, pocket, cardSpend);
        double afterSettle = net[1];
        double cardDebt = card == null ? 0 : Math.max(0, card.outstanding);

        // One card, two questions. Block one is the month as it stands: a card purchase is debt
        // now, so it does not enter صرفت until it is settled. Block two answers the other
        // question he asks of it: what would be left if he paid the card off today, which is
        // block one's الباقي minus the debt. The card's one control opens block two.
        long due = card == null ? 0 : db.cardNextDue(card.id);
        boolean hasIncome = income > Maths.EPS;
        double debtToSettle = cardDebt;
        // each block is one pair that adds up: what went out plus what is left is the income.
        // Block one takes what actually left him; block two adds the card he would clear today.
        String spentToday = bigFigure(a, split[2]);                 // 2,244
        String leftToday = bigFigure(a, afterSettle);               // 4,056, income minus that
        double spentIfSettled = split[2] + debtToSettle;            // 3,739
        String spentSettled = bigFigure(a, spentIfSettled);
        String leftSettled = bigFigure(a, afterSettle - debtToSettle);   // 2,561
        double todayShare = hasIncome ? split[2] / income : 0;
        double settledShare = hasIncome ? spentIfSettled / income : 0;
        // the second block only exists while there is a debt to answer for: with nothing owed it
        // would repeat block one word for word, so the control goes too
        boolean second = debtToSettle > Maths.EPS;

        LinearLayout summary = Ui.vertical(a);
        summary.setBackground(Ui.round(Ui.SOFT, Ui.RADIUS_LARGE, a));
        summary.setPadding(Ui.dp(a, Ui.PAD_H), Ui.dp(a, Ui.PAD_V), Ui.dp(a, Ui.PAD_H), Ui.dp(a, Ui.PAD_V));

        summary.addView(cardHead(a, null,
                a.homePeriod == 1 ? "دخل الشهر" : "دخل اليوم", bigFigure(a, income)));
        summary.addView(cardSpent(a, spentToday, false), topGap(a, 8));
        summary.addView(cardRest(a, todayShare, leftToday, false, hasIncome), topGap(a, 6));

        if (second && a.homeExpanded) {
            summary.addView(cardDivider(a), topGapHeight(a, 13, 1));
            summary.addView(cardHead(a, "لو سدّدت الكارت", null, null), topGap(a, 9));
            summary.addView(cardSpent(a, spentSettled, true), topGap(a, 8));
            summary.addView(cardRest(a, settledShare, leftSettled, true, hasIncome), topGap(a, 6));
        }
        // the one control, at the bottom left, with room above it
        if (second) summary.addView(cardToggle(a, a.homeExpanded), topGap(a, 14));

        summary.setOnClickListener(v -> openSummary(a));
        Ui.press(summary);
        col.addView(summary, Rows.block(a, 10));

        // What the card still wants, as one red line on the page itself: no bar, no container.
        // This is the shape every unpaid bill, subscription and debt line should take.
        if (cardDebt > 0.004 || due > 0) {
            String line = cardDebt > 0.004 ? "عليك للكارت " + Util.num(cardDebt) : "الكارت مسدد";
            if (due > 0) line += " \u00b7 أول استحقاق " + Util.dateShort(due);
            col.addView(Rows.redLine(a, line), Rows.block(a, 12));
        }

        // What the company owes him, as one quiet line between the card line and the
        // shortcuts. No container, no bar, no fourth tile: it opens the section and stops there.
        double claimsOut = db.claimsOut();
        double claimsIn = db.claimsIn();
        if (claimsOut > 0.004 || claimsIn > 0.004) {
            col.addView(claimsLine(a, claimsOut), Rows.block(a, 10));
        }

        // the salary is real money: if this cycle has none yet, one tap posts it
        if (!db.salaryPosted(cycStart, cycEnd) && db.salary() > 0.004) {
            col.addView(Ui.button(a, "أضف مرتب الشهر " + Util.num(db.salary()),
                    v -> {
                        if (Db.get(a).postSalaryNow()) {
                            a.toast("اتسجل المرتب كدخل");
                        } else {
                            a.toast("المرتب متسجل بالفعل الشهر ده");
                        }
                        a.refreshTab();
                    }), Rows.block(a, 12));
        }

        // shortcut tiles: everything that is not a tab
        LinearLayout hub = Ui.horizontal(a);
        hub.addView(Ui.hubTile(a, IconView.WALLET, "الحسابات", 0,
                v -> a.go(AccountsActivity.class)));
        hub.addView(Ui.spacer(a, 10));
        hub.addView(Ui.hubTile(a, IconView.LIST, "المصاريف", 0,
                v -> a.go(ExpensesActivity.class)));
        hub.addView(Ui.spacer(a, 10));
        hub.addView(Ui.hubTile(a, IconView.CHART, "التقارير", 0,
                v -> a.go(ReportsActivity.class)));
        col.addView(hub, Rows.block(a, 12));

        // budgets, when he has set any
        List<Object[]> budgets = db.budgets();
        if (!budgets.isEmpty()) {
            col.addView(Rows.sectionHead(a, "الميزانيات", null, null));
            for (Object[] b : budgets) {
                long catId = (Long) b[1];
                double cap = (Double) b[2];
                double used = db.spentInCategory(catId, cycStart, cycEnd);
                double left = cap - used;
                LinearLayout box = Ui.card(a);
                LinearLayout head = Ui.horizontal(a);
                head.addView(Ui.text(a, String.valueOf(b[3]), 13.5f, Ui.TEXT, true));
                View sp = new View(a);
                head.addView(sp, new LinearLayout.LayoutParams(0, 1, 1f));
                head.addView(Ui.text(a, left >= 0 ? "فاضل " + Util.num(left) : "زيادة " + Util.num(-left),
                        12.5f, left >= 0 ? Ui.MUTED : Ui.RED, true));
                box.addView(head);
                box.addView(Ui.progress(a, cap > 0 ? used / cap : 0,
                        left >= 0 ? Ui.PRIMARY : Ui.RED, 7), Rows.blockSmall(a));
                col.addView(box, Rows.blockSmall(a));
            }
        }

        col.addView(Rows.sectionHead(a, "آخر الحركات", null, null));
        List<Db.Txn> recent = db.txns(0, 6);
        if (recent.isEmpty()) {
            LinearLayout e = Ui.card(a);
            e.addView(Ui.muted(a, "مفيش حركات لسه. ابدأ بأول مصروف من الزرار اللي في النص."));
            col.addView(e, Rows.blockSmall(a));
        }
        for (final Db.Txn t : recent) {
            col.addView(Rows.txn(a, t, v -> txnActions(a, t)));
        }
    }

    /** The one home line for company claims: what is out, and how long the oldest has waited. */
    private static LinearLayout claimsLine(final MainActivity a, double out) {
        long oldest = Db.get(a).oldestWaiting();
        LinearLayout row = Ui.horizontal(a);
        row.setMinimumHeight(Ui.dp(a, 44));
        row.setPadding(Ui.dp(a, 6), Ui.dp(a, 6), Ui.dp(a, 6), Ui.dp(a, 6));
        row.addView(Ui.text(a, "ليا عند الشركة", 13, Ui.MUTED, false));
        TextView figure = Ui.text(a, Util.num(out), 15, Ui.TEXT, true);
        Ui.ltr(figure);
        LinearLayout.LayoutParams fp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        fp.rightMargin = Ui.dp(a, 6);
        row.addView(figure, fp);
        if (oldest > 0) {
            row.addView(Ui.text(a, "\u00b7 أقدم بند "
                    + Maths.ageDays(oldest, System.currentTimeMillis()) + " يوم", 11.5f,
                    Ui.FAINT, false));
        }
        View sp = new View(a);
        row.addView(sp, new LinearLayout.LayoutParams(0, 1, 1f));
        LinearLayout.LayoutParams chp = new LinearLayout.LayoutParams(
                Ui.dp(a, 8), Ui.dp(a, 13));
        chp.rightMargin = Ui.dp(a, 6);
        row.addView(new Chevron(a, Ui.FAINT), chp);
        row.setOnClickListener(v -> a.go(ClaimsActivity.class));
        Ui.press(row);
        return row;
    }

    // ================================================================= credit card
    public static void card(final MainActivity a, LinearLayout col) {
        final Db db = Db.get(a);
        final Db.Account card = db.card();
        if (card == null) {
            LinearLayout e = Ui.card(a);
            e.addView(Ui.text(a, "مفيش كارت مسجل", 15, Ui.TEXT, true));
            e.addView(Ui.muted(a, "ضيف الكارت وحدّه، وبعدها كل مصروف عليه يبقى بند لوحده."));
            col.addView(e);
            col.addView(Ui.button(a, "+ إضافة كارت", v -> editCard(a, null)));
            return;
        }

        double available = Math.max(0, card.limit - card.outstanding);
        int openCount = db.cardUnsettledCount(card.id);
        long nextDue = db.cardNextDue(card.id);

        LinearLayout head = Ui.card(a);
        LinearLayout top = Ui.horizontal(a);
        top.addView(Ui.muted(a, "المديونية الحالية"));
        View sp = new View(a);
        top.addView(sp, new LinearLayout.LayoutParams(0, 1, 1f));
        top.addView(Ui.pill(a, openCount + " بنود مفتوحة", Ui.SEG, Ui.MUTED));
        head.addView(top);
        head.addView(Ui.money(a, card.outstanding, 30, card.outstanding > 0 ? Ui.RED : Ui.GREEN));
        if (card.limit > 0) {
            head.addView(Ui.progress(a, card.outstanding / card.limit, Ui.RED, 8),
                    Rows.blockSmall(a));
            head.addView(Ui.text(a, "الحد " + Util.num(card.limit), 12, Ui.MUTED, false),
                    Rows.blockSmall(a));
        } else {
            head.addView(Ui.muted(a, "محددتش حد للكارت، فمفيش متاح يتحسب.", 11.5f),
                    Rows.blockSmall(a));
        }
        col.addView(head, Rows.blockSmall(a));

        if (nextDue > 0) {
            LinearLayout due = Ui.horizontal(a);
            due.setBackground(Ui.round(Ui.SOFT, 18, a));
            due.setPadding(Ui.dp(a, 14), Ui.dp(a, 12), Ui.dp(a, 14), Ui.dp(a, 12));
            LinearLayout dcol = Ui.vertical(a);
            dcol.addView(Ui.text(a, "الاستحقاق " + Util.dateShort(nextDue), 13.5f, Ui.PRIMARY, true));
            dcol.addView(Ui.text(a, Util.dueLabel(nextDue) + " · " + Credit.ruleText(), 11, Ui.MUTED, false));
            due.addView(dcol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            col.addView(due, Rows.blockSmall(a));
        }

        // One primary action, then one lighter one under it, 8dp apart, same insets as the cards
        // below. Editing the card is rare, so it lives in the header as an icon.
        col.addView(Ui.button(a, "سداد الكارت", v -> settlePart(a, card)), Rows.block(a, 0));
        col.addView(Ui.softButton(a, "+ مصروف على الكارت", v -> startAddExpense(a, card)),
                Rows.block(a, 8));

        col.addView(Rows.sectionHead(a, "بنود الكارت", null, null));
        List<Db.Txn> items = db.cardItems(card.id);
        if (items.isEmpty()) {
            LinearLayout e = Ui.card(a);
            e.addView(Ui.muted(a, "مفيش مصاريف على الكارت لسه."));
            col.addView(e, Rows.blockSmall(a));
        }
        for (final Db.Txn t : items) {
            col.addView(Rows.cardItem(a, t, v -> cardItemActions(a, card, t)));
        }

        // The opening balance is a number he enters himself, never a leftover we compute.
        // With a figure it is a normal card row; at zero it is one quiet line, so an empty
        // opening never looks like debt. Either way a tap opens the sheet that sets or zeroes it.
        final double opening = Math.max(0, card.openingOpen);
        if (opening > 0.5) {
            LinearLayout rowBox = Ui.card(a);
            rowBox.addView(Ui.text(a, "رصيد افتتاحي", 13.5f, Ui.TEXT, true));
            rowBox.addView(Ui.muted(a, "مديونية كانت على الكارت قبل ما تبدأ تسجل. مش مربوطة بمصروف."));
            LinearLayout openRow = Ui.horizontal(a);
            openRow.addView(Ui.money(a, opening, 16, Ui.RED),
                    new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            openRow.addView(Ui.text(a, "تعديل", 13, Ui.PRIMARY, true));
            rowBox.addView(openRow, Rows.blockSmall(a));
            rowBox.setOnClickListener(v -> editOpening(a, card));
            Ui.press(rowBox);
            col.addView(rowBox, Rows.block(a, 10));
        } else {
            LinearLayout quiet = Ui.horizontal(a);
            quiet.setPadding(Ui.dp(a, 4), Ui.dp(a, 4), Ui.dp(a, 4), Ui.dp(a, 4));
            quiet.addView(Ui.muted(a, "رصيد افتتاحي: مفيش. ضيفه لو الكارت كان عليه مديونية قديمة.",
                    11.5f), new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            quiet.setOnClickListener(v -> editOpening(a, card));
            Ui.press(quiet);
            col.addView(quiet, Rows.block(a, 8));
        }
    }

    /**
     * One line of the bills summary: the words on the right, the figure that belongs to them on
     * the left. The figure carries its currency, so the words never have to say "جنيه" twice.
     */
    private static LinearLayout sentenceLine(MainActivity a, String words, double value, int figColor) {
        LinearLayout row = Ui.horizontal(a);
        row.addView(Ui.text(a, words, 11.5f, Ui.MUTED, false));
        row.addView(new View(a), new LinearLayout.LayoutParams(0, 1, 1f));
        TextView v = Ui.text(a, Util.num(value) + " " + Db.get(a).currency(), 19f, figColor, true);
        v.setTypeface(Ui.face(a, true));
        v.setMaxLines(1);
        Ui.ltr(v);
        row.addView(v);
        return row;
    }

    /** His own starting debt on the card: type it, change it, or zero it. */
    private static void editOpening(final MainActivity a, final Db.Account card) {
        LinearLayout box = Ui.vertical(a);
        box.setPadding(Ui.dp(a, 18), Ui.dp(a, 8), Ui.dp(a, 18), 0);
        final EditText amt = a.input("الرصيد الافتتاحي (صفر لو مفيش)", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        amt.setText(card.openingOpen > 0.5 ? String.valueOf((long) card.openingOpen) : "");
        box.addView(amt);
        box.addView(Ui.muted(a, "ده رقم بتكتبه انت. مش بيتحسب من المصاريف، ومش بيظهر "
                + "إلا لما تكتبه."), Rows.blockSmall(a));
        new AlertDialog.Builder(a).setTitle("الرصيد الافتتاحي")
                .setView(box)
                .setPositiveButton("حفظ", (d, w) -> {
                    double v = Util.parseAmount(amt.getText().toString());
                    if (Double.isNaN(v) || v < 0) v = 0;
                    Db.get(a).setCardOpening(card.id, v);
                    a.refreshTab();
                })
                .setNegativeButton("إلغاء", null).show();
    }


    /** One card item: the day it was paid, then where the money came from. */
    private static void settleItem(final MainActivity a, final Db.Txn t) {
        final long[] when = {System.currentTimeMillis()};
        LinearLayout box = Ui.vertical(a);
        box.setPadding(Ui.dp(a, 18), Ui.dp(a, 8), Ui.dp(a, 18), 0);
        addDateField(a, box, when);
        final AlertDialog dlg = new AlertDialog.Builder(a)
                .setTitle("سداد البند " + Util.numLtr(t.amount - t.paid))
                .setView(box)
                .setPositiveButton("التالي", null)
                .setNegativeButton("إلغاء", null)
                .create();
        dlg.setOnShowListener(x -> dlg.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(v -> {
                    final long whenTs = when[0];
                    dlg.dismiss();
                    pickMoney(a, "سداد البند " + Util.numLtr(t.amount - t.paid), OUT, true, false,
                            (mode, acc) -> {
                                boolean ok = Db.get(a).settleCardItem(t.id,
                                        mode == 2 || acc == null ? 0 : acc.id, whenTs, mode);
                                a.toast(ok ? "تم سداد البند" : "البند مسدد بالفعل");
                                a.refreshTab();
                            });
                }));
        dlg.show();
    }

    private static void cardItemActions(final MainActivity a, final Db.Account card, final Db.Txn t) {
        final Db db = Db.get(a);
        String title = t.note.length() > 0 ? t.note
                : (t.category.length() > 0 ? t.category : "بند كارت");
        String[] opts = t.settled
                ? new String[]{"تعديل البند", "حذف البند"}
                : new String[]{"سداد البند (كلي أو جزئي)", "تعديل البند", "حذف البند"};
        Ui.sheet(a, title + " \u00b7 " + Util.numLtr(t.amount - t.paid), opts, which -> {
                    if (!t.settled && which == 0) {
                        settleItem(a, t);
                    } else if (which == (t.settled ? 0 : 1)) {
                        a.go(AddExpenseActivity.class, "txn", t.id);
                    } else {
                        a.confirm("حذف البند", "هيتشال من الكارت ومن المديونية. متأكد؟", () -> {
                            db.deleteTxn(t.id);
                            a.refreshTab();
                            Undo.show(a, "اتشال البند", () -> {
                                Db.get(a).restoreTxn(t.id);
                                a.refreshTab();
                            });
                        });
                    }
                });
    }

    /** Half of a row: fixed weight, so two buttons always split it evenly and never wrap. */
    private static LinearLayout.LayoutParams halfSlot(MainActivity a, boolean first) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        p.topMargin = Ui.dp(a, 10);
        if (first) p.leftMargin = Ui.dp(a, 4);
        else p.rightMargin = Ui.dp(a, 4);
        return p;
    }

    /** Records a purchase straight onto the card, so the card page is not a dead end. */
    private static void startAddExpense(MainActivity a, Db.Account card) {
        android.content.Intent i = new android.content.Intent(a, AddExpenseActivity.class);
        i.putExtra("account", card.id);
        a.startActivity(i);
    }

    /** Pay part of the card debt: the amount he types comes off the oldest items first. */
    private static void settlePart(final MainActivity a, final Db.Account card) {
        final Db db = Db.get(a);
        if (card.outstanding <= 0) {
            a.toast("مفيش مديونية على الكارت");
            return;
        }
        final EditText amount = a.input("المبلغ اللي هتدفعه", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        amount.setText(Util.num(card.outstanding).replace(",", ""));
        LinearLayout box = Ui.vertical(a);
        box.setPadding(Ui.dp(a, 18), Ui.dp(a, 8), Ui.dp(a, 18), 0);
        box.addView(amount);
        box.addView(Ui.muted(a, "المبلغ ده كامل المتبقي. غيّره لو هتدفع جزء بس."),
                Rows.blockSmall(a));
        final long[] when = {System.currentTimeMillis()};
        addDateField(a, box, when);
        // the reason stays in the sheet, so he can correct the number without starting again
        final TextView err = Ui.text(a, "", 12.5f, Ui.RED, false);
        err.setVisibility(View.GONE);
        box.addView(err, Rows.blockSmall(a));
        final AlertDialog sheet = new AlertDialog.Builder(a)
                .setTitle("سداد · المتبقي " + Util.numLtr(card.outstanding))
                .setView(box)
                .setPositiveButton("التالي", null)
                .setNegativeButton("إلغاء", null)
                .create();
        sheet.show();
        sheet.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(w -> {
                    double amt = Util.parseAmount(amount.getText().toString());
                    if (Double.isNaN(amt) || amt <= 0) {
                        err.setText("اكتب مبلغ صحيح");
                        err.setVisibility(View.VISIBLE);
                        return;
                    }
                    if (amt > card.outstanding + Maths.EPS) {
                        err.setText("أكبر من المديونية (" + Util.num(card.outstanding) + ")");
                        err.setVisibility(View.VISIBLE);
                        return;
                    }
                    sheet.dismiss();
                    final double pay = amt;
                    pickMoney(a, "سداد " + Util.numLtr(pay), OUT, true, false, (mode, acc) -> {
                        if (mode != 2 && acc != null && acc.balance < pay) {
                            a.alert("الرصيد مش كفاية", "الرصيد في " + acc.name + " أقل من "
                                    + Util.num(pay) + ". اختار حساب تاني أو قلّل المبلغ.",
                                    "اختار تاني", () -> settlePart(a, card));
                            return;
                        }
                        double paid = Db.get(a).settleCard(card.id, mode == 2 || acc == null ? 0 : acc.id,
                                pay, when[0], mode);
                        a.toast("اتسدد " + Util.num(paid)
                                + " · فاضل " + Util.num(Db.get(a).account(card.id).outstanding));
                        a.refreshTab();
                    });
        });
    }

    /** The card screen's header action: edit the card itself. */
    static void editCardFromHeader(MainActivity a) {
        editCard(a, Db.get(a).card());
    }

    private static void editCard(final MainActivity a, final Db.Account card) {
        LinearLayout box = Ui.vertical(a);
        box.setPadding(Ui.dp(a, 18), Ui.dp(a, 8), Ui.dp(a, 18), 0);
        final EditText name = a.input("اسم الكارت", InputType.TYPE_CLASS_TEXT);
        final EditText limit = a.input("الحد", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        final EditText out = a.input("رصيد افتتاحي (اختياري)", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        if (card != null) {
            name.setText(card.name);
            limit.setText(String.valueOf((long) card.limit));
            out.setText(card.openingOpen > 0.5 ? String.valueOf((long) card.openingOpen) : "");
        } else {
            name.setText("كريدت كارد");
        }
        box.addView(name);
        box.addView(limit);
        box.addView(out);
        new AlertDialog.Builder(a).setTitle(card == null ? "كارت جديد" : "تعديل الكارت")
                .setView(box)
                .setPositiveButton("حفظ", (d, w) -> {
                    String n = name.getText().toString().trim();
                    if (n.length() == 0) n = "كريدت كارد";
                    double l = Util.parseAmount(limit.getText().toString());
                    double o = Util.parseAmount(out.getText().toString());
                    if (Double.isNaN(l)) l = 0;
                    if (Double.isNaN(o)) o = 0;
                    if (card == null) {
                        Db.get(a).addAccount(n, "card", 0, l, o);
                    } else {
                        // keep the stored base and let setCardOpening translate what is still owed
                        Db.get(a).updateAccount(card.id, n, card.balance, l, card.opening);
                        Db.get(a).setCardOpening(card.id, o);
                    }
                    a.refreshTab();
                })
                .setNegativeButton("إلغاء", null).show();
    }

    // ================================================================= debts
    public static void debts(final MainActivity a, LinearLayout col) {
        final Db db = Db.get(a);
        // فلوس is this page's own content, so it sits first, on the right; نقط is its second face
        final boolean points = "points".equals(a.debtMode);
        col.addView(Ui.seg(a, new String[]{"فلوس", "نقط"}, points ? 1 : 0, i -> {
            a.debtMode = i == 1 ? "points" : "cash";
            a.refreshTab();
        }), Rows.block(a, 4));
        if (points) {
            pointsPage(a, col, db);
            return;
        }
        double owedToMe = db.debtsTotal("in", true);
        double iOwe = db.debtsTotal("out", true);
        // what the company owes him back is money owed to him, so it counts inside ليا and
        // appears as a row in that side's list, not as a third block of its own
        double company = db.claimsOut();

        // Two cards of equal weight: what he is owed on the right, what he owes on the left.
        // Tapping one switches the list under them. A zero in a card this size is honest; the
        // half-screen hero it replaces gave a zero the same room as a real debt.
        final boolean watchIn = "in".equals(a.debtDir);
        LinearLayout pair = Ui.horizontal(a);
        pair.addView(debtCard(a, "in", "مستحق ليّ", owedToMe + company, watchIn),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        pair.addView(Ui.spacer(a, 10));
        pair.addView(debtCard(a, "out", "مستحق عليّا", iOwe, !watchIn),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        col.addView(pair, Rows.block(a, 4));

        List<Db.Debt> list = db.debts(a.debtDir);
        if (watchIn) {
            // the company sits at the top of the side it belongs to
            col.addView(claimsEntry(a), Rows.blockSmall(a));
        } else if (list.isEmpty()) {
            LinearLayout e = Ui.card(a);
            e.addView(Ui.muted(a, "مفيش ديون مسجلة في القسم ده."));
            col.addView(e, Rows.blockSmall(a));
        }
        for (final Db.Debt d : list) {
            col.addView(Rows.debt(a, d, v -> debtActions(a, d)));
        }
        col.addView(Ui.muted(a, "هيوصلك تنبيه قبل ميعاد كل دين بـ "
                + Reminders.debtLeadDays(a) + " يوم، وتقدر تغيّرها من الإعدادات.", 11),
                Rows.block(a));
    }

    /** The company, as one more row in the side it belongs to: name, figure, and a way in. */
    static LinearLayout claimsEntry(final MainActivity a) {
        final Db db = Db.get(a);
        LinearLayout box = Ui.card(a);
        box.setPadding(Ui.dp(a, 16), Ui.dp(a, 14), Ui.dp(a, 16), Ui.dp(a, 14));
        LinearLayout line = Ui.horizontal(a);
        line.addView(Ui.text(a, "ليا عند الشركة", 14.5f, Ui.TEXT, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView figure = Ui.text(a, Util.num(db.claimsOut()), 15, Ui.TEXT, true);
        Ui.ltr(figure);
        LinearLayout.LayoutParams chp = new LinearLayout.LayoutParams(
                Ui.dp(a, 8), Ui.dp(a, 13));
        chp.rightMargin = Ui.dp(a, 4);
        line.addView(figure);
        line.addView(new Chevron(a, Ui.FAINT), chp);
        box.addView(line);
        box.setOnClickListener(v -> a.go(ClaimsActivity.class));
        Ui.press(box);
        return box;
    }

    /** One side of the debts as a small card: its name and its figure, and it switches the list. */
    private static LinearLayout debtCard(final MainActivity a, final String dir, String label,
                                         double value, boolean selected) {
        LinearLayout box = Ui.card(a);
        box.setPadding(Ui.dp(a, Ui.PAD_H), Ui.dp(a, Ui.PAD_V), Ui.dp(a, Ui.PAD_H), Ui.dp(a, Ui.PAD_V));
        // the rule, not decoration: what is owed to him is green, what he owes is red, and the
        // person rows stay white so the two levels never read as the same thing. The side being
        // shown carries a border instead of a colour of its own.
        final boolean incoming = "in".equals(dir);
        final int tint = incoming ? Ui.GREEN_SOFT : Ui.RED_SOFT;
        final int ink = incoming ? Ui.GREEN : Ui.RED;
        box.setBackground(selected
                ? Ui.roundStroke(tint, ink, Ui.RADIUS_CARD, a)
                : Ui.round(tint, Ui.RADIUS_CARD, a));
        box.addView(Ui.text(a, label, 12.5f, ink, true));
        // a zero is not money going anywhere, so the figure stays neutral at zero
        TextView figure = Ui.text(a, Util.num(value), 20, value != 0 ? ink : Ui.TEXT, true);
        figure.setPadding(0, Ui.dp(a, 4), 0, 0);
        Ui.ltr(figure);
        box.addView(figure);
        box.setOnClickListener(v -> {
            a.debtDir = dir;
            a.refreshTab();
        });
        Ui.press(box);
        return box;
    }

    private static void debtActions(final MainActivity a, final Db.Debt d) {
        String[] opts = {d.done ? "إرجاع كغير مسدد" : "سداد (كلي أو جزئي)", "تعديل", "حذف"};
        Ui.sheet(a, d.person, opts, which -> {
            if (which == 0) {
                if (d.done) {
                    Db.get(a).setDebtDone(d.id, false);
                    a.refreshTab();
                } else {
                    markPaid(a, d);
                }
            } else if (which == 1) {
                editDebt(a, d);
            } else {
                a.confirm("حذف الدين", "هيتشال خالص من السجل. متأكد؟", () -> {
                    final Db db = Db.get(a);
                    final List<Db.Txn> settlements = db.debtSettlements(d.id);
                    db.deleteDebt(d.id);
                    Reminders.scheduleDebts(a);
                    a.refreshTab();
                    if (!settlements.isEmpty()) {
                        a.confirm("فيه سدادات متسجلة", "الدين ده عليه "
                                + settlements.size() + " حركة سداد. أشيلها كمان؟", () -> {
                                    for (Db.Txn t : settlements) db.deleteTxn(t.id);
                                    a.toast("اتشالت");
                                    a.refreshTab();
                                });
                    }
                });
            }
        });
    }

    /** The big figures only: the currency there when he turns it on in settings. */
    private static String bigFigure(MainActivity a, double v) {
        Db db = Db.get(a);
        return "1".equals(db.setting("currency_big", "0"))
                ? Util.num(v) + " " + db.currency() : Util.num(v);
    }

    /** A figure has to stay one line: shrink it rather than wrap or clip. */
    private static float figureSize(String value, float big, float small) {
        int n = value.length();
        if (n <= 7) return big;
        if (n <= 9) return big - 3;
        if (n <= 11) return small;
        return small - 2;
    }

    /**
     * A block's name at the left edge, and for the first block the income at the right edge of
     * the same line. The label follows the tab: دخل اليوم on today, دخل الشهر on the month.
     */
    private static LinearLayout cardHead(MainActivity a, String block, String incomeLabel,
                                         String incomeValue) {
        LinearLayout row = Ui.horizontal(a);
        if (incomeLabel != null) {
            LinearLayout inc = Ui.horizontal(a);
            inc.addView(Ui.text(a, incomeLabel, 11.5f, Ui.ON_SOFT_MID, false));
            TextView v = Ui.text(a, incomeValue, 13f, Ui.ON_SOFT, true);
            v.setMaxLines(1);
            Ui.ltr(v);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMarginStart(Ui.dp(a, 6));
            inc.addView(v, lp);
            row.addView(inc);
        }
        // a spacer, not a weight on the label: the block's name then sits on the far edge
        row.addView(new View(a), new LinearLayout.LayoutParams(0, Ui.dp(a, 1), 1f));
        if (block != null) row.addView(Ui.text(a, block, 11f, Ui.ON_SOFT_MID, false));
        return row;
    }

    /** صرفت and its figure as one pair at the right edge: the label beside its number, no gap. */
    private static LinearLayout cardSpent(MainActivity a, String value, boolean quiet) {
        LinearLayout row = Ui.horizontal(a);
        row.addView(cardStat(a, "صرفت", value,
                quiet ? Ui.ON_SOFT_FAINT : Ui.ON_SOFT_DIM,
                quiet ? Ui.ON_SOFT_DIM : Ui.ON_SOFT));
        return row;
    }

    /**
     * What is left, small, beside the block's bar. The caption takes its own width and the bar
     * takes the rest, which is what makes the bar shorter than the card instead of a full line.
     */
    private static LinearLayout cardRest(MainActivity a, double fraction, String value,
                                         boolean quiet, boolean hasIncome) {
        LinearLayout row = Ui.horizontal(a);
        if (hasIncome) {
            FrameLayout bar = cardBar(a, fraction, quiet);
            LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(0, Ui.dp(a, 12), 1f);
            bp.setMarginEnd(Ui.dp(a, 14));
            row.addView(bar, bp);
        } else {
            // no income, no share: an empty track beside a real spend would say "nothing went out"
            row.addView(new View(a), new LinearLayout.LayoutParams(0, Ui.dp(a, 1), 1f));
        }
        LinearLayout cap = Ui.horizontal(a);
        TextView lbl = Ui.text(a, "الباقي", 12.5f,
                quiet ? Ui.ON_SOFT_FAINT : Ui.ON_SOFT_MID, false);
        // the second most important figure on the card: it must not read quieter than the
        // percentage inside the bar, which stays at 10sp
        TextView v = Ui.text(a, value, 17f, quiet ? Ui.ON_SOFT_DIM : Ui.ON_SOFT, true);
        v.setMaxLines(1);
        Ui.ltr(v);
        cap.addView(lbl);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMarginStart(Ui.dp(a, 4));
        cap.addView(v, lp);
        row.addView(cap);
        return row;
    }

    /**
     * The card's one control: bottom left, on its own row, carrying the second block's name when
     * that block is closed and the chevron alone when it is open. The name is not repeated there
     * once open, because the block above already says it.
     */
    private static LinearLayout cardToggle(MainActivity a, final boolean open) {
        LinearLayout row = Ui.horizontal(a);
        // END in a right-to-left row is the left edge
        row.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        row.setPadding(0, Ui.dp(a, 5), 0, Ui.dp(a, 5));
        row.addView(Ui.text(a, open ? "اقفل" : "لو سدّدت الكارت", 11f, Ui.ON_SOFT_MID, false));
        Chev ch = new Chev(a, open, Ui.ON_SOFT_FAINT);
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cp.setMarginStart(Ui.dp(a, 8));
        row.addView(ch, cp);
        row.setOnClickListener(v -> {
            a.homeExpanded = !open;
            a.refreshTab();
        });
        Ui.press(row);
        return row;
    }

    private static LinearLayout cardStat(MainActivity a, String label, String value,
                                         int labelColor, int valueColor) {
        LinearLayout group = Ui.horizontal(a);
        group.setGravity(android.view.Gravity.TOP);
        TextView lbl = Ui.text(a, label, 11.5f, labelColor, false);
        TextView v = Ui.text(a, value, figureSize(value, 22f, 18f), valueColor, true);
        v.setMaxLines(1);
        v.setTypeface(Ui.face(a, true));
        Ui.ltr(v);
        group.addView(lbl);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMarginStart(Ui.dp(a, 6));
        group.addView(v, lp);
        // sit the label's baseline on the figure's baseline, whatever the two text sizes are
        float drop = (-v.getPaint().ascent()) - (-lbl.getPaint().ascent());
        lbl.setPadding(0, Math.max(0, Math.round(drop)), 0, 0);
        return group;
    }

    /**
     * One block's bar: the share of the income that went out, as a plain number on the fill at
     * the right end where the fill starts. A share too small to hold the number in ink flips the
     * number to the pale tone, so it never sits accent-on-track.
     */
    private static FrameLayout cardBar(MainActivity a, double fraction, boolean quiet) {
        double f = Math.max(0, Math.min(1, fraction));
        FrameLayout box = new FrameLayout(a);
        int fill = quiet ? (0xB0000000 | (Ui.ON_SOFT_BAR & 0x00FFFFFF)) : Ui.ON_SOFT_BAR;
        box.addView(Ui.progress(a, f, fill, Ui.ON_SOFT_TRACK, 12f), new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(a, 12)));
        // a share that rounds to nothing is not printed: "0%" beside a real spend is a lie, and
        // the pale number would sit on the pale track where it cannot be read
        if (Math.round(f * 100) < 1 || fraction > 1.0 + 1e-9) return box;
        TextView t = Ui.text(a, Math.round(f * 100) + "%", 10f,
                f >= 0.25 ? Ui.ON_SOFT_BAR_INK : Ui.ON_SOFT_BAR_INK_PALE, true);
        t.setMaxLines(1);
        // the number sits inside the 12dp bar, so it may not carry a paragraph's line spacing
        t.setLineSpacing(0, 1f);
        t.setIncludeFontPadding(false);
        Ui.ltr(t);
        FrameLayout.LayoutParams tp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tp.gravity = android.view.Gravity.RIGHT | android.view.Gravity.CENTER_VERTICAL;
        tp.rightMargin = Ui.dp(a, 7);
        box.addView(t, tp);
        return box;
    }

    /**
     * The hairline between the two blocks: one pixel, the card's own colour at 18%. It carries no
     * size of its own; the caller gives it one. A bare View added WRAP_CONTENT takes the whole
     * remaining height of its parent, which on a short page (a fresh install) is the rest of the
     * screen, and it then crushes every sibling after it to nothing.
     */
    private static View cardDivider(MainActivity a) {
        View v = new View(a);
        v.setBackgroundColor(Ui.ON_SOFT_RULE);
        return v;
    }

    /** Space above a child of a fixed height. A bare View must never be given WRAP_CONTENT. */
    private static LinearLayout.LayoutParams topGapHeight(MainActivity a, int topDp, int heightDp) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, Ui.dp(a, heightDp)));
        p.topMargin = Ui.dp(a, topDp);
        return p;
    }

    /** The home card separates its groups with space, not with lines. */
    private static LinearLayout.LayoutParams topGap(MainActivity a, int dp) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.topMargin = Ui.dp(a, dp);
        return p;
    }

    /** The home card's one door: the summary page. */
    static void openSummary(MainActivity a) {
        a.startActivity(new android.content.Intent(a, IncomeDetailActivity.class));
    }

    /** Where an item stands, in his words. The list and the item page read the same words. */
    static String claimStateText(Context c, Db.Claim k) {
        Db db = Db.get(c);
        if (k.isSettled()) {
            return "نزلت " + Util.dateShort(k.settledTs > 0 ? k.settledTs : k.createdTs);
        }
        if (k.isPaid()) {
            if ("waiting".equals(k.state)) {
                int waited = Maths.ageDays(k.submittedTs, System.currentTimeMillis());
                String out = "قدمت ومستني" + (waited >= 1 ? " " + waited + " يوم" : "");
                if (waited > db.claimUsualDays()) out += " · عدّى المعتاد";
                return out;
            }
            return "لسه هقدم الورق";
        }
        return "مستني تنزل";
    }

    /** فاتورة or كشف: the only two papers a receipt can be. */
    static String receiptKindText(String kind) {
        return Db.KIND_VISIT.equals(kind) ? "كشف" : "فاتورة";
    }

    /** A count of days in the words that number asks for. */
    static String daysWord(int n) {
        if (n == 1) return "يوم";
        if (n == 2) return "يومين";
        if (n >= 3 && n <= 10) return n + " أيام";
        return n + " يوم";
    }

    /**
     * The date under a list item, and where the item stands: the day the paperwork went in and
     * how far into the usual wait it is, or the day it was recorded when nothing has gone in
     * yet. The wait counts from submission, never from the day he typed the item.
     */
    static String claimWhenText(Context c, Db.Claim k) {
        Db db = Db.get(c);
        if (k.isSettled()) {
            return "نزلت " + Util.dateShort(k.settledTs > 0 ? k.settledTs : k.createdTs);
        }
        if (k.isPaid()) {
            if ("waiting".equals(k.state)) {
                int n = Maths.ageDays(k.submittedTs, System.currentTimeMillis());
                int usual = db.claimUsualDays();
                if (n > usual) {
                    return "قدمت " + Util.dateShort(k.submittedTs)
                            + " · عدّى المعتاد بـ " + daysWord(n - usual);
                }
                return "قدمت " + Util.dateShort(k.submittedTs)
                        + " · يوم " + Math.max(1, n) + " من " + usual;
            }
            return "اتسجل " + Util.dateShort(k.createdTs) + " · لسه هقدم الورق";
        }
        int n = Maths.ageDays(k.createdTs, System.currentTimeMillis());
        if (n == 0) return "سجلت النهاردة";
        return "سجلت " + Util.dateShort(k.createdTs) + " · بقاله " + daysWord(n);
    }

    /** The money arrived: the day it landed, then the account it landed in. */
    static void settleClaimDialog(final BaseActivity a, final Db.Claim k, final Runnable done) {
        final Db db = Db.get(a);
        final List<Db.Account> accs = new ArrayList<Db.Account>(db.accounts(true));
        if (accs.isEmpty()) {
            a.toast("ضيف حساب شخصي الأول");
            return;
        }
        for (int i = 0; i < accs.size(); i++) {
            if (accs.get(i).id == k.accountId && i > 0) {
                accs.add(0, accs.remove(i));
                break;
            }
        }
        final long[] when = {System.currentTimeMillis()};
        LinearLayout box = Ui.vertical(a);
        box.setPadding(Ui.dp(a, 18), Ui.dp(a, 8), Ui.dp(a, 18), 0);
        addDateField(a, box, when);
        box.addView(Ui.text(a, "نزلت في حساب", 13, Ui.MUTED, false), Rows.blockSmall(a));
        final AlertDialog[] dlg = new AlertDialog[1];
        for (final Db.Account acc : accs) {
            TextView row = Ui.text(a, payLabel(acc, false), 14.5f, Ui.TEXT, true);
            row.setBackground(Ui.roundStroke(Ui.CARD, Ui.LINE, 14, a));
            row.setPadding(Ui.dp(a, 14), Ui.dp(a, 12), Ui.dp(a, 14), Ui.dp(a, 12));
            row.setOnClickListener(v -> {
                Db.get(a).settleClaim(k.id, acc.id, when[0]);
                a.toast("اتقفل · " + Util.num(k.amount) + " نزلت " + acc.name);
                if (dlg[0] != null) dlg[0].dismiss();
                if (done != null) done.run();
            });
            box.addView(row, Rows.blockSmall(a));
        }
        android.widget.ScrollView sc = new android.widget.ScrollView(a);
        sc.addView(box);
        dlg[0] = new AlertDialog.Builder(a)
                .setTitle("الفلوس نزلت فين؟")
                .setView(sc)
                .setNegativeButton("إلغاء", null)
                .create();
        dlg[0].show();
    }

    /** Removing an item takes its receipts and every money row they own with it. */
    static void deleteClaimDialog(final BaseActivity a, final Db.Claim k, final Runnable done) {
        Db db = Db.get(a);
        String where = "";
        if (k.isPaid()) {
            // an item born with its first receipt has no account of its own: the receipts know
            long srcId = k.accountId;
            if (srcId <= 0) {
                for (Long id : db.claimSources(k.id).keySet()) {
                    srcId = id;
                    break;
                }
            }
            Db.Account acc = srcId > 0 ? db.account(srcId) : null;
            where = "المبلغ هيرجع " + (acc == null ? "للحساب اللي اتدفع منه" : "لـ" + acc.name)
                    + " زي ما لو قفلته. ";
        }
        new AlertDialog.Builder(a)
                .setTitle("حذف البند")
                .setMessage(where + "البند وكل إيصالاته يتشالوا خالص. متأكد؟")
                .setPositiveButton("احذف", (d, w) -> {
                    Db.get(a).deleteClaim(k.id);
                    a.toast("اتشال");
                    if (done != null) done.run();
                })
                .setNegativeButton("إلغاء", null)
                .show();
    }

    /**
     * A new item of «ليا عند الشركة», in his order: the kind of claim first, then the receipts
     * go inside it. Nothing is written until the first receipt is saved, so an item can never
     * sit in the list with nothing in it.
     */
    public static void newClaimSheet(final BaseActivity a, final Runnable onDone) {
        final String[] titles = {"علاج شخصي", "علاج عائلي", "أخرى"};
        final String[] pick = {titles[0]};

        LinearLayout box = Ui.vertical(a);
        box.setPadding(Ui.dp(a, 18), Ui.dp(a, 8), Ui.dp(a, 18), Ui.dp(a, 4));
        box.addView(Ui.text(a, "نوع الاسترداد", 12.5f, Ui.MUTED, false));

        final EditText name = a.input("عنوان البند", InputType.TYPE_CLASS_TEXT);
        final TextView[] chips = new TextView[titles.length];
        LinearLayout row = Ui.horizontal(a);
        for (int i = 0; i < titles.length; i++) {
            final String t = titles[i];
            final TextView chip = Ui.text(a, t, 12.5f, Ui.MUTED, true);
            chip.setGravity(android.view.Gravity.CENTER);
            chip.setSingleLine(true);
            chip.setPadding(Ui.dp(a, 6), Ui.dp(a, 11), Ui.dp(a, 6), Ui.dp(a, 11));
            chip.setOnClickListener(v -> {
                pick[0] = t;
                for (int j = 0; j < titles.length; j++) {
                    Ui.chipInk(chips[j], titles[j].equals(pick[0]));
                }
                name.setVisibility("أخرى".equals(pick[0]) ? android.view.View.VISIBLE
                        : android.view.View.GONE);
            });
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            p.leftMargin = Ui.dp(a, 4);
            p.rightMargin = Ui.dp(a, 4);
            chips[i] = chip;
            row.addView(chip, p);
        }
        for (int i = 0; i < titles.length; i++) Ui.chipInk(chips[i], titles[i].equals(pick[0]));
        box.addView(row, Rows.blockSmall(a));
        name.setVisibility(android.view.View.GONE);
        box.addView(name, Rows.blockSmall(a));
        box.addView(Ui.muted(a, "نوع الاسترداد الأول، وبعدها تضيف الإيصالات.", 11.5f),
                Rows.blockSmall(a));

        final AlertDialog dialog = new AlertDialog.Builder(a)
                .setTitle("استرداد جديد")
                .setView(box)
                .setPositiveButton("التالي · أضف الإيصالات", null)
                .setNegativeButton("إلغاء", null)
                .create();
        dialog.setOnShowListener(x -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(v -> {
                    String title = pick[0];
                    if ("أخرى".equals(title)) {
                        title = name.getText().toString().trim();
                        if (title.length() == 0) {
                            a.toast("اكتب عنوان البند");
                            return;
                        }
                    }
                    final String chosen = title;
                    dialog.dismiss();
                    ReceiptSheet.show(a, 0, chosen, null, id -> {
                        if (onDone != null) onDone.run();
                        a.go(ClaimDetailActivity.class, "id", id);
                    });
                }));
        dialog.show();
    }

    /** The universal add button opens the debt form from any screen. */
    public static void addDebtForm(MainActivity a) {
        editDebt(a, null);
    }

    /** The universal add button opens the bill form from any screen. */
    public static void addBillForm(MainActivity a) {
        editRecur(a, null, a::refreshTab);
    }

    /** The universal add button settles the card, or says there is no card yet. */
    public static void settleCardSheet(MainActivity a) {
        Db.Account card = Db.get(a).card();
        if (card == null) {
            a.toast("مفيش كارت مسجل. ضيفه من تبويب الكارت الأول.");
            a.showTab(1);
            return;
        }
        settlePart(a, card);
    }

    /** Settling a debt in either direction, in full or in part; the rest stays owed. */
    private static void markPaid(final MainActivity a, final Db.Debt d) {
        final double remaining = d.amount - d.paid;
        if (remaining <= 0.004) {
            a.toast("الدين ده مسدد بالكامل");
            return;
        }
        final boolean incoming = "in".equals(d.direction);
        final EditText amount = a.input("المبلغ", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        amount.setText(Util.num(remaining).replace(",", ""));
        LinearLayout box = Ui.vertical(a);
        box.setPadding(Ui.dp(a, 18), Ui.dp(a, 8), Ui.dp(a, 18), 0);
        box.addView(amount);
        box.addView(Ui.muted(a, incoming
                        ? "المبلغ ده كامل الباقي. قلّله لو هتستلم جزء."
                        : "المبلغ ده كامل الباقي. قلّله لو هتدفع جزء."),
                Rows.blockSmall(a));
        final long[] when = {System.currentTimeMillis()};
        addDateField(a, box, when);
        final AlertDialog payDlg = new AlertDialog.Builder(a)
                .setTitle((incoming ? "استلام من " : "سداد لـ ") + d.person
                        + " · فاضل " + Util.numLtr(remaining))
                .setView(box)
                .setPositiveButton("التالي", null)
                .setNegativeButton("إلغاء", null)
                .create();
        payDlg.setOnShowListener(x -> payDlg.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(v -> {
                    // a failed check keeps the dialog open with the amount still typed
                    double amt = Util.parseAmount(amount.getText().toString());
                    if (Double.isNaN(amt) || amt <= 0) {
                        a.toast("اكتب مبلغ صحيح");
                        return;
                    }
                    if (amt > remaining + 0.004) {
                        a.toast("المبلغ أكبر من الباقي");
                        return;
                    }
                    final double pay = amt;
                    payDlg.dismiss();
                    pickMoney(a, (incoming ? "استلام " : "سداد ") + Util.numLtr(pay),
                            incoming ? IN : OUT, (mode, acc) -> {
                                Db.get(a).payDebt(d.id, pay, mode == 2 || acc == null ? 0 : acc.id,
                                        mode != 2, when[0]);
                                Reminders.scheduleDebts(a);
                                double left = remaining - pay;
                                a.toast(left > 0.004 ? "فاضل " + Util.num(left) : "الدين اتقفل");
                                a.refreshTab();
                            });
                }));
        payDlg.show();
    }

    private static void editDebt(final MainActivity a, final Db.Debt existing) {
        final Db db = Db.get(a);
        LinearLayout box = Ui.vertical(a);
        box.setPadding(Ui.dp(a, 18), Ui.dp(a, 8), Ui.dp(a, 18), 0);
        final EditText person = a.input("", InputType.TYPE_CLASS_TEXT);
        final EditText amount = a.input("", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        final EditText note = a.input("", InputType.TYPE_CLASS_TEXT);
        // which way the money goes, chosen in the form itself and defaulting to the side he is
        // looking at, so either kind can be created from either tab
        final String[] dirs = {"out", "in"};
        final int[] dir = {"in".equals(a.debtDir) ? 1 : 0};
        if (existing != null) {
            box.addView(Ui.muted(a, "in".equals(existing.direction)
                    ? "دين ليك - حد مدين لك" : "دين عليك - انت مدين"), Rows.blockSmall(a));
        } else {
            box.addView(Ui.seg(a, new String[]{"عليا (أنا مدين)", "ليا (حد مدين ليّ)"},
                    dir[0], i -> dir[0] = i), Rows.block(a));
        }
        box.addView(a.section("الاسم"));
        box.addView(person);
        box.addView(a.section("المبلغ"));
        box.addView(amount);
        box.addView(a.section("البيان"));
        box.addView(note);
        box.addView(Ui.muted(a, "مثال: سلفة، باقي حق الغسالة", 11.5f), Rows.blockSmall(a));

        final long[] due = {existing != null ? existing.dueTs
                : Util.startOfDay(System.currentTimeMillis())};
        box.addView(a.section("التاريخ"));
        final TextView dueLabel = Ui.text(a, Util.date(due[0]), 14, Ui.TEXT, false);
        dueLabel.setBackground(Ui.roundStroke(Ui.CARD, Ui.LINE, 14, a));
        dueLabel.setPadding(Ui.dp(a, 12), Ui.dp(a, 10), Ui.dp(a, 12), Ui.dp(a, 10));
        dueLabel.setOnClickListener(v -> a.pickDate(due[0], ts -> {
            due[0] = ts;
            dueLabel.setText(Util.date(ts));
        }));
        box.addView(dueLabel, Rows.block(a));

        if (existing != null) {
            person.setText(existing.person);
            amount.setText(String.valueOf((long) existing.amount));
            note.setText(existing.note);
        }

        final AlertDialog debtDlg = new AlertDialog.Builder(a)
                .setTitle(existing == null ? "دين جديد" : "تعديل الدين")
                .setView(box)
                .setPositiveButton("حفظ", null)
                .setNegativeButton("إلغاء", null)
                .create();
        debtDlg.setOnShowListener(x -> debtDlg.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(v -> {
                    // a failed check keeps the dialog open with what he typed still in it
                    String p = person.getText().toString().trim();
                    double val = Util.parseAmount(amount.getText().toString());
                    if (p.length() == 0 || Double.isNaN(val) || val <= 0) {
                        a.toast("اكتب اسم ومبلغ صحيح");
                        return;
                    }
                    if (existing == null) {
                        db.addDebt(dirs[dir[0]], p, val, due[0], note.getText().toString().trim());
                    } else {
                        db.updateDebt(existing.id, p, val, due[0], note.getText().toString().trim(),
                                existing.done);
                    }
                    Reminders.scheduleDebts(a);
                    debtDlg.dismiss();
                    a.refreshTab();
                }));
        debtDlg.show();
    }


    // ================================================================= points
    /** النقط: who is owed, who owes, and on what occasion. No account is touched by any of it. */
    private static void pointsPage(final MainActivity a, LinearLayout col, final Db db) {
        List<Db.PointRow> people = db.pointPeople();
        double owedToMe = 0, iOwe = 0;
        for (Db.PointRow r : people) {
            if (r.net > 0.004) owedToMe += r.net;
            else if (r.net < -0.004) iOwe += -r.net;
        }
        LinearLayout pair = Ui.horizontal(a);
        pair.addView(pointCard(a, "مستحق ليّ", owedToMe, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        pair.addView(Ui.spacer(a, 10));
        pair.addView(pointCard(a, "مستحق عليّا", iOwe, false),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        col.addView(pair, Rows.block(a, 4));

        if (people.isEmpty()) {
            LinearLayout e = Ui.card(a);
            e.addView(Ui.muted(a, "مفيش نقط مسجلة. أول نقطة من الزرار اللي تحت."));
            col.addView(e, Rows.blockSmall(a));
        }
        for (final Db.PointRow r : people) {
            String value = r.net > 0.004 ? "ليا " + Util.num(r.net)
                    : r.net < -0.004 ? "عليّا " + Util.num(-r.net) : "متساوي";
            int color = r.net > 0.004 ? Ui.GREEN : r.net < -0.004 ? Ui.RED : Ui.MUTED;
            // three lines, the same shape as every other row in the app
            LinearLayout row = Ui.card(a);
            row.setPadding(Ui.dp(a, Ui.PAD_H), Ui.dp(a, Ui.PAD_V),
                    Ui.dp(a, Ui.PAD_H), Ui.dp(a, Ui.PAD_V));
            LinearLayout line1 = Ui.horizontal(a);
            line1.addView(Ui.text(a, r.person, Ui.T_ROW, Ui.TEXT, true),
                    new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            TextView fig = Ui.text(a, value, Ui.T_ROW, color, true);
            Ui.ltr(fig);
            line1.addView(fig);
            row.addView(line1);

            TextView line2 = Ui.text(a, r.lastOccasion.length() > 0
                    ? "آخر نقطة: " + r.lastOccasion : "من غير مناسبة", Ui.T_ROW_2, Ui.MUTED, false);
            line2.setPadding(0, Ui.dp(a, 4), 0, 0);
            row.addView(line2);

            TextView line3 = Ui.text(a, Util.date(r.lastTs), Ui.T_ROW_3, Ui.FAINT, false);
            line3.setPadding(0, Ui.dp(a, 2), 0, 0);
            row.addView(line3);

            row.setOnClickListener(v -> openPerson(a, r.person));
            Ui.press(row);
            col.addView(row, Rows.blockSmall(a));
        }
        col.addView(Ui.button(a, "+ نقطة",
                v -> pointDialog(a, (String) null, a::refreshTab)), Rows.block(a, 12));
        col.addView(Ui.muted(a, "النقط سجل بينك وبين الناس: مش بتتحسب في صرفت ولا في رصيد أي حساب.", 11),
                Rows.block(a));
    }

    private static LinearLayout pointCard(MainActivity a, String label, double value, boolean incoming) {
        LinearLayout box = Ui.card(a);
        box.setPadding(Ui.dp(a, Ui.PAD_H), Ui.dp(a, Ui.PAD_V), Ui.dp(a, Ui.PAD_H), Ui.dp(a, Ui.PAD_V));
        int ink = incoming ? Ui.GREEN : Ui.RED;
        box.setBackground(Ui.round(incoming ? Ui.GREEN_SOFT : Ui.RED_SOFT, Ui.RADIUS_CARD, a));
        box.addView(Ui.text(a, label, 12.5f, ink, true));
        // a zero is not money moving, so it stays neutral even inside a coloured card
        TextView figure = Ui.text(a, Util.num(value), 20, value != 0 ? ink : Ui.TEXT, true);
        figure.setPadding(0, Ui.dp(a, 4), 0, 0);
        Ui.ltr(figure);
        box.addView(figure);
        return box;
    }

    static void openPerson(BaseActivity a, String person) {
        Intent i = new Intent(a, PointsPersonActivity.class);
        i.putExtra("person", person);
        a.startActivity(i);
    }

    /**
     * One point, recorded the same way the debt and claim dialogs work: a failed check keeps the
     * dialog open with everything typed in it.
     */
    public static void pointDialog(final BaseActivity a, final String fixedPerson, final Runnable onDone) {
        pointDialog(a, fixedPerson, null, onDone);
    }

    /** The same sheet, opened on a point that already exists: every field the same, one row saved. */
    public static void pointDialog(final BaseActivity a, final Db.Point editing, final Runnable onDone) {
        pointDialog(a, editing == null ? null : editing.person, editing, onDone);
    }

    public static void pointDialog(final BaseActivity a, final String fixedPerson,
                                   final Db.Point editing, final Runnable onDone) {
        final String[] dir = {editing == null ? Db.POINT_GAVE : editing.dir};
        final long[] dateTs = {editing == null ? System.currentTimeMillis() : editing.ts};
        final String[] OCC = {"فرح", "خطوبة", "سبوع", "تخرج", "عيد ميلاد", "تاني"};

        LinearLayout box = Ui.vertical(a);
        box.setPadding(Ui.dp(a, 18), Ui.dp(a, 8), Ui.dp(a, 18), 0);

        final EditText person = a.input("اسم الشخص", InputType.TYPE_CLASS_TEXT);
        if (fixedPerson != null) {
            person.setText(fixedPerson);
            person.setEnabled(false);
        } else {
            box.addView(Ui.text(a, "مين", 13, Ui.MUTED, false));
            box.addView(person, Rows.blockSmall(a));
        }

        box.addView(Ui.text(a, "المبلغ", 13, Ui.MUTED, false), Rows.blockSmall(a));
        final EditText amount = a.moneyInput("");
        if (editing != null) amount.setText(Util.numLtr(editing.amount));
        box.addView(amount, Rows.blockSmall(a));

        final TextView last = Ui.muted(a, "", 11.5f);
        box.addView(last, Rows.blockSmall(a));
        final Runnable paintLast = () -> {
            String who = person.getText().toString().trim();
            Db.Point p = who.length() == 0 ? null : Db.get(a).lastFrom(who);
            last.setText(p == null ? "" : "هو نقطك قبل كده: " + Util.num(p.amount)
                    + " · " + (p.occasion.length() > 0 ? p.occasion : "من غير مناسبة"));
        };
        paintLast.run();
        person.setOnFocusChangeListener((v, has) -> {
            if (!has) paintLast.run();
        });

        box.addView(Ui.text(a, "المناسبة", 13, Ui.MUTED, false), Rows.blockSmall(a));
        final String firstOcc = editing != null && editing.occasion.length() > 0
                ? editing.occasion : OCC[0];
        final TextView occ = Ui.text(a, firstOcc, 14.5f, Ui.TEXT, true);
        occ.setBackground(Ui.roundStroke(Ui.CARD, Ui.LINE, 14, a));
        occ.setPadding(Ui.dp(a, 14), Ui.dp(a, 12), Ui.dp(a, 14), Ui.dp(a, 12));
        box.addView(occ, Rows.blockSmall(a));

        final EditText other = a.input("اسم المناسبة", InputType.TYPE_CLASS_TEXT);
        boolean custom = editing != null && editing.occasion.length() > 0;
        if (custom) {
            boolean known = false;
            for (String o : OCC) if (o.equals(editing.occasion)) known = true;
            custom = !known;
        }
        if (custom) {
            other.setText(editing.occasion);
            occ.setText("تاني");
        }
        other.setVisibility(custom ? View.VISIBLE : View.GONE);
        box.addView(other, Rows.blockSmall(a));

        occ.setOnClickListener(v -> new AlertDialog.Builder(a).setTitle("المناسبة")
                .setItems(OCC, (d, w) -> {
                    occ.setText(OCC[w]);
                    other.setVisibility("تاني".equals(OCC[w]) ? View.VISIBLE : View.GONE);
                }).show());

        box.addView(Ui.text(a, "مين نقط مين", 13, Ui.MUTED, false), Rows.blockSmall(a));
        box.addView(Ui.seg(a, new String[]{"نقطت له", "نقط لي"},
                Db.POINT_GOT.equals(dir[0]) ? 1 : 0, i ->
                        dir[0] = i == 1 ? Db.POINT_GOT : Db.POINT_GAVE), Rows.blockSmall(a));

        box.addView(Ui.text(a, "التاريخ", 13, Ui.MUTED, false), Rows.blockSmall(a));
        final TextView day = Ui.text(a, Util.date(dateTs[0]), 14.5f, Ui.TEXT, true);
        day.setBackground(Ui.roundStroke(Ui.CARD, Ui.LINE, 14, a));
        day.setPadding(Ui.dp(a, 14), Ui.dp(a, 12), Ui.dp(a, 14), Ui.dp(a, 12));
        day.setOnClickListener(v -> a.pickDate(dateTs[0], ts -> {
            dateTs[0] = ts;
            day.setText(Util.date(ts));
        }));
        box.addView(day, Rows.blockSmall(a));

        final AlertDialog dialog = new AlertDialog.Builder(a)
                .setTitle(editing == null ? "نقطة جديدة" : "تعديل النقطة")
                .setView(box)
                .setPositiveButton("حفظ", null)
                .setNegativeButton("إلغاء", null)
                .create();
        dialog.setOnShowListener(x -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(v -> {
                    String who = person.getText().toString().trim();
                    if (who.length() == 0) {
                        a.toast("اكتب اسم الشخص");
                        return;
                    }
                    double val = Util.parseAmount(amount.getText().toString());
                    if (Double.isNaN(val) || val <= 0) {
                        a.toast("اكتب المبلغ");
                        return;
                    }
                    String o = occ.getText().toString();
                    if ("تاني".equals(o)) {
                        String typed = other.getText().toString().trim();
                        if (typed.length() > 0) o = typed;
                    }
                    if (editing == null) {
                        Db.get(a).addPoint(who, val, dir[0], o, dateTs[0]);
                    } else {
                        Db.get(a).updatePoint(editing.id, who, val, dir[0], o, dateTs[0]);
                    }
                    dialog.dismiss();
                    a.toast(editing == null ? "اتسجلت" : "اتعدلت");
                    if (onDone != null) onDone.run();
                }));
        dialog.show();
    }
    // ================================================================= bills

    /**
     * Arabic counts take four shapes: one, two, three to ten, and eleven and up. "3 فاتورة"
     * reads as a mistake, so the hero names each kind with the word its number asks for, and
     * says nothing at all about a kind he does not have.
     */
    static String countPhrase(int bills, int subs) {
        if (bills == 0 && subs == 0) return "مفيش فواتير متكررة";
        String b = bills == 0 ? "" : counted(bills, "فاتورة واحدة", "فاتورتين", "فواتير", "فاتورة");
        String u = subs == 0 ? "" : counted(subs, "اشتراك واحد", "اشتراكين", "اشتراكات", "اشتراك");
        if (b.length() == 0) return u;
        if (u.length() == 0) return b;
        return b + " و" + u;
    }

    private static String counted(int n, String one, String two, String few, String many) {
        if (n == 1) return one;
        if (n == 2) return two;
        if (n <= 10) return n + " " + few;
        return n + " " + many;
    }

    public static void bills(final MainActivity a, LinearLayout col) {
        final Db db = Db.get(a);
        final int filter = Math.max(0, Math.min(2, a.billsFilter));

        // the same control the rest of the app uses, with الكل first so the screen opens on
        // everything; the hero follows the choice, so the number above the list always describes
        // the list under it
        col.addView(Ui.seg(a, new String[]{"الكل", "فواتير", "اشتراكات"}, filter, i -> {
            a.billsFilter = i;
            a.refreshTab();
        }), Rows.block(a, 4));

        List<Db.Recur> list = db.recurring();
        int rows = 0;
        for (Db.Recur r : list) {
            boolean sub = "sub".equals(r.kind);
            if (filter == 1 && sub) continue;
            if (filter == 2 && !sub) continue;
            rows++;
        }

        final String thisCycle = Util.monthKey(System.currentTimeMillis());

        // The summary is the two sentences he wrote, one per line: what is still owed this cycle
        // and what is already paid. The owed figure is red because it is money that still has to
        // go out; the paid one is quiet because it is done. Each figure appears once, with the
        // words that say what it is, and the counts follow the choice above the list.
        int owedBills = 0, owedSubs = 0, paidBills = 0, paidSubs = 0;
        double owedTotal = 0, paidTotal = 0;
        for (Db.Recur r : list) {
            boolean sub = "sub".equals(r.kind);
            if (filter == 1 && sub) continue;
            if (filter == 2 && !sub) continue;
            if (!r.active) continue;
            double realPaid = db.recurPaidTotalIn(r.id, thisCycle);
            if (db.recurSettledIn(r, thisCycle)) {
                if (sub) paidSubs++; else paidBills++;
                paidTotal += realPaid > 0.004 ? realPaid : r.amount;
            } else {
                double paidSoFar = Math.max(realPaid, db.recurPaidIn(r, thisCycle));
                if (sub) owedSubs++; else owedBills++;
                owedTotal += Math.max(0, r.amount - paidSoFar);
            }
        }

        // a figure with nothing under it is a zero he cannot use, so an empty choice says so
        if (rows == 0) {
            LinearLayout e = Ui.card(a);
            e.addView(Ui.muted(a, list.isEmpty()
                    ? "ضيف فواتيرك الثابتة والاشتراكات عشان تفضل فاكرها."
                    : (filter == 2 ? "مفيش اشتراكات لسه." : "مفيش فواتير لسه.")));
            col.addView(e, Rows.blockSmall(a));
        } else if (owedTotal > 0.004 || paidTotal > 0.004) {
            LinearLayout sum = Ui.vertical(a);
            sum.setBackground(Ui.round(Ui.SOFT, Ui.RADIUS_CARD, a));
            sum.setPadding(Ui.dp(a, Ui.PAD_H), Ui.dp(a, 10), Ui.dp(a, Ui.PAD_H), Ui.dp(a, 10));
            if (owedTotal > 0.004) {
                // MATCH_PARENT, not the default: a wrap_content row lets the spacer between the
                // words and the figure collapse, and the figure then sits beside the words
                // instead of on the far edge where the eye looks for it.
                sum.addView(sentenceLine(a,
                        "عليك " + countPhrase(owedBills, owedSubs) + " بقيمة", owedTotal, Ui.RED),
                        topGap(a, 0));
            }
            if (paidTotal > 0.004) {
                // never a null LayoutParams: addView passes it straight to generateLayoutParams,
                // which reads width off it and throws. With nothing owed the line simply has no
                // top gap - that is the one state this screen used to die in.
                sum.addView(sentenceLine(a,
                                "مدفوع " + countPhrase(paidBills, paidSubs) + " بقيمة",
                                paidTotal, Ui.FAINT),
                        topGap(a, owedTotal > 0.004 ? 2 : 0));
            }
            col.addView(sum, Rows.blockSmall(a));
        }
        for (final Db.Recur r : list) {
            boolean sub = "sub".equals(r.kind);
            if (filter == 1 && sub) continue;
            if (filter == 2 && !sub) continue;
            final boolean paid = db.recurSettledIn(r, thisCycle);
            // one block, two targets: the lines open the record, the row under the hairline pays
            col.addView(Rows.recur(a, r, paid, billPayWord(db, r, paid, thisCycle),
                    v -> a.startActivity(new Intent(a, BillActivity.class)
                            .putExtra("bill", r.id)),
                    v -> payRecur(a, r, a::refreshTab)), Rows.blockSmall(a));
        }
    }

    /** The word the pay action carries, wherever it appears: an extra only where there was one. */
    static String billPayWord(Db db, Db.Recur r, boolean paid, String month) {
        double real = r.id > 0 ? db.recurPaidTotalIn(r.id, month) : 0;
        return paid && real > r.amount + 0.004 ? "دفعة زيادة" : "دفع";
    }


    /**
     * Paying a bill. The amount is his: more than the bill was expected to be, less than it, or
     * a top-up after it was already covered. The row carries what he really paid, so صرفت and
     * the report show the real money, while the bill keeps its own estimate and running total.
     */
    static void payRecur(final BaseActivity a, final Db.Recur r, final Runnable onDone) {
        final String month = Util.monthKey(System.currentTimeMillis());
        final double already = Db.get(a).recurPaidIn(r, month);
        final double remaining = Math.max(0, r.amount - already);
        final boolean settled = remaining <= 0.004;
        final EditText amount = a.input("المبلغ", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        if (!settled) amount.setText(Util.num(remaining).replace(",", ""));
        final long[] when = {System.currentTimeMillis()};
        LinearLayout box = Ui.vertical(a);
        box.setPadding(Ui.dp(a, 18), Ui.dp(a, 8), Ui.dp(a, 18), 0);
        box.addView(amount);
        box.addView(Ui.muted(a, settled
                ? "الفاتورة اتسدت الشهر ده. أي مبلغ هنا بيتسجل زيادة عليها."
                : "اكتب اللي دفعته بالظبط، حتى لو أكتر من المتوقع.", 11.5f), Rows.blockSmall(a));
        // a bill paid days late belongs on the day it was paid, and in that day's month
        addDateField(a, box, when);
        final AlertDialog billDlg = new AlertDialog.Builder(a)
                .setTitle(settled ? r.name + " · دفعة زيادة"
                        : r.name + " · المتوقع " + Util.numLtr(r.amount))
                .setView(box)
                .setPositiveButton("التالي", null)
                .setNegativeButton("إلغاء", null)
                .create();
        billDlg.setOnShowListener(x -> billDlg.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(v -> {
                    double amt = Util.parseAmount(amount.getText().toString());
                    if (Double.isNaN(amt) || amt <= 0) {
                        a.toast("اكتب مبلغ صحيح");
                        return;
                    }
                    final long whenTs = when[0];
                    final String paidMonth = Util.monthKey(whenTs);
                    final double pay = amt;
                    billDlg.dismiss();
                    pickMoney(a, "دفع " + r.name + " — " + Util.numLtr(pay), OUT, false, true,
                            (mode, acc) -> {
                        Db db = Db.get(a);
                        String cat = "sub".equals(r.kind) ? "اشتراك" : "فاتورة";
                        if (acc != null && acc.isCard()) {
                            db.addRecurCardPayment(acc.id, pay, cat, r.name, whenTs, r.id);
                        } else {
                            db.addRecurPayment(mode == 2 || acc == null ? 0 : acc.id, pay, cat,
                                    r.name, whenTs, r.id, mode != 2);
                        }
                        if (r.id > 0) db.payRecurPart(r.id, pay, paidMonth);
                        // what the month really holds, so the extra over the estimate is named
                        double paidReal = r.id > 0 ? db.recurPaidTotalIn(r.id, paidMonth) : pay;
                        double over = paidReal - r.amount;
                        String done = mode == 2 ? "اتسجلت كمعاملة غير محسوبة"
                                : "اتدفع " + Util.num(pay);
                        if (over > 0.004) done += " · أكتر من المتوقع بـ" + Util.num(over);
                        else if (over < -0.004) done += " · فاضل " + Util.num(-over);
                        if (!paidMonth.equals(month)) done += " · في " + Util.monthTitle(whenTs);
                        a.toast(done);
                        if (onDone != null) onDone.run();
                    });
                }));
        billDlg.show();
    }

    static void editRecur(final BaseActivity a, final Db.Recur existing,
                          final Runnable onDone) {
        LinearLayout box = Ui.vertical(a);
        box.setPadding(Ui.dp(a, 18), Ui.dp(a, 8), Ui.dp(a, 18), 0);
        final EditText name = a.input("", InputType.TYPE_CLASS_TEXT);
        final EditText amount = a.input("", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        final EditText day = a.input("", InputType.TYPE_CLASS_NUMBER);
        final EditText note = a.input("", InputType.TYPE_CLASS_TEXT);
        box.addView(a.section("البيان"));
        box.addView(name);
        box.addView(Ui.muted(a, "مثال: إنترنت البيت", 11.5f), Rows.blockSmall(a));
        box.addView(a.section("المبلغ"));
        box.addView(amount);
        box.addView(a.section("يوم الاستحقاق في الشهر"));
        box.addView(day);
        box.addView(Ui.muted(a, "من 1 إلى 31", 11.5f), Rows.blockSmall(a));
        box.addView(a.section("ملاحظات"));
        box.addView(note);

        final String[] kinds = {"bill", "sub"};
        final int[] kind = {"sub".equals(existing == null ? "" : existing.kind) ? 1 : 0};
        box.addView(Ui.seg(a, new String[]{"فاتورة", "اشتراك"}, kind[0], i -> kind[0] = i),
                Rows.block(a));

        if (existing != null) {
            name.setText(existing.name);
            amount.setText(String.valueOf((long) existing.amount));
            day.setText(String.valueOf(existing.dueDay));
            note.setText(existing.note);
        } else {
            day.setText("1");
        }

        final AlertDialog billFormDlg = new AlertDialog.Builder(a)
                .setTitle(existing == null ? "إضافة" : "تعديل")
                .setView(box)
                .setPositiveButton("حفظ", null)
                .setNegativeButton("إلغاء", null)
                .create();
        billFormDlg.setOnShowListener(x -> billFormDlg.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(v -> {
                    // a failed check keeps the dialog open with what he typed still in it
                    String n = name.getText().toString().trim();
                    double val = Util.parseAmount(amount.getText().toString());
                    if (n.length() == 0 || Double.isNaN(val) || val <= 0) {
                        a.toast("اكتب اسم ومبلغ صحيح");
                        return;
                    }
                    int dd = 1;
                    try {
                        dd = Integer.parseInt(day.getText().toString().trim());
                    } catch (Exception ignored) {
                    }
                    if (dd < 1) dd = 1;
                    if (dd > 31) dd = 31;
                    Db db = Db.get(a);
                    if (existing == null) {
                        db.addRecur(n, val, kinds[kind[0]], dd, 0, note.getText().toString().trim());
                    } else {
                        db.updateRecur(existing.id, n, val, kinds[kind[0]], dd, existing.accountId,
                                note.getText().toString().trim(), existing.active);
                    }
                    billFormDlg.dismiss();
                    if (onDone != null) onDone.run();
                }));
        billFormDlg.show();
    }

    // ================================================================= shared bits
    /** Money leaving his accounts, money arriving, and the two payment sheets. */
    static final int OUT = 0;
    static final int IN = 1;

    /**
     * How an account is named in a payment sheet. The account keeps its own name (بنك, كاش,
     * محفظة); إنستاباي is only a hint, and only where paying through the bank really means it.
     */
    static String payLabel(Db.Account a, boolean instaPay) {
        if (a == null) return "";
        if (a.isCard()) return a.name + " · مستحق " + Util.numLtr(a.outstanding);
        String hint = instaPay && "bank".equals(a.type) ? " · إنستاباي" : "";
        return a.name + hint + " · " + Util.numLtr(a.balance);
    }

    static void pickMoney(final BaseActivity a, String title, final int dir, final MoneyChoice cb) {
        pickMoney(a, title, dir, false, false, cb);
    }

    /**
     * Two steps, in his order: the group first (شخصي / كريدت), then the account inside it.
     * A collection only ever offers the "add" side; a payment only the "deduct" side.
     */
    static void pickMoney(final BaseActivity a, String title, final int dir,
                          final boolean excludeCards, final boolean instaPay, final MoneyChoice cb) {
        final List<String> opts = new ArrayList<String>();
        if (dir == IN) {
            opts.add("إضافة إلى شخصي");
        } else {
            opts.add("خصم من شخصي");
            if (!excludeCards) opts.add("خصم من كريدت");
        }
        opts.add("معاملة غير محسوبة");
        final String[] labels = opts.toArray(new String[0]);
        new AlertDialog.Builder(a).setTitle(title).setItems(labels, (d, which) -> {
            String choice = labels[which];
            if (choice.startsWith("معاملة")) {
                cb.onChoice(2, null);
                return;
            }
            chooseAccount(a, dir, choice.contains("كريدت"), instaPay, cb);
        }).show();
    }

    private static void chooseAccount(final BaseActivity a, final int dir, final boolean credit,
                                      final boolean instaPay, final MoneyChoice cb) {
        final List<Db.Account> all = Db.get(a).accounts(false);
        final List<Db.Account> group = new ArrayList<Db.Account>();
        for (Db.Account acc : all) {
            if (acc.isCard() == credit) group.add(acc);
        }
        if (group.isEmpty()) {
            a.toast(credit ? "مفيش كارت مسجل" : "ضيف حساب شخصي الأول");
            return;
        }
        final String[] names = new String[group.size()];
        for (int i = 0; i < group.size(); i++) names[i] = payLabel(group.get(i), instaPay);
        new AlertDialog.Builder(a)
                .setTitle(credit ? "من الكارت" : (dir == IN ? "إضافة إلى" : "خصم من"))
                .setItems(names, (d, w) -> cb.onChoice(dir == IN ? 1 : 0, group.get(w))).show();
    }

    private static void txnActions(final MainActivity a, final Db.Txn t) {
        txnActions(a, t, new Runnable() {
            @Override
            public void run() {
                a.refreshTab();
            }
        });
    }

    /** Shared by every list: toggle accounted, or delete (offering the linked movement too). */
    static void txnActions(final BaseActivity a, final Db.Txn t, final Runnable after) {
        final Db db = Db.get(a);
        if (db.isClaimTxn(t)) {
            // the row and the claim are one thing: it is closed or removed from its own screen
            Ui.sheet(a, t.note.length() > 0 ? t.note : "بند ليا عند الشركة",
                    new String[]{"افتح البند في ليا عند الشركة"},
                    w -> a.go(ClaimsActivity.class));
            return;
        }
        String title = t.category.length() > 0 ? t.category
                : (t.note.length() > 0 ? t.note : "حركة");
        String toggle = t.accounted ? "تحويلها لمعاملة غير محسوبة" : "احتسابها في الأرصدة";
        final boolean settle = db.isCardSettlement(t);
        // a repayment is not an item, it is the money that covers items: its honest edit is
        // undo the settlement and pay again, which is the pair of actions beside this one
        final boolean editable = !settle && !"repay".equals(t.kind);
        String[] opts = settle
                ? new String[]{toggle, "إلغاء السداد", "حذف الحركة"}
                : editable
                ? new String[]{"تعديل الحركة", toggle, "حذف الحركة"}
                : new String[]{toggle, "حذف الحركة"};
        final int shift = editable ? 1 : 0;
        Ui.sheet(a, title + " \u00b7 " + Util.numLtr(t.amount - t.paid), opts, which -> {
                    if (editable && which == 0) {
                        a.go(AddExpenseActivity.class, "txn", t.id);
                    } else if (which == shift) {
                        db.setAccounted(t.id, !t.accounted);
                        a.toast(t.accounted ? "بقت غير محسوبة" : "بقت محسوبة");
                        after.run();
                    } else if (settle && which == 1) {
                        a.confirm("إلغاء السداد", "هيتشال السداد، والبند يرجع غير مسدد، "
                                + "والحركة المرتبطة بيه تتشال كمان. متأكد؟", () -> {
                            int n = Db.get(a).undoSettlement(t);
                            a.toast(n > 0 ? "اتلغى السداد · البند رجع غير مسدد"
                                    : "مقدرتش ألغي السداد");
                            after.run();
                        });
                    } else {
                        // one dialog, one decision: the linked movement is a checkbox, not a
                        // second question after the fact
                        final List<Db.Txn> linked = db.sameSettlement(t);
                        LinearLayout box = Ui.vertical(a);
                        box.setPadding(Ui.dp(a, 20), Ui.dp(a, 8), Ui.dp(a, 20), 0);
                        box.addView(Ui.muted(a, "هيتم إرجاع تأثيرها على الرصيد.", 13));
                        final android.widget.CheckBox both = new android.widget.CheckBox(a);
                        if (!linked.isEmpty()) {
                            both.setText("امسح الحركة المرتبطة كمان ("
                                    + Util.num(linked.get(0).amount) + ")");
                            both.setChecked(true);
                            both.setTextSize(14);
                            both.setPadding(0, Ui.dp(a, 8), 0, 0);
                            box.addView(both);
                        }
                        new AlertDialog.Builder(a).setTitle("حذف الحركة").setView(box)
                                .setPositiveButton("امسح", (d2, w2) -> {
                                    final List<Db.Txn> gone = new ArrayList<Db.Txn>();
                                    db.deleteTxn(t.id);
                                    gone.add(t);
                                    if (!linked.isEmpty() && both.isChecked()) {
                                        for (Db.Txn l : linked) {
                                            db.deleteTxn(l.id);
                                            gone.add(l);
                                        }
                                    }
                                    after.run();
                                    Undo.show(a, "اتمسحت الحركة", () -> {
                                        for (Db.Txn g : gone) Db.get(a).restoreTxn(g.id);
                                        after.run();
                                    });
                                })
                                .setNegativeButton("إلغاء", null).show();
                    }
                });
    }

    private static boolean matches(Db.Txn t, String q) {
        String needle = q.toLowerCase();
        if (t.note != null && t.note.toLowerCase().contains(needle)) return true;
        if (t.category != null && t.category.toLowerCase().contains(needle)) return true;
        if (t.accountName != null && t.accountName.toLowerCase().contains(needle)) return true;
        return Util.num(t.amount).contains(needle);
    }

    private static android.widget.Button button(final MainActivity a, String label,
                                                View.OnClickListener l) {
        android.widget.Button b = Ui.softButton(a, label, l);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        p.leftMargin = Ui.dp(a, 4);
        p.rightMargin = Ui.dp(a, 4);
        b.setLayoutParams(p);
        return b;
    }
}
