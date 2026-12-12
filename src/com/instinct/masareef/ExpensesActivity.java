package com.instinct.masareef;

import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;

import java.util.List;

/** The full list of movements, reached from the مصروف الشهر card and from الكل. */
public class ExpensesActivity extends BaseActivity {

    private static final long DAY = 24L * 60 * 60 * 1000L;

    private int period = 1;          // 0 = today, 1 = cycle
    private String query = "";
    // 0 = money out of his accounts, 1 = card spending, 2 = both. Default excludes the card,
    // so the figure matches what he is used to seeing.
    private int scope = 0;
    private int shownLimit = 50;   // "شوف المزيد" adds another 50

    @Override
    protected void build() {
        setTitleText("المصاريف");

        final long now = System.currentTimeMillis();
        int startDay = db.cycleStartDay();
        final long cycStart = Util.cycleStart(now, startDay);
        final long cycEnd = Util.cycleEnd(cycStart, startDay);

        final EditText search = input("ابحث بالاسم أو التفاصيل أو المبلغ", InputType.TYPE_CLASS_TEXT);
        // a slim single line: the tall field belongs to forms that are being filled in
        search.setTextSize(13.5f);
        search.setMinHeight(Ui.dp(this, 44));
        search.setPadding(Ui.dp(this, 14), Ui.dp(this, 8), Ui.dp(this, 14), Ui.dp(this, 8));
        search.setText(query);
        page.addView(search);

        // the period is a chip in the header and the money source is the one filter row, so the
        // page opens with one control instead of two stacked ones
        headerChip(period == 0 ? "النهاردة" : "الشهر", v -> {
            period = period == 0 ? 1 : 0;
            rebuild();
        });

        page.addView(Ui.seg(this, new String[]{"خرج من جيبك", "الكارت", "الكل"}, scope, i -> {
            scope = i;
            rebuild();
        }), Rows.blockSmall(this));

        final long from = period == 0 ? Util.startOfDay(now) : cycStart;
        final long to = period == 0 ? Util.startOfDay(now) + DAY : cycEnd;

        final double[] split = db.spendSplit(from, to);
        final LinearLayout head = Ui.card(this);
        final LinearLayout row = Ui.horizontal(this);
        LinearLayout left = Ui.vertical(this);
        String scopeLabel = scope == 0 ? "خرج من جيبك" : scope == 1 ? "على الكارت" : "الإجمالي";
        left.addView(Ui.muted(this, (period == 0 ? "مصاريف النهاردة · " : "مصاريف الشهر · ")
                + scopeLabel));
        final TextView totalView = Ui.money(this, 0, 26, Ui.RED);
        totalView.setGravity(android.view.Gravity.START);
        left.addView(totalView);
        row.addView(left, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        head.addView(row);
        page.addView(head, Rows.blockSmall(this));
        if (scope == 0 && split[1] > 0.004) {
            page.addView(Ui.muted(this, "على الكارت كمان " + Util.num(split[1])
                    + " (مش جوّه الرقم اللي فوق).", 11.5f),
                    Rows.blockSmall(this));
        }

        final LinearLayout list = Ui.vertical(this);
        page.addView(list);

        final Runnable fill = new Runnable() {
            @Override
            public void run() {
                list.removeAllViews();
                String q = query.trim();
                Db.Account card = db.card();
                long cardId = card == null ? -1 : card.id;

                // one filtered set: the total, the count and the rows all come from this list
                List<Db.Txn> shown = new ArrayList<Db.Txn>();
                double total = 0;
                int counted = 0;
                int unaccounted = 0;
                for (Db.Txn t : db.expensesBetween(from, to)) {
                    boolean onCard = t.accountId == cardId;
                    // a card item that is already paid belongs to the cash side, not both
                    if (onCard && t.settled) continue;
                    if (scope == 0 && onCard) continue;
                    if (scope == 1 && !onCard) continue;
                    if (q.length() > 0 && !matches(t, q)) continue;
                    if (shown.size() >= 2000) break;
                    shown.add(t);
                    if (t.accounted) {
                        total += t.amount;
                        counted++;
                    } else {
                        unaccounted++;
                    }
                }
                // the figure sits under its own label; the row count is the list itself, so it
                // is not repeated as a badge that ends up floating beside the number
                totalView.setText(Util.num(total));
                // red is money that went out; at zero there is nothing to warn about
                totalView.setTextColor(total > 0.004 ? Ui.RED : Ui.TEXT);

                String lastDay = "";
                int drawn = 0;
                for (Db.Txn t : shown) {
                    if (drawn++ >= shownLimit) break;
                    String day = dayLabel(t.ts);
                    if (!day.equals(lastDay)) {
                        lastDay = day;
                        list.addView(Ui.text(ExpensesActivity.this, day, 12.5f, Ui.MUTED, true),
                                Rows.blockSmall(ExpensesActivity.this));
                    }
                    list.addView(Rows.txn(ExpensesActivity.this, t,
                            v -> Tabs.txnActions(ExpensesActivity.this, t,
                                    () -> rebuild())));
                }
                if (shown.size() > shownLimit) {
                    LinearLayout more = Ui.card(ExpensesActivity.this);
                    more.addView(Ui.text(ExpensesActivity.this,
                            "شوف المزيد · فاضل " + (shown.size() - shownLimit) + " حركة",
                            13.5f, Ui.PRIMARY, true));
                    more.setOnClickListener(v -> {
                        shownLimit += 50;
                        rebuild();
                    });
                    Ui.press(more);
                    list.addView(more, Rows.blockSmall(ExpensesActivity.this));
                }
                if (shown.isEmpty()) {
                    LinearLayout e = Ui.card(ExpensesActivity.this);
                    e.addView(Ui.muted(ExpensesActivity.this, q.length() > 0
                            ? "مفيش نتايج للبحث ده." : "مفيش حركات في الفترة دي."));
                    list.addView(e, Rows.blockSmall(ExpensesActivity.this));
                }

                // deleted movements stay at the very bottom, struck through, for about a month
                List<Db.Txn> trash = db.trashedTxns(30);
                if (!trash.isEmpty()) {
                    list.addView(Rows.sectionHead(ExpensesActivity.this, "محذوف", null, null),
                            Rows.blockSmall(ExpensesActivity.this));
                    for (final Db.Txn t : trash) {
                        if (q.length() > 0 && !matches(t, q)) continue;
                        list.addView(Rows.txnDeleted(ExpensesActivity.this, t,
                                v -> restorePrompt(ExpensesActivity.this, t, () -> rebuild())));
                    }
                }
            }
        };
        fill.run();

        search.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int st, int c, int af) {
            }

            @Override
            public void onTextChanged(CharSequence s, int st, int b, int c) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                query = s.toString();
                fill.run();
            }
        });
    }

    /** Shared by the lists: confirm and bring a deleted movement back. */
    static void restorePrompt(final BaseActivity a, final Db.Txn t, final Runnable after) {
        new android.app.AlertDialog.Builder(a)
                .setTitle("حركة محذوفة — " + Util.num(t.amount))
                .setMessage("تقدر ترجّعها خلال شهر من الحذف.")
                .setPositiveButton("استرجاع", (d, w) -> {
                    boolean ok = Db.get(a).restoreTxn(t.id);
                    a.toast(ok ? "رجعت تاني" : "مش هينفع ترجّع الحركة دي");
                    after.run();
                })
                .setNegativeButton("إلغاء", null).show();
    }

    static String dayLabel(long ts) {
        long d = Util.daysUntil(ts);
        if (d == 0) return "النهاردة";
        if (d == -1) return "امبارح";
        return Util.dateShort(ts) + " · " + Util.weekday(ts);
    }

    static boolean matches(Db.Txn t, String q) {
        String needle = q.toLowerCase();
        if (t.note != null && t.note.toLowerCase().contains(needle)) return true;
        if (t.category != null && t.category.toLowerCase().contains(needle)) return true;
        if (t.accountName != null && t.accountName.toLowerCase().contains(needle)) return true;
        return Util.num(t.amount).contains(needle);
    }

    @Override
    protected int litTab() {
        return 0;
    }
}
