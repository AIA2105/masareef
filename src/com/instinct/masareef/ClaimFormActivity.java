package com.instinct.masareef;

import android.text.InputType;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

/**
 * The add form for a company claim, and the place an item is renamed.
 *
 * Two kinds that behave differently:
 *   دفعت من جيبي  - the money leaves the chosen account now (cash, wallet, bank or the card,
 *                   where it becomes card debt exactly like any purchase)
 *   من غير دفع    - no account is touched at all; only an expected date is recorded
 *
 * The title is picked, not typed: the three he named are one tap each, and «أخرى» is the way out
 * for anything else. In edit mode the money is not here at all - an item's figure is its
 * receipts - so the form only corrects the name.
 */
public class ClaimFormActivity extends BaseActivity {

    /**
     * The two sets of titles are not the same: a claim is a
     * treatment, an expense is training or anything else. The last chip of each opens a field
     * instead of a name.
     */
    private static final String[] TITLES_CLAIM = {"علاج شخصي", "علاج عائلي", "أخرى"};
    private static final String[] TITLES_EXPENSE = {"تدريب", "أخرى"};
    private static final String OTHER = "أخرى";

    private boolean free;
    private long accountId;
    private long editId;
    private String existingNote = "";
    private long dateTs = System.currentTimeMillis();
    private long expectedTs;

    private String pick;          // the chosen title, or OTHER
    private EditText amount;
    private EditText name;
    private String amountText = "";
    private String nameText = "";

    @Override
    protected boolean rebuildOnResume() {
        return false;   // a rebuild would wipe what he is typing
    }

    @Override
    protected void build() {
        free = getIntent().getLongExtra("free", 0) == 1;
        editId = getIntent().getLongExtra("edit", 0);
        if (editId > 0) {
            Db.Claim k = db.claim(editId);
            if (k == null) {
                toast("البند مش موجود");
                finish();
                return;
            }
            free = !k.isPaid();
            nameText = k.name;
            existingNote = k.note;
            for (String t : titlesFor()) {
                if (t.equals(k.name)) pick = t;
            }
            if (pick == null) {
                pick = OTHER;
                nameText = k.name;
            }
            setTitleText("تعديل البند");
        } else {
            setTitleText(free ? "مصروف جديد" : "استرداد جديد");
        }
        if (accountId == 0) accountId = firstPersonal();
        // the first title is already the answer for most of what he records, so it starts chosen
        if (pick == null) pick = titlesFor()[0];
        paint();
    }

    private long firstPersonal() {
        List<Db.Account> accs = db.accounts(true);
        return accs.isEmpty() ? 0 : accs.get(0).id;
    }

    /** Keeps what is typed before the page is redrawn for a picker. */
    private void repaint() {
        if (amount != null) amountText = amount.getText().toString();
        if (name != null) nameText = name.getText().toString();
        paint();
    }

    private void paint() {
        page.removeAllViews();

        // ---- amount: only when recording something new; an item's figure is its receipts
        if (editId == 0) {
            page.addView(section("المبلغ"));
            amount = moneyInput("");
            amount.setTextSize(26);
            amount.setGravity(Gravity.CENTER);
            if (amountText.length() > 0) amount.setText(amountText);
            page.addView(amount, Rows.blockSmall(this));
        }

        // ---- the title: one tap each, and a field only when he picks «أخرى»
        page.addView(section(free ? "نوع المصروف" : "البند"));
        page.addView(titles(), Rows.blockSmall(this));
        if (OTHER.equals(pick)) {
            name = input("عنوان البند", InputType.TYPE_CLASS_TEXT);
            if (nameText.length() > 0) name.setText(nameText);
            page.addView(name, Rows.blockSmall(this));
        } else {
            page.addView(Ui.muted(this, "اختار عنوان، أو «أخرى» وتكتب انت العنوان.", 11.5f),
                    Rows.blockSmall(this));
        }

        if (editId == 0) {
            if (!free) {
                page.addView(section("الحساب"));
                TextView acc = Ui.text(this, accountLabel(), 14.5f, Ui.TEXT, true);
                acc.setBackground(Ui.roundStroke(Ui.CARD, Ui.LINE, 14, this));
                acc.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 12));
                acc.setOnClickListener(v -> pickAccount());
                page.addView(acc, Rows.blockSmall(this));
            }

            page.addView(section("التاريخ"));
            TextView day = Ui.text(this, Util.date(dateTs), 14.5f, Ui.TEXT, true);
            day.setBackground(Ui.roundStroke(Ui.CARD, Ui.LINE, 14, this));
            day.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 12));
            day.setOnClickListener(v -> pickDate(dateTs, ts -> {
                dateTs = ts;
                repaint();
            }));
            page.addView(day, Rows.blockSmall(this));

            if (free) {
                page.addView(Ui.muted(this, "المصروف مبلغ واحد، مش بند فيه إيصالات. "
                        + "لو جاله أكتر من ورقة، سجّل الاسترداد مش المصروف.", 11.5f),
                        Rows.blockSmall(this));
            } else {
                page.addView(Ui.muted(this, "لو اتدفع بالكارت، بيتسجل دين على الكارت زي أي مصروف، "
                        + "ومش بيتحسب في صرفت.", 11.5f), Rows.blockSmall(this));
            }
        } else {
            page.addView(Ui.muted(this, "المبلغ جوه الإيصالات. عدّل إيصال من صفحة البند "
                    + "لو المبلغ غلط.", 11.5f), Rows.blockSmall(this));
        }

        page.addView(Ui.button(this, editId > 0 ? "احفظ" : "سجّل البند", v -> save()),
                Rows.block(this, 16));
    }

    /** The titles of the kind he is recording, side by side, the chosen one filled. */
    private String[] titlesFor() {
        return free ? TITLES_EXPENSE : TITLES_CLAIM;
    }

    private LinearLayout titles() {
        LinearLayout row = Ui.horizontal(this);
        for (final String t : titlesFor()) {
            final boolean on = t.equals(pick);
            TextView chip = Ui.text(this, t, 12.5f, on ? Ui.PRIMARY : Ui.MUTED, true);
            chip.setGravity(Gravity.CENTER);
            chip.setBackground(Ui.round(on ? Ui.SOFT : Ui.SEG, 999, this));
            chip.setPadding(Ui.dp(this, 8), Ui.dp(this, 11), Ui.dp(this, 8), Ui.dp(this, 11));
            chip.setSingleLine(true);
            chip.setOnClickListener(v -> {
                pick = t;
                if (name != null) nameText = name.getText().toString();
                paint();
            });
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            p.leftMargin = Ui.dp(this, 4);
            p.rightMargin = Ui.dp(this, 4);
            row.addView(chip, p);
        }
        return row;
    }

    private String accountLabel() {
        Db.Account a = accountId > 0 ? db.account(accountId) : null;
        return a == null ? "اختار الحساب" : Tabs.payLabel(a, false);
    }

    private void pickAccount() {
        final List<Db.Account> all = db.accounts(false);
        if (all.isEmpty()) {
            toast("ضيف حساب الأول");
            return;
        }
        final String[] names = new String[all.size()];
        for (int i = 0; i < all.size(); i++) names[i] = Tabs.payLabel(all.get(i), false);
        new android.app.AlertDialog.Builder(this)
                .setTitle("الحساب")
                .setItems(names, (d, w) -> {
                    accountId = all.get(w).id;
                    repaint();
                }).show();
    }

    private void save() {
        if (pick == null) {
            toast("اختار عنوان البند");
            return;
        }
        String n = pick;
        if (OTHER.equals(pick)) {
            n = name == null ? "" : name.getText().toString().trim();
            if (n.length() == 0) {
                toast("اكتب عنوان البند");
                return;
            }
        }
        if (editId > 0) {
            db.renameClaim(editId, n, existingNote);
            toast("اتحفظ");
            finish();
            return;
        }
        double v = Util.parseAmount(amount.getText().toString());
        if (Double.isNaN(v) || v <= 0) {
            toast("اكتب المبلغ");
            return;
        }
        if (!free && accountId <= 0) {
            toast("اختار الحساب");
            return;
        }
        db.addClaim(free ? "free" : "paid", n, v, free ? 0 : accountId, dateTs, 0, "");
        toast(free ? "اتسجل · مستني " + Util.num(v) : "اتسجل · خرج " + Util.num(v));
        finish();
    }
}
