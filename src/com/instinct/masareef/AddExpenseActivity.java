package com.instinct.masareef;

import android.graphics.Color;
import android.graphics.Typeface;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * Add a movement: an expense, an income or a transfer. The amount field is a keypad with an
 * explicit = key that evaluates expressions such as 12+35×2 before anything is saved.
 */
public class AddExpenseActivity extends BaseActivity {

    private static final int KIND_EXPENSE = 0, KIND_INCOME = 1, KIND_TRANSFER = 2;

    private int kind = KIND_EXPENSE;
    private final StringBuilder expr = new StringBuilder();
    private TextView amountView;
    private TextView errorView;
    private TextView exprView;
    private TextView accountLabel;
    private TextView accountedLabel;
    private TextView dueHint;
    private EditText note;
    private TextView dateLabel;
    private long dateTs = System.currentTimeMillis();

    private List<Db.Account> accounts = new ArrayList<Db.Account>();
    private int accountIndex = 0;
    private int toIndex = 1;
    private boolean accounted = true;
    private long presetAccount;
    private long toPreset;
    private boolean initDone;

    // > 0 when the screen was opened on an existing movement: the same fields, the same keypad,
    // and one row rewritten instead of a new one added
    private long editId;
    private Db.Txn editing;

    private String noteDraft = "";
    private long catId;
    private String category = "";
    private int installments = 1;
    private boolean countNow = false;   // card purchases count when settled unless he says otherwise

    @Override
    protected boolean rebuildOnResume() {
        return false;
    }

    @Override
    protected void build() {
        if (!initDone) {
            kind = getIntent().getIntExtra("kind", 0);
            presetAccount = getIntent().getLongExtra("account", 0);
            editId = getIntent().getLongExtra("txn", 0);
            initDone = true;
            if (editId > 0) editing = db.txn(editId);
            if (editing != null) {
                kind = "income".equals(editing.kind) ? KIND_INCOME
                        : "transfer".equals(editing.kind) ? KIND_TRANSFER : KIND_EXPENSE;
                presetAccount = editing.accountId;
                toPreset = editing.toAcc;
                catId = editing.catId;
                category = editing.category == null ? "" : editing.category;
                accounted = editing.accounted;
                countNow = editing.countNow;
                dateTs = editing.ts;
                noteDraft = editing.note == null ? "" : editing.note;
                expr.setLength(0);
                expr.append(plain(editing.amount));
            }
        }
        setTitleText(editing != null
                ? (kind == KIND_TRANSFER ? "تعديل التحويل"
                : kind == KIND_INCOME ? "تعديل الدخل" : "تعديل المصروف")
                : (kind == KIND_TRANSFER ? "تحويل بين الحسابات"
                : kind == KIND_INCOME ? "إضافة دخل" : "إضافة مصروف"));

        col0();
    }

    private void col0() {
        page.removeAllViews();

        if (editing == null) {
            page.addView(Ui.seg(this, new String[]{"مصروف", "دخل", "تحويل"}, kind, i -> {
                kind = i;
                accounted = true;
                installments = 1;
                catId = 0;
                category = "";
                rebuild();
            }), Rows.blockSmall(this));
        }

        // ---- amount: expression line, big result, keypad with =
        page.addView(section("المبلغ"));
        exprView = Ui.text(this, "", 14, Ui.MUTED, false);
        exprView.setGravity(Gravity.CENTER);
        exprView.setPadding(0, Ui.dp(this, 10), 0, 0);
        page.addView(exprView);

        amountView = Ui.text(this, "0", 34, Ui.TEXT, true);
        amountView.setTypeface(Ui.face(this, true));
        amountView.setGravity(Gravity.CENTER);
        page.addView(amountView, Rows.blockSmall(this));

        // the reason a save was refused stays on the screen; a toast disappears before he reads it
        errorView = Ui.text(this, "", 12.5f, Ui.RED, false);
        errorView.setGravity(Gravity.CENTER);
        errorView.setVisibility(View.GONE);
        page.addView(errorView, Rows.blockSmall(this));

        page.addView(keypad(), Rows.blockSmall(this));

        if (kind != KIND_TRANSFER) {
            // ---- category chips from the database
            page.addView(section(kind == KIND_INCOME ? "مصدر الدخل" : "التصنيف"));
            LinearLayout chipsRow = null;
            List<Db.Category> cats = db.categories(kind == KIND_INCOME ? "income" : "expense");
            int i = 0;
            for (final Db.Category c : cats) {
                if (!c.active) continue;
                if (i % 4 == 0) {
                    chipsRow = Ui.horizontal(this);
                    page.addView(chipsRow, Rows.blockSmall(this));
                }
                TextView chip = Ui.text(this, c.name, 12, c.id == catId ? Color.WHITE : Ui.TEXT,
                        c.id == catId);
                chip.setBackground(Ui.round(c.id == catId ? Ui.PRIMARY : Ui.CARD, 14, this));
                chip.setPadding(Ui.dp(this, 10), Ui.dp(this, 8), Ui.dp(this, 10), Ui.dp(this, 8));
                chip.setGravity(Gravity.CENTER);
                chip.setOnClickListener(v -> {
                    catId = c.id;
                    category = c.name;
                    rebuild();
                });
                LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                p.leftMargin = Ui.dp(this, 3);
                p.rightMargin = Ui.dp(this, 3);
                chipsRow.addView(chip, p);
                i++;
            }
        }

        // ---- accounts and the accounted choice
        // income only lands in a personal account; a card can be charged or paid, not credited
        accounts = db.accounts(kind == KIND_INCOME);
        if (!initDone) {
            initDone = true;
        }
        if (accountIndex >= accounts.size()) accountIndex = 0;
        if (toIndex >= accounts.size()) toIndex = 0;
        if (presetAccount > 0) {
            for (int k = 0; k < accounts.size(); k++) {
                if (accounts.get(k).id == presetAccount) accountIndex = k;
            }
            presetAccount = 0;
        }
        if (toPreset > 0) {
            for (int k = 0; k < accounts.size(); k++) {
                if (accounts.get(k).id == toPreset) toIndex = k;
            }
            toPreset = 0;
        }

        page.addView(section(kind == KIND_TRANSFER ? "من حساب" : "الحساب"));
        accountLabel = Ui.text(this, accountName(accountIndex), 14.5f, Ui.TEXT, true);
        accountLabel.setBackground(Ui.roundStroke(Ui.CARD, Ui.LINE, 14, this));
        accountLabel.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 12));
        accountLabel.setOnClickListener(v -> pickAccount(false));
        page.addView(accountLabel, Rows.blockSmall(this));

        if (kind == KIND_TRANSFER) {
            page.addView(section("إلى حساب"));
            TextView toLabel = Ui.text(this, accountName(toIndex), 14.5f, Ui.TEXT, true);
            toLabel.setBackground(Ui.roundStroke(Ui.CARD, Ui.LINE, 14, this));
            toLabel.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 12));
            toLabel.setOnClickListener(v -> pickAccount(true));
            page.addView(toLabel, Rows.blockSmall(this));
        } else {
            page.addView(section("تأثيره على الحساب"));
            accountedLabel = Ui.text(this, accounted ? "محسوب — يخصم من الرصيد" : "غير محسوب — مش بيأثر على أي رصيد",
                    13.5f, accounted ? Ui.TEXT : Ui.MUTED, true);
            accountedLabel.setBackground(Ui.roundStroke(Ui.CARD, Ui.LINE, 14, this));
            accountedLabel.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 12));
            accountedLabel.setOnClickListener(v -> new android.app.AlertDialog.Builder(this)
                    .setTitle("تأثيره على الحساب")
                    .setItems(new String[]{"محسوب في الرصيد", "معاملة غير محسوبة"}, (d, w) -> {
                        accounted = w == 0;
                        rebuild();
                    }).show());
            page.addView(accountedLabel, Rows.blockSmall(this));
        }

        dueHint = Ui.muted(this, "", 11.5f);
        page.addView(dueHint, Rows.blockSmall(this));

        // ---- installments, card expenses only
        if (kind == KIND_EXPENSE && accountIndex < accounts.size()
                && accounts.get(accountIndex).isCard()) {
            page.addView(section("متى يتحسب على فلوسك؟"));
            page.addView(Ui.seg(this, new String[]{"وقت السداد", "دلوقتي"}, countNow ? 1 : 0, i -> {
                countNow = i == 1;
                rebuild();
            }), Rows.blockSmall(this));
            if (editing == null) {
                page.addView(section("تقسيط"));
                page.addView(Ui.seg(this, new String[]{"دفعة واحدة", "3 شهور", "6 شهور", "12 شهر"},
                        installments == 1 ? 0 : installments == 3 ? 1 : installments == 6 ? 2 : 3,
                        i -> {
                            installments = i == 0 ? 1 : i == 1 ? 3 : i == 2 ? 6 : 12;
                            rebuild();
                        }), Rows.blockSmall(this));
            }
        }

        // ---- note and date
        page.addView(section("البيان"));
        note = input("", InputType.TYPE_CLASS_TEXT);
        note.setText(noteDraft);
        note.addTextChangedListener(new android.text.TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {
            }

            @Override
            public void onTextChanged(CharSequence s, int a, int b, int c) {
            }

            @Override
            public void afterTextChanged(android.text.Editable s) {
                noteDraft = s.toString();
            }
        });
        page.addView(note, Rows.blockSmall(this));
        page.addView(Ui.muted(this, "مثال: غدا مع الشغل", 11.5f), Rows.blockSmall(this));

        page.addView(section("التاريخ"));
        // a field with a calendar on it, so it reads as something he can change and not as a
        // stamp the app put there: the day of the movement is his to set
        LinearLayout dateRow = Ui.horizontal(this);
        dateRow.setGravity(Gravity.CENTER_VERTICAL);
        dateRow.setBackground(Ui.roundStroke(Ui.CARD, Ui.LINE, 14, this));
        dateRow.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 12));
        dateRow.addView(new IconView(this, IconView.CALENDAR, Ui.MUTED, 18),
                new LinearLayout.LayoutParams(Ui.dp(this, 18), Ui.dp(this, 18)));
        dateLabel = Ui.text(this, Tabs.dateText(dateTs), 14, Ui.TEXT, false);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        dlp.setMarginStart(Ui.dp(this, 10));
        dateRow.addView(dateLabel, dlp);
        dateRow.setOnClickListener(v -> pickDate(dateTs, ts -> {
            dateTs = ts;
            dateLabel.setText(Tabs.dateText(ts));
            updateHint();
        }));
        page.addView(dateRow, Rows.blockSmall(this));

        page.addView(Ui.button(this, editing != null ? "احفظ التعديل"
                        : kind == KIND_TRANSFER ? "حفظ التحويل"
                        : kind == KIND_INCOME ? "حفظ الدخل" : "حفظ المصروف",
                v -> save()), Rows.block(this));

        refreshAmount();
        updateHint();
    }

    private String accountName(int idx) {
        if (accounts.isEmpty() || idx >= accounts.size()) return "مفيش حساب — ضيف حساب الأول";
        Db.Account a = accounts.get(idx);
        return a.name + (a.isCard() ? " · " + Util.num(a.outstanding) + " مستحق"
                : " · " + Util.num(a.balance));
    }

    private void pickAccount(final boolean target) {
        if (accounts.isEmpty()) {
            toast("ضيف حساب الأول");
            return;
        }
        final String[] names = new String[accounts.size()];
        for (int i = 0; i < accounts.size(); i++) {
            Db.Account a = accounts.get(i);
            names[i] = a.name + (a.isCard() ? " · " + Util.num(a.outstanding)
                    : " · " + Util.num(a.balance));
        }
        new android.app.AlertDialog.Builder(this)
                .setTitle(target ? "إلى حساب" : "من حساب")
                .setItems(names, (d, w) -> {
                    if (target) toIndex = w;
                    else accountIndex = w;
                    rebuild();
                }).show();
    }

    private void updateHint() {
        if (dueHint == null) return;
        if (kind == KIND_TRANSFER) {
            dueHint.setText("التحويل بينقل المبلغ من حساب لحساب. مش مصروف ومش دخل، "
                    + "ومش بيظهر في التقارير.");
            return;
        }
        if (accounts.isEmpty() || accountIndex >= accounts.size()) {
            dueHint.setText("");
            return;
        }
        Db.Account acc = accounts.get(accountIndex);
        if (!accounted) {
            dueHint.setText("هيتسجل في القوائم لكن مش هيخصم من أي رصيد ولا من الميزانية.");
        } else if (acc.isCard()) {
            long due = Credit.dueDateFor(dateTs);
            String extra = installments > 1
                    ? " · " + installments + " أقساط، أولها " + Util.dateShort(due) : "";
            dueHint.setText("هيتسجل على " + acc.name + " · الاستحقاق " + Util.date(due) + extra
                    + (countNow ? " · بيتحسب في مصاريف الشهر ده"
                    : " · مش هيتحسب في المصاريف غير وقت السداد"));
        } else {
            dueHint.setText("");
        }
    }

    // ---------------- keypad ----------------
    private LinearLayout keypad() {
        LinearLayout box = Ui.vertical(this);
        String[][] rows = {
                {"7", "8", "9", "÷"},
                {"4", "5", "6", "×"},
                {"1", "2", "3", "-"},
                {"0", ".", "⌫", "+"},
        };
        for (String[] rowKeys : rows) {
            LinearLayout row = Ui.horizontal(this);
            row.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
            for (final String k : rowKeys) {
                Button b = new Button(this);
                b.setText(k);
                b.setTextSize(19);
                b.setAllCaps(false);
                boolean isOp = "+-×÷".contains(k) && k.length() == 1;
                b.setTextColor(isOp ? Ui.PRIMARY : Ui.TEXT);
                b.setBackground(Ui.round(isOp ? Ui.SOFT : Ui.CARD, 16, this));
                b.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 6));
                b.setOnClickListener(v -> key(k));
                LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                        0, Ui.dp(this, 46), 1f);
                p.leftMargin = Ui.dp(this, 3);
                p.rightMargin = Ui.dp(this, 3);
                p.topMargin = Ui.dp(this, 5);
                row.addView(b, p);
            }
            box.addView(row);
        }
        // the = key spans the full width
        Button eq = new Button(this);
        eq.setText("=");
        eq.setTextSize(18);
        eq.setAllCaps(false);
        eq.setTextColor(Color.WHITE);
        eq.setBackground(Ui.round(Ui.PRIMARY_FILL, 16, this));
        eq.setOnClickListener(v -> equals());
        LinearLayout.LayoutParams ep = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 48));
        ep.topMargin = Ui.dp(this, 6);
        box.addView(eq, ep);
        return box;
    }

    private void key(String k) {
        if ("⌫".equals(k)) {
            if (expr.length() > 0) expr.deleteCharAt(expr.length() - 1);
        } else {
            expr.append(k);
        }
        refreshAmount();
    }

    private void equals() {
        double v = Calc.eval(expr.toString());
        if (Double.isNaN(v)) {
            toast("الصيغة مش مظبوطة");
            return;
        }
        expr.setLength(0);
        expr.append(trim(v));
        refreshAmount();
    }

    /** The amount as the keypad holds it: digits and a dot, nothing a calculator would trip on. */
    private static String plain(double v) {
        if (Math.abs(v - Math.rint(v)) < 0.0001) return String.valueOf((long) Math.rint(v));
        return String.valueOf(v);
    }

    private void refreshAmount() {
        String raw = expr.length() == 0 ? "" : expr.toString();
        amountView.setText(raw.length() == 0 ? "0" : raw);
        if (errorView != null) errorView.setVisibility(View.GONE);
        double v = Calc.eval(raw);
        boolean hasOp = raw.replaceAll("[0-9.]", "").length() > 0;
        exprView.setText(raw.length() == 0 || Double.isNaN(v) || !hasOp
                ? "" : "= " + trim(v));
    }

    private static String trim(double v) {
        if (Math.abs(v - Math.rint(v)) < 0.000001) return String.valueOf((long) Math.rint(v));
        return String.format(java.util.Locale.US, "%.2f", v);
    }

    private void showError(String message) {
        if (errorView == null) return;
        errorView.setText(message);
        errorView.setVisibility(View.VISIBLE);
    }

    // ---------------- save ----------------
    private void save() {
        double amount = Calc.eval(expr.toString());
        if (Double.isNaN(amount) || amount <= 0) {
            showError("اكتب مبلغ صحيح");
            return;
        }
        if (accounts.isEmpty()) {
            showError("ضيف حساب الأول");
            return;
        }
        long ts = dateTs;
        if (Util.startOfDay(ts) == Util.startOfDay(System.currentTimeMillis())) {
            ts = System.currentTimeMillis();
        }
        String n = note == null ? "" : note.getText().toString().trim();

        if (editing != null) {
            // the account the row sits on must still be on the list: without it the form would
            // silently move the movement to whichever account happens to be first
            boolean known = false;
            for (Db.Account x : accounts) {
                if (x.id == editing.accountId) known = true;
            }
            if (!known) {
                showError("حساب الحركة دي مش موجود، فمش هينفع تتعدل");
                return;
            }
            Db.Account acc = accounts.get(accountIndex);
            long cid = catId > 0 ? catId : db.categoryIdByName(category);
            if (kind == KIND_TRANSFER) {
                long to = accounts.get(toIndex).id;
                if (to == acc.id) {
                    toast("اختار حسابين مختلفين");
                    return;
                }
                db.updateTxn(editId, acc.id, "transfer", amount, "", n, ts, 0, true, to, countNow);
            } else {
                db.updateTxn(editId, acc.id, kind == KIND_INCOME ? "income" : "expense", amount,
                        category, n, ts, cid, accounted, 0, countNow);
            }
            toast("اتعدلت الحركة");
            finish();
            return;
        }

        if (kind == KIND_TRANSFER) {
            if (toIndex == accountIndex) {
                toast("اختار حسابين مختلفين");
                return;
            }
            db.addTransfer(accounts.get(accountIndex).id, accounts.get(toIndex).id, amount, n, ts);
            toast("تم التحويل");
            finish();
            return;
        }

        Db.Account acc = accounts.get(accountIndex);
        long cid = catId > 0 ? catId : db.categoryIdByName(category);
        if (kind == KIND_EXPENSE && accounted && acc.isCard() && installments > 1) {
            db.addInstallments(acc.id, amount, installments, category, n, ts, cid, countNow);
            toast("اتقسمت " + installments + " أقساط على الكارت");
            finish();
            return;
        }
        if (kind == KIND_EXPENSE && acc.isCard()) {
            db.addCardExpense(acc.id, amount, category, n, ts, cid, countNow);
        } else {
            db.addTxnFull(acc.id, kind == KIND_INCOME ? "income" : "expense", amount, category, n, ts,
                    accounted, 0, cid);
        }
        toast(accounted ? (kind == KIND_INCOME ? "تم تسجيل الدخل" : "تم تسجيل المصروف")
                : "اتسجلت كمعاملة غير محسوبة");
        finish();
    }
}
