package com.instinct.masareef;

import android.app.AlertDialog;
import android.text.InputType;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;

import java.util.List;

/** A monthly cap per category, on the same cycle as the rest of the app. */
public class BudgetsActivity extends BaseActivity {

    @Override
    protected void build() {
        setTitleText("الميزانيات");
        final int startDay = db.cycleStartDay();
        final long from = Util.cycleStart(System.currentTimeMillis(), startDay);
        final long to = Util.cycleEnd(from, startDay);

        page.addView(Ui.muted(this, "حد شهري لكل تصنيف. الميزانية بتتابع نفس دورة الشهر اللي "
                + "في الإعدادات، والحركات غير المحسوبة مش بتتحسب فيها.", 11.5f),
                Rows.blockSmall(this));

        List<Db.Category> cats = db.categories("expense");
        for (final Db.Category c : cats) {
            if (!c.active) continue;
            double cap = db.budgetFor(c.id);
            double used = db.spentInCategory(c.id, from, to);

            LinearLayout box = Ui.card(this);
            LinearLayout head = Ui.horizontal(this);
            head.addView(Ui.text(this, c.name, 14.5f, Ui.TEXT, true));
            View sp = new View(this);
            head.addView(sp, new LinearLayout.LayoutParams(0, 1, 1f));
            head.addView(Ui.text(this, cap > 0 ? Util.num(cap) : "بدون حد", 13,
                    cap > 0 ? Ui.PRIMARY : Ui.MUTED, true));
            box.addView(head);

            if (cap > 0) {
                double left = cap - used;
                box.addView(Ui.progress(this, cap > 0 ? used / cap : 0,
                        left >= 0 ? Ui.PRIMARY : Ui.RED, 7), Rows.blockSmall(this));
                box.addView(Ui.text(this, "صرفت " + Util.num(used) + " · "
                        + (left >= 0 ? "فاضل " + Util.num(left) : "زيادة " + Util.num(-left)),
                        11.5f, left >= 0 ? Ui.MUTED : Ui.RED, false));
            } else {
                box.addView(Ui.muted(this, "صرفت " + Util.num(used) + " من غير حد", 11.5f));
            }
            box.setOnClickListener(v -> editCap(c));
            page.addView(box, Rows.blockSmall(this));
        }
    }

    private void editCap(final Db.Category c) {
        final EditText e = input("الحد الشهري (0 = بدون حد)", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        double current = db.budgetFor(c.id);
        if (current > 0) e.setText(String.valueOf((long) current));
        LinearLayout box = Ui.vertical(this);
        box.setPadding(Ui.dp(this, 18), Ui.dp(this, 8), Ui.dp(this, 18), 0);
        box.addView(e);
        new AlertDialog.Builder(this).setTitle("ميزانية " + c.name).setView(box)
                .setPositiveButton("حفظ", (d, w) -> {
                    double v = Util.parseAmount(e.getText().toString());
                    if (Double.isNaN(v) || v < 0) v = 0;
                    db.setBudget(c.id, v);
                    rebuild();
                })
                .setNegativeButton("إلغاء", null).show();
    }

    @Override
    protected int litTab() {
        return 0;
    }
}
