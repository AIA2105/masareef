package com.instinct.masareef;

import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * One bill's own page: what it is expected to be, whether this month is settled, and every
 * payment behind it, newest first. A bill that came in higher than expected shows the payment and
 * the top-up as two rows, so the difference is on the record and not in his head.
 */
public class BillActivity extends BaseActivity {

    private long billId;

    @Override
    protected void build() {
        billId = getIntent() == null ? 0 : getIntent().getLongExtra("bill", 0);
        Db.Recur r = billId > 0 ? db.recur(billId) : null;
        if (r == null) {
            finish();
            return;
        }
        setTitleText(r.name);
        paint(r);
    }

    @Override
    protected int litTab() {
        return 3;
    }

    /** The floating add button belongs to the root screen only. */
    @Override
    protected Runnable addAction() {
        return null;
    }

    private void paint(final Db.Recur r) {
        page.removeAllViews();
        final String month = Util.monthKey(System.currentTimeMillis());
        final boolean paid = db.recurSettledIn(r, month);
        final double paidSoFar = r.id > 0 ? db.recurPaidIn(r, month) : 0;
        final double left = Math.max(0, r.amount - paidSoFar);

        // the summary: the bill's own figure, the state as one word, and when it falls due
        LinearLayout sum = Ui.card(this);
        LinearLayout top = Ui.horizontal(this);
        top.addView(Ui.text(this, "المتوقع", 12.5f, Ui.MUTED, false),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        // the chip says only what the figure above it cannot: settled, or what is still owed
        String chip = paid ? "مسددة"
                : paidSoFar > 0.004 ? "فاضل " + Util.num(left) : "مستحقة";
        TextView state = Ui.text(this, chip, 11.5f, Ui.PRIMARY, true);
        state.setBackground(Ui.round(Ui.SOFT, Ui.RADIUS_FULL, this));
        state.setPadding(Ui.dp(this, 10), Ui.dp(this, 3), Ui.dp(this, 10), Ui.dp(this, 3));
        top.addView(state);
        sum.addView(top);

        LinearLayout fig = Ui.horizontal(this);
        TextView value = Ui.text(this, Util.num(r.amount), 28, Ui.TEXT, true);
        value.setTypeface(Ui.face(this, true));
        Ui.ltr(value);
        fig.addView(value);
        TextView cur = Ui.text(this, " " + db.currency(), 13, Ui.MUTED, false);
        cur.setPadding(0, Ui.dp(this, 8), 0, 0);
        fig.addView(cur);
        fig.setPadding(0, Ui.dp(this, 4), 0, 0);
        sum.addView(fig);

        sum.addView(Ui.text(this, "يوم " + r.dueDay + " من الشهر · "
                + ("sub".equals(r.kind) ? "اشتراك" : "فاتورة") + (r.active ? "" : " · موقوف"),
                12.5f, Ui.FAINT, false));
        page.addView(sum, Rows.blockSmall(this));

        List<Db.Txn> pays = r.id > 0 ? db.recurPayments(r.id) : new ArrayList<Db.Txn>();
        page.addView(Rows.sectionHead(this, "الدفعات", countLabel(pays.size()), null));

        if (pays.isEmpty()) {
            LinearLayout e = Ui.card(this);
            e.addView(Ui.muted(this, "مفيش دفعات مسجلة للفاتورة دي."));
            page.addView(e, Rows.blockSmall(this));
        }

        // a row is a top-up when its own month was already covered before it was paid, so the
        // extra over the estimate has a name on the record instead of being a mystery number
        double[] before = new double[pays.size()];
        double run = 0;
        String runMonth = null;
        for (int i = pays.size() - 1; i >= 0; i--) {
            Db.Txn t = pays.get(i);
            String mk = Util.monthKey(t.ts);
            if (runMonth == null || !runMonth.equals(mk)) {
                run = 0;
                runMonth = mk;
            }
            before[i] = run;
            run += t.amount;
        }
        for (int i = 0; i < pays.size(); i++) {
            page.addView(paymentRow(pays.get(i), before[i] >= r.amount - 0.004),
                    Rows.blockSmall(this));
        }

        Button pay = Ui.button(this, Tabs.billPayWord(db, r, paid, month),
                v -> Tabs.payRecur(this, r, this::rebuild));
        if (paid) {
            // a settled bill keeps its way in, quietly: a top-up is allowed but it is not the point
            pay.setBackground(Ui.round(Ui.SOFT, Ui.RADIUS_FULL, this));
            pay.setTextColor(Ui.PRIMARY);
        }
        page.addView(pay, Rows.block(this, 12));

        LinearLayout acts = Ui.horizontal(this);
        acts.setGravity(Gravity.CENTER);
        acts.addView(action("تعديل", v -> Tabs.editRecur(this, r, this::rebuild)));
        acts.addView(action(r.active ? "إيقاف" : "تنشيط", v -> {
            db.updateRecur(r.id, r.name, r.amount, r.dueDay, r.accountId, r.note, !r.active);
            rebuild();
        }));
        acts.addView(action("حذف", v -> confirm("حذف", "هيتشال من القائمة. متأكد؟", () -> {
            db.deleteRecur(r.id);
            finish();
        })));
        page.addView(acts, Rows.block(this, 12));
    }

    /** One payment: where it left from and how much, then the day, then what it was. */
    private LinearLayout paymentRow(Db.Txn t, boolean topUp) {
        LinearLayout row = Ui.card(this);
        row.setPadding(Ui.dp(this, Ui.PAD_H), Ui.dp(this, Ui.PAD_V),
                Ui.dp(this, Ui.PAD_H), Ui.dp(this, Ui.PAD_V));

        LinearLayout line1 = Ui.horizontal(this);
        String where = t.accountName == null || t.accountName.length() == 0
                ? "غير محسوبة" : t.accountName;
        line1.addView(Ui.text(this, where, 15, Ui.TEXT, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView amount = Ui.text(this, Util.num(t.amount), 15, Ui.TEXT, true);
        amount.setTypeface(Ui.face(this, true));
        Ui.ltr(amount);
        line1.addView(amount);
        row.addView(line1);

        row.addView(Ui.text(this, Util.date(t.ts), 12.5f, Ui.MUTED, false));
        row.addView(Ui.text(this, topUp ? "زيادة عن المتوقع" : "دفعة على الفاتورة",
                11.5f, Ui.FAINT, false));
        return row;
    }

    private TextView action(String label, View.OnClickListener l) {
        TextView t = Ui.text(this, label, 12.5f, Ui.MUTED, false);
        t.setPadding(Ui.dp(this, 14), Ui.dp(this, 8), Ui.dp(this, 14), Ui.dp(this, 8));
        t.setOnClickListener(l);
        Ui.press(t);
        return t;
    }

    /** How many payments there are, in the words the number asks for. */
    private static String countLabel(int n) {
        if (n <= 0) return null;
        if (n == 1) return "دفعة واحدة";
        if (n == 2) return "دفعتين";
        if (n <= 10) return n + " دفعات";
        return n + " دفعة";
    }
}
