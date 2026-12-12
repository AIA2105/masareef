package com.instinct.masareef;

import android.text.InputType;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

/** Search across expenses, income and debts by text and date. */
public class SearchActivity extends BaseActivity {

    private EditText query;
    private TextView fromLabel;
    private TextView toLabel;
    private long fromTs;
    private long toTs;
    private LinearLayout results;
    private String lastQuery = "";
    private boolean showResults;

    @Override
    protected boolean rebuildOnResume() {
        return false;
    }

    @Override
    protected void build() {
        setTitleText("بحث");
        fromTs = Util.monthStart(System.currentTimeMillis(), -11);
        toTs = Util.endOfDay(System.currentTimeMillis());

        query = input("اكتب جزء من الاسم أو التفاصيل أو المبلغ", InputType.TYPE_CLASS_TEXT);
        page.addView(query);

        LinearLayout dates = Ui.horizontal(this);
        fromLabel = dateChip("من: " + Util.date(fromTs), v -> pickDate(fromTs, ts -> {
            fromTs = ts;
            fromLabel.setText("من: " + Util.date(ts));
            if (showResults) runSearch();
        }));
        toLabel = dateChip("إلى: " + Util.date(toTs), v -> pickDate(toTs, ts -> {
            toTs = Util.endOfDay(ts);
            toLabel.setText("إلى: " + Util.date(ts));
            if (showResults) runSearch();
        }));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        p.leftMargin = Ui.dp(this, 4);
        p.rightMargin = Ui.dp(this, 4);
        dates.addView(fromLabel, p);
        LinearLayout.LayoutParams p2 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        p2.leftMargin = Ui.dp(this, 4);
        p2.rightMargin = Ui.dp(this, 4);
        dates.addView(toLabel, p2);
        page.addView(dates, Rows.blockSmall(this));

        query.addTextChangedListener(new android.text.TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int st, int c, int af) {
            }

            @Override
            public void onTextChanged(CharSequence s, int st, int b, int c) {
            }

            @Override
            public void afterTextChanged(android.text.Editable s) {
                showResults = true;
                runSearch();
            }
        });

        results = Ui.vertical(this);
        page.addView(results, Rows.block(this));
    }

    private TextView dateChip(String text, View.OnClickListener l) {
        TextView t = Ui.text(this, text, 13, Ui.TEXT, false);
        t.setBackground(Ui.roundStroke(Ui.CARD, Ui.LINE, 12, this));
        t.setPadding(Ui.dp(this, 10), Ui.dp(this, 12), Ui.dp(this, 10), Ui.dp(this, 12));
        t.setOnClickListener(l);
        return t;
    }

    private void runSearch() {
        if (results == null) return;
        results.removeAllViews();
        lastQuery = query.getText().toString().trim();
        List<Object> found = db.search(lastQuery, fromTs, toTs);

        int txnCount = 0;
        int debtCount = 0;
        for (Object o : found) {
            if (o instanceof Db.Txn) txnCount++;
            else debtCount++;
        }
        results.addView(Ui.text(this, "النتائج: " + txnCount + " حركة و" + debtCount + " دين"
                + " · من " + Util.date(fromTs) + " إلى " + Util.date(toTs), 12, Ui.MUTED, false));

        if (found.isEmpty()) {
            LinearLayout e = Ui.card(this);
            e.addView(Ui.muted(this, "مفيش نتائج. جرّب كلمة أقل أو وسّع المدة.", 13));
            results.addView(e, Rows.blockSmall(this));
            return;
        }
        for (Object o : found) {
            if (o instanceof Db.Txn) {
                final Db.Txn t = (Db.Txn) o;
                results.addView(Rows.txn(this, t, Rows.kindLabel(t),
                        v -> Tabs.txnActions(this, t, new Runnable() {
                            @Override
                            public void run() {
                                runSearch();
                            }
                        })), Rows.blockSmall(this));
            } else if (o instanceof Db.Debt) {
                results.addView(Rows.debt(this, (Db.Debt) o, null), Rows.blockSmall(this));
            }
        }
    }

    @Override
    protected int litTab() {
        return 0;
    }
}
