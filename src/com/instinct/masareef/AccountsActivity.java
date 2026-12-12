package com.instinct.masareef;

import android.app.AlertDialog;
import android.text.InputType;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;

import java.util.List;

public class AccountsActivity extends BaseActivity {

    @Override
    protected void build() {
        setTitleText("الحسابات");

        Db.Account card = db.card();
        // the card is not part of this total, so the caption says what it is, not what was taken off
        String caption = "الكارت مش محسوب في الرقم ده";
        page.addView(Ui.hero(this, "إجمالي الفلوس", Util.num(db.totalPersonal()), caption));

        List<Db.Account> all = db.accounts(false);
        page.addView(Rows.sectionHead(this, "شخصي", null, null));
        int personal = 0;
        for (final Db.Account a : all) {
            if (a.isCard()) continue;
            personal++;
            int color = a.balance >= 0 ? Ui.GREEN : Ui.RED;
            page.addView(Ui.tile(this, a.name, typeLabel(a.type), lastMove(a.id),
                    Util.num(a.balance), color,
                    v -> go(AccountDetailActivity.class, "account", a.id)), Rows.blockSmall(this));
        }
        if (personal == 0) {
            LinearLayout e = Ui.card(this);
            e.addView(Ui.muted(this, "مفيش حسابات شخصية. ضيف كاش أو محفظة أو إنستاباي.", 13));
            page.addView(e, Rows.blockSmall(this));
        }

        page.addView(Rows.sectionHead(this, "كريدت", null, null));
        int cards = 0;
        for (final Db.Account a : all) {
            if (!a.isCard()) continue;
            cards++;
            // the figure is the value column; the subtitle must not repeat it
            page.addView(Ui.tile(this, a.name, "المستحق على الكارت", lastMove(a.id),
                    Util.num(a.outstanding), a.outstanding > 0 ? Ui.RED : Ui.GREEN,
                    v -> go(AccountDetailActivity.class, "account", a.id)), Rows.blockSmall(this));
        }
        if (cards == 0) {
            LinearLayout e = Ui.card(this);
            e.addView(Ui.muted(this, "مفيش كارت مسجل.", 13));
            page.addView(e, Rows.blockSmall(this));
        }

        List<Db.Account> hidden = db.hiddenAccounts();
        if (!hidden.isEmpty()) {
            page.addView(Rows.sectionHead(this, "مخفية", "حركاتها لسه محسوبة", null));
            for (final Db.Account a : hidden) {
                page.addView(Ui.tile(this, a.name, "مخفي — اضغط ترجّعه", Util.num(a.balance), Ui.MUTED,
                        v -> new AlertDialog.Builder(this)
                                .setTitle("ترجّع " + a.name + "؟")
                                .setMessage("هيرجع يظهر في الحسابات وفي أي اختيار، برصيده اللي هو عليه.")
                                .setPositiveButton("رجّعه", (d, w) -> {
                                    db.showAccount(a.id);
                                    rebuild();
                                })
                                .setNegativeButton("سيبه", null)
                                .show()), Rows.blockSmall(this));
            }
        }

        page.addView(Ui.button(this, "+ حساب جديد", v -> addDialog()), Rows.block(this));
    }

    static String typeLabel(String type) {
        if ("cash".equals(type)) return "كاش";
        if ("wallet".equals(type)) return "محفظة إلكترونية";
        if ("bank".equals(type)) return "حساب بنكي";
        return "كريدت كارد";
    }

    private void addDialog() {
        LinearLayout box = Ui.vertical(this);
        box.setPadding(Ui.dp(this, 18), Ui.dp(this, 8), Ui.dp(this, 18), 0);
        final EditText name = input("اسم الحساب", InputType.TYPE_CLASS_TEXT);
        final EditText bal = input("الرصيد الحالي (مثال 1500)", InputType.TYPE_CLASS_TEXT);
        box.addView(name);
        box.addView(bal);

        box.addView(Ui.text(this, "النوع", 13, Ui.MUTED, false), Rows.block(this));
        final String[] types = {"cash", "wallet", "bank"};
        final String[] labels = {"كاش", "محفظة إلكترونية", "حساب بنكي"};
        final int[] chosen = {0};
        LinearLayout typesRow = Ui.horizontal(this);
        for (int i = 0; i < labels.length; i++) {
            final int idx = i;
            Button b = new Button(this);
            b.setText(labels[i]);
            b.setAllCaps(false);
            b.setTextSize(12);
            b.setTextColor(idx == 0 ? 0xFFFFFFFF : Ui.TEXT);
            b.setBackground(Ui.round(idx == 0 ? Ui.PRIMARY : Ui.CARD, 10, this));
            b.setOnClickListener(v -> {
                chosen[0] = idx;
                for (int j = 0; j < typesRow.getChildCount(); j++) {
                    Button c = (Button) typesRow.getChildAt(j);
                    c.setTextColor(j == idx ? 0xFFFFFFFF : Ui.TEXT);
                    c.setBackground(Ui.round(j == idx ? Ui.PRIMARY : Ui.CARD, 10, this));
                }
            });
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            p.leftMargin = Ui.dp(this, 3);
            p.rightMargin = Ui.dp(this, 3);
            typesRow.addView(b, p);
        }
        box.addView(typesRow);

        final AlertDialog dlg = new AlertDialog.Builder(this).setTitle("حساب جديد").setView(box)
                .setPositiveButton("حفظ", null)
                .setNegativeButton("إلغاء", null)
                .create();
        dlg.setOnShowListener(x -> dlg.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(v -> {
                    String n = name.getText().toString().trim();
                    if (n.length() == 0) {
                        toast("اكتب اسم الحساب");
                        return;
                    }
                    double val = Util.parseAmount(bal.getText().toString());
                    if (Double.isNaN(val)) val = 0;
                    db.addAccount(n, types[chosen[0]], val, 0, 0);
                    dlg.dismiss();
                    rebuild();
                }));
        dlg.show();
    }

    @Override
    protected int litTab() {
        return 0;
    }

    /** The row's third line: the day money last moved here, or the plain truth when it never has. */
    private String lastMove(long accountId) {
        long ts = db.lastMoveTs(accountId);
        return ts == 0 ? "مفيش حركات لسه" : "آخر حركة: " + Util.date(ts);
    }
}
