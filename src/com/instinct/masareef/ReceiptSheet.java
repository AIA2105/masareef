package com.instinct.masareef;

import android.app.AlertDialog;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The receipt sheet: what paper it is (فاتورة or كشف), the amount on the pad he already uses, an
 * optional بيان, the day, and the account it came out of. The button says what the item becomes,
 * so the sum is visible before anything is saved.
 *
 * It serves both ways in. A receipt added to an item he already has passes its id; the first
 * receipt of a brand-new item passes 0 and the item's title, and saving is what creates the item
 * - so an item never exists with nothing in it.
 */
class ReceiptSheet {

    interface Done {
        void saved(long claimId);
    }

    static void show(final BaseActivity a, final long claimId, final String newName,
                     final Db.ClaimReceipt editing, final Done done) {
        final Db db = Db.get(a);
        final Db.Claim claim = claimId > 0 ? db.claim(claimId) : null;
        final boolean paid = claim == null || claim.isPaid();

        final long[] acc = {editing != null ? editing.accountId
                : claim != null ? defaultAccount(db, claim) : firstAccount(db)};
        final long[] when = {editing != null ? editing.ts : System.currentTimeMillis()};
        final String[] kind = {editing != null ? editing.kind : Db.KIND_BILL};

        LinearLayout box = Ui.vertical(a);
        box.setPadding(Ui.dp(a, 16), Ui.dp(a, 8), Ui.dp(a, 16), 0);

        // ---- the kind of paper: the two he named, one tap each
        box.addView(Ui.text(a, "نوع الإيصال", 11.5f, Ui.MUTED, false), Rows.blockSmall(a));
        final TextView[] chips = new TextView[2];
        LinearLayout kinds = Ui.horizontal(a);
        String[] names = {"فاتورة", "كشف"};
        String[] values = {Db.KIND_BILL, Db.KIND_VISIT};
        for (int i = 0; i < names.length; i++) {
            final String value = values[i];
            final TextView chip = Ui.text(a, names[i], 12.5f, Ui.MUTED, true);
            chip.setGravity(Gravity.CENTER);
            chip.setPadding(Ui.dp(a, 8), Ui.dp(a, 11), Ui.dp(a, 8), Ui.dp(a, 11));
            chip.setOnClickListener(v -> {
                kind[0] = value;
                for (int j = 0; j < chips.length; j++) Ui.chipInk(chips[j], values[j].equals(kind[0]));
            });
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            p.leftMargin = Ui.dp(a, 4);
            p.rightMargin = Ui.dp(a, 4);
            chips[i] = chip;
            kinds.addView(chip, p);
        }
        box.addView(kinds, Rows.blockSmall(a));
        for (int i = 0; i < chips.length; i++) Ui.chipInk(chips[i], values[i].equals(kind[0]));

        final ClaimPad pad = new ClaimPad(a, db.currency());
        box.addView(pad.view());
        // correcting a receipt starts from the figure it already carries, never from 0
        if (editing != null) pad.set(ClaimPad.trim(editing.amount));

        box.addView(Ui.text(a, "البيان (اختياري)", 11.5f, Ui.MUTED, false), Rows.blockSmall(a));
        final EditText noteField = a.input("زي إيه؟", InputType.TYPE_CLASS_TEXT);
        if (editing != null && editing.note.length() > 0) noteField.setText(editing.note);
        box.addView(noteField, Rows.blockSmall(a));

        box.addView(Ui.text(a, "التاريخ", 11.5f, Ui.MUTED, false), Rows.blockSmall(a));
        final TextView dateRow = Ui.text(a, Util.date(when[0]), 14.5f, Ui.TEXT, true);
        dateRow.setBackground(Ui.roundStroke(Ui.CARD, Ui.LINE, 14, a));
        dateRow.setPadding(Ui.dp(a, 14), Ui.dp(a, 12), Ui.dp(a, 14), Ui.dp(a, 12));
        dateRow.setOnClickListener(v -> a.pickDate(when[0], ts -> {
            when[0] = ts;
            dateRow.setText(Util.date(ts));
        }));
        box.addView(dateRow, Rows.blockSmall(a));

        if (paid) {
            box.addView(Ui.text(a, "خرج من", 11.5f, Ui.MUTED, false), Rows.blockSmall(a));
            final TextView accRow = Ui.text(a, accountName(db, acc[0]), 14.5f, Ui.TEXT, true);
            accRow.setBackground(Ui.roundStroke(Ui.CARD, Ui.LINE, 14, a));
            accRow.setPadding(Ui.dp(a, 14), Ui.dp(a, 12), Ui.dp(a, 14), Ui.dp(a, 12));
            accRow.setOnClickListener(v -> pickAccount(a, db, acc, name -> accRow.setText(name)));
            box.addView(accRow, Rows.blockSmall(a));
        }

        ScrollView sc = new ScrollView(a);
        sc.addView(box);

        final AlertDialog dlg = new AlertDialog.Builder(a)
                .setTitle(editing == null ? "إيصال جديد" : "تعديل الإيصال")
                .setView(sc)
                .setPositiveButton("حفظ", null)
                .setNegativeButton("إلغاء", null)
                .create();
        dlg.setOnShowListener(d -> {
            final android.widget.Button ok = dlg.getButton(AlertDialog.BUTTON_POSITIVE);
            final double base = claim == null ? 0 : claim.amount;
            final Runnable label = () -> {
                double v = pad.value();
                String text = editing == null ? "أضف" : "احفظ";
                if (pad.hasValue() && v > 0) {
                    text += " · البند يبقى " + Util.num(base + v
                            - (editing == null ? 0 : editing.amount));
                }
                ok.setText(text);
            };
            label.run();
            pad.setOnChange(label);
            ok.setOnClickListener(v -> {
                double amount = pad.value();
                if (!pad.hasValue() || amount <= 0) {
                    a.toast("اكتب المبلغ");
                    return;
                }
                if (paid && acc[0] <= 0) {
                    a.toast("اختار الحساب");
                    return;
                }
                String n = noteField.getText().toString().trim();
                long id = claimId;
                if (claim == null) {
                    // the item is born with its first receipt, on that receipt's own day
                    id = db.addClaim("paid", newName, 0, 0, when[0], 0, "");
                    db.addClaimReceipt(id, amount, n, acc[0], when[0], kind[0]);
                } else if (editing == null) {
                    db.addClaimReceipt(claimId, amount, n, acc[0], when[0], kind[0]);
                } else {
                    db.updateClaimReceipt(editing.id, amount, n, acc[0], when[0], kind[0]);
                }
                dlg.dismiss();
                if (done != null) done.saved(id);
            });
        });
        dlg.show();
    }

    private static long firstAccount(Db db) {
        List<Db.Account> accs = db.accounts(true);
        return accs.isEmpty() ? 0 : accs.get(0).id;
    }

    /** The account that carried the rest of the item, so a second receipt needs no tap. */
    private static long defaultAccount(Db db, Db.Claim claim) {
        LinkedHashMap<Long, Double> src = db.claimSources(claim.id);
        for (Map.Entry<Long, Double> e : src.entrySet()) return e.getKey();
        return claim.accountId;
    }

    private static String accountName(Db db, long id) {
        Db.Account acc = id > 0 ? db.account(id) : null;
        return acc == null ? "اختار الحساب" : acc.name;
    }

    interface Picked {
        void picked(String name);
    }

    private static void pickAccount(final BaseActivity a, final Db db, final long[] slot,
                                    final Picked cb) {
        final List<Db.Account> all = new ArrayList<Db.Account>(db.accounts(true));
        if (all.isEmpty()) {
            a.toast("ضيف حساب الأول");
            return;
        }
        String[] names = new String[all.size()];
        for (int i = 0; i < all.size(); i++) names[i] = Tabs.payLabel(all.get(i), false);
        new AlertDialog.Builder(a).setTitle("خرج من")
                .setItems(names, (d, w) -> {
                    slot[0] = all.get(w).id;
                    cb.picked(all.get(w).name);
                }).show();
    }
}
