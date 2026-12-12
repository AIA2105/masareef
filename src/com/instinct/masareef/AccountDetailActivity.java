package com.instinct.masareef;

import android.app.AlertDialog;
import android.content.Intent;
import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;

import java.util.List;

public class AccountDetailActivity extends BaseActivity {

    private long accountId;

    @Override
    protected void build() {
        accountId = getIntent().getLongExtra("account", 0);
        Db.Account a = db.account(accountId);
        if (a == null) {
            setTitleText("الحساب");
            page.addView(Ui.muted(this, "الحساب مش موجود.", 14));
            return;
        }
        setTitleText(a.name);

        LinearLayout head = Ui.card(this);
        head.addView(Ui.muted(this, AccountsActivity.typeLabel(a.type), 12));
        head.addView(Ui.text(this, Util.money(this, a.balance), 26,
                a.balance < 0 ? Ui.RED : Ui.PRIMARY, true));
        page.addView(head);

        // one primary, one lighter action under it; deleting the account is rare, so it is a
        // header icon behind a confirmation rather than a button next to the one he uses
        headerAction(IconView.TRASH, v -> {
            final int moves = db.movementCount(a.id);
            if (moves == 0) {
                confirm("حذف الحساب", "الحساب مفيهوش أي حركة، فهيتشال خالص.", () -> {
                    db.deleteAccount(a.id);
                    finish();
                });
                return;
            }
            // an account with history is hidden, not deleted: its movements keep the numbers true
            new AlertDialog.Builder(this)
                    .setTitle("مش هينفع يتشال")
                    .setMessage("على الحساب " + Util.num(moves) + " حركة. لو شيلناه، الحركات دي هتفضل في السجل ومش هيكون ليها حساب."
                            + " نخفيه بدل ما نشيله؟ هيختفي من الحسابات ومن أي اختيار، وحركاته تفضل محسوبة في الأرقام.")
                    .setPositiveButton("اخفيه", (d, w) -> {
                        db.hideAccount(a.id);
                        finish();
                    })
                    .setNegativeButton("سيبه", null)
                    .show();
        });

        page.addView(Ui.button(this, "+ حركة على الحساب", v -> {
            Intent i = new Intent(this, AddExpenseActivity.class);
            i.putExtra("account", a.id);
            startActivity(i);
        }), Rows.blockSmall(this));

        page.addView(Ui.softButton(this, "تعديل", v -> edit(a)), Rows.block(this, 8));

        page.addView(Ui.title(this, "الحركات"), Rows.block(this));
        List<Db.Txn> list = db.txns(a.id, 200);
        if (list.isEmpty()) {
            LinearLayout e = Ui.card(this);
            e.addView(Ui.muted(this, "مفيش حركات على الحساب ده.", 13));
            page.addView(e, Rows.blockSmall(this));
        }
        for (final Db.Txn t : list) {
            // the same action sheet as every other list: a movement behaves the same everywhere
            page.addView(Rows.txn(this, t, v -> Tabs.txnActions(this, t, this::rebuild)),
                    Rows.blockSmall(this));
        }
    }

    private LinearLayout.LayoutParams weight() {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                0, android.view.ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        p.leftMargin = Ui.dp(this, 4);
        p.rightMargin = Ui.dp(this, 4);
        return p;
    }

    private void edit(final Db.Account a) {
        LinearLayout box = Ui.vertical(this);
        box.setPadding(Ui.dp(this, 18), Ui.dp(this, 8), Ui.dp(this, 18), 0);
        final EditText name = input("اسم الحساب", InputType.TYPE_CLASS_TEXT);
        name.setText(a.name);
        final EditText bal = input("الرصيد", InputType.TYPE_CLASS_TEXT);
        bal.setText(String.valueOf(a.balance));
        box.addView(name);
        box.addView(bal);
        new AlertDialog.Builder(this).setTitle("تعديل الحساب").setView(box)
                .setPositiveButton("حفظ", (d, w) -> {
                    String n = name.getText().toString().trim();
                    if (n.length() == 0) n = a.name;
                    double v = Util.parseAmount(bal.getText().toString());
                    if (Double.isNaN(v)) v = a.balance;
                    db.updateAccount(a.id, n, v, a.limit, a.opening);
                    rebuild();
                })
                .setNegativeButton("إلغاء", null).show();
    }

    @Override
    protected int litTab() {
        return 0;
    }
}
