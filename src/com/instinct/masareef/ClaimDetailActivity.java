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
 * One item of «ليا عند الشركة», opened: its total, the receipts that make up that total, and the
 * one place its actions live. The item's figure is never typed here - it is the receipts, added
 * up - so what the band says and what the rows say can never disagree.
 */
public class ClaimDetailActivity extends BaseActivity {

    private long claimId;
    private Db.Claim claim;

    @Override
    protected void build() {
        claimId = getIntent().getLongExtra("id", 0);
        claim = db.claim(claimId);
        if (claim == null) {
            toast("البند مش موجود");
            finish();
            return;
        }
        setTitleText(claim.name);
        paint();
    }

    /** The floating add button belongs to the root screen only. */
    @Override
    protected Runnable addAction() {
        return null;
    }

    @Override
    protected int litTab() {
        return 2;
    }

    private void paint() {
        page.removeAllViews();
        claim = db.claim(claimId);
        if (claim == null) {
            finish();
            return;
        }
        final boolean paid = claim.isPaid();
        final int n = db.claimReceiptCount(claimId);

        // ---- the band: the item's total, and the three facts that describe it
        LinearLayout band = Ui.card(this);
        band.setBackground(Ui.round(paid ? Ui.GREEN_SOFT : Ui.SOFT, Ui.RADIUS_CARD, this));
        band.addView(Ui.text(this, "إجمالي البند", 12.5f, paid ? Ui.GREEN : Ui.PRIMARY, true));
        TextView figure = Ui.text(this, Util.num(claim.amount), 22,
                paid && claim.amount > 0 ? Ui.GREEN : Ui.TEXT, true);
        figure.setPadding(0, Ui.dp(this, 4), 0, 0);
        Ui.ltr(figure);
        band.addView(figure);
        // the same three facts in the same order as the list row: receipts, source, state
        StringBuilder sub = new StringBuilder(ClaimsActivity.receiptPhrase(n));
        if (paid) {
            String src = ClaimsActivity.sourcePhrase(this, db.claimSources(claimId));
            if (src.length() > 0) sub.append(" · ").append(src);
        }
        sub.append(" · ").append(Tabs.claimStateText(this, claim));
        TextView subView = Ui.text(this, sub.toString(), 11.5f, Ui.MUTED, false);
        subView.setPadding(0, Ui.dp(this, 6), 0, 0);
        subView.setMaxLines(2);
        band.addView(subView);
        page.addView(band, Rows.blockSmall(this));

        // ---- the receipts: the only rows that carry money
        page.addView(Rows.sectionHead(this, "الإيصالات", null, null));
        List<Db.ClaimReceipt> receipts = db.claimReceipts(claimId);
        LinearLayout box = Ui.card(this);
        if (receipts.isEmpty()) {
            box.addView(Ui.muted(this, "مفيش إيصالات في البند ده لسه."));
        }
        for (int i = 0; i < receipts.size(); i++) {
            if (i > 0) box.addView(divider());
            box.addView(receiptRow(receipts.get(i)));
        }
        page.addView(box, Rows.blockSmall(this));

        // ---- one way in: add another receipt to this item
        if (!claim.isSettled()) {
            LinearLayout add = Ui.horizontal(this);
            add.setBackground(Ui.round(Ui.CARD, Ui.RADIUS_CARD, this));
            TextView label = Ui.text(this, "+ أضف فاتورة أو كشف", 13, Ui.PRIMARY, true);
            label.setGravity(Gravity.CENTER);
            label.setPadding(0, Ui.dp(this, 14), 0, Ui.dp(this, 14));
            add.addView(label, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            add.setOnClickListener(v -> ReceiptSheet.show(this, claimId, null, null, id -> paint()));
            Ui.press(add);
            page.addView(add, Rows.blockSmall(this));
        }

        // ---- the one action that moves the item forward
        if (claim.isSettled()) {
            page.addView(Ui.softButton(this, "تراجع عن النزول", v -> {
                db.unsettleClaim(claimId);
                toast("رجعت مفتوحة");
                paint();
            }), Rows.block(this, 12));
        } else if (paid && "paper".equals(claim.state)) {
            page.addView(Ui.softButton(this, "قدمت الورق", v -> {
                db.submitClaim(claimId, System.currentTimeMillis());
                toast("العداد بقى بيمشي من النهاردة");
                paint();
            }), Rows.block(this, 12));
        } else {
            page.addView(Ui.button(this, "نزلت", v ->
                    Tabs.settleClaimDialog(this, claim, this::paint)), Rows.block(this, 12));
        }

        // ---- the quiet row: correct the item, or take it away
        LinearLayout quiet = Ui.horizontal(this);
        quiet.setGravity(Gravity.CENTER);
        quiet.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 10));
        TextView edit = Ui.text(this, "تعديل البند", 12.5f, Ui.MUTED, false);
        edit.setPadding(Ui.dp(this, 8), Ui.dp(this, 6), Ui.dp(this, 8), Ui.dp(this, 6));
        edit.setOnClickListener(v -> {
            android.content.Intent i = new android.content.Intent(this, ClaimFormActivity.class);
            i.putExtra("free", claim.isPaid() ? 0 : 1);
            i.putExtra("edit", claimId);
            startActivity(i);
        });
        quiet.addView(edit);
        TextView dot = Ui.text(this, "·", 12.5f, Ui.FAINT, false);
        quiet.addView(dot);
        TextView del = Ui.text(this, "حذف", 12.5f, Ui.MUTED, false);
        del.setPadding(Ui.dp(this, 8), Ui.dp(this, 6), Ui.dp(this, 8), Ui.dp(this, 6));
        del.setOnClickListener(v -> Tabs.deleteClaimDialog(this, claim, () -> {
            finish();
        }));
        quiet.addView(del);
        page.addView(quiet);
    }

    private View divider() {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 1));
        p.topMargin = Ui.dp(this, 10);
        p.bottomMargin = Ui.dp(this, 10);
        View v = new View(this);
        v.setBackgroundColor(Ui.LINE);
        v.setLayoutParams(p);
        return v;
    }

    /** One receipt: what it was for and its day on the right, its figure on the left. */
    private LinearLayout receiptRow(final Db.ClaimReceipt r) {
        LinearLayout row = Ui.vertical(this);
        LinearLayout line = Ui.horizontal(this);
        String title = r.note != null && r.note.length() > 0 ? r.note : "إيصال";
        line.addView(Ui.text(this, title, 13.5f, Ui.TEXT, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView fig = Ui.text(this, Util.num(r.amount), 15, Ui.TEXT, true);
        Ui.ltr(fig);
        line.addView(fig);
        row.addView(line);

        StringBuilder d = new StringBuilder(Tabs.receiptKindText(r.kind));
        d.append(" · ").append(Util.dateShort(r.ts));
        if (claim.isPaid() && r.accountId > 0) {
            Db.Account acc = db.account(r.accountId);
            if (acc != null) d.append(" · ").append(acc.name);
        }
        row.addView(Ui.text(this, d.toString(), 11.5f, Ui.FAINT, false));
        row.setOnClickListener(v -> receiptActions(r));
        Ui.press(row);
        return row;
    }

    private void receiptActions(final Db.ClaimReceipt r) {
        String[] items = {"تعديل الإيصال", "حذف الإيصال"};
        Ui.sheet(this, Util.num(r.amount) + (r.note.length() > 0 ? " · " + r.note : ""),
                items, which -> {
                    if (which == 0) {
                        ReceiptSheet.show(this, claimId, null, r, id -> paint());
                    } else {
                        confirm("حذف الإيصال", "المبلغ هيرجع للحساب اللي خرج منه، "
                                + "وإجمالي البند ينقص. متأكد؟", () -> {
                            db.deleteClaimReceipt(r.id);
                            toast("اتشال");
                            paint();
                        });
                    }
                });
    }

}
