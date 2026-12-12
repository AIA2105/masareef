package com.instinct.masareef;

import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

/**
 * One person's points: what is left between the two of them at the top, then every point in order
 * with the occasion that caused it. Both directions live in the same list, so the net always has
 * its history under it.
 */
public class PointsPersonActivity extends BaseActivity {

    private String person = "";

    @Override
    protected void build() {
        person = getIntent() == null ? null : getIntent().getStringExtra("person");
        if (person == null) person = "";
        setTitleText(person);
        paint();
    }

    private void paint() {
        page.removeAllViews();

        final double net = db.pointNet(person);
        final boolean up = net > 0.004;
        final boolean down = net < -0.004;
        final int ink = up ? Ui.GREEN : down ? Ui.RED : Ui.MUTED;

        LinearLayout head = Ui.card(this);
        head.setBackground(Ui.round(up ? Ui.GREEN_SOFT : down ? Ui.RED_SOFT : Ui.CARD,
                Ui.RADIUS_CARD, this));
        head.addView(Ui.text(this, up ? "ليا عنده" : down ? "عليّا له" : "الحساب", 12.5f, ink, true));
        TextView figure = Ui.text(this, up || down ? Util.num(Math.abs(net)) : "متساوي", 22, ink, true);
        figure.setPadding(0, Ui.dp(this, 4), 0, 0);
        Ui.ltr(figure);
        head.addView(figure);
        page.addView(head, Rows.blockSmall(this));

        page.addView(Rows.sectionHead(this, "النقط", null, null));
        List<Db.Point> list = db.pointsFor(person);
        if (list.isEmpty()) {
            LinearLayout e = Ui.card(this);
            e.addView(Ui.muted(this, "مفيش نقط مسجلة مع الشخص ده."));
            page.addView(e, Rows.blockSmall(this));
        }
        for (final Db.Point p : list) {
            LinearLayout row = Ui.card(this);
            row.setPadding(Ui.dp(this, Ui.PAD_H), Ui.dp(this, Ui.PAD_V), Ui.dp(this, Ui.PAD_H), Ui.dp(this, Ui.PAD_V));
            LinearLayout line = Ui.horizontal(this);

            LinearLayout col = Ui.vertical(this);
            col.addView(Ui.text(this, p.isGave() ? "نقطت له" : "نقطت لي", 14, Ui.TEXT, true));
            col.addView(Ui.muted(this, (p.occasion.length() > 0 ? p.occasion : "من غير مناسبة")
                    + " · " + Util.date(p.ts), 11.5f));
            line.addView(col, new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            // the amount takes the colour of the direction it went, the same as everywhere else
            TextView value = Ui.text(this, Util.num(p.amount), 14,
                    p.isGave() ? Ui.RED : Ui.GREEN, true);
            Ui.ltr(value);
            line.addView(value);

            row.addView(line);
            // the two options every item carries: edit it in the same sheet that added it, or
            // take it off the record
            row.setOnClickListener(v -> Ui.sheet(PointsPersonActivity.this,
                    (p.occasion.length() > 0 ? p.occasion : "نقطة") + " \u00b7 " + Util.num(p.amount),
                    new String[]{"تعديل النقطة", "حذف النقطة"}, which -> {
                        if (which == 0) {
                            Tabs.pointDialog(PointsPersonActivity.this, p, this::rebuild);
                        } else {
                            confirm("حذف النقطة", "هتتشال من السجل. متأكد؟", () -> {
                                db.deletePoint(p.id);
                                rebuild();
                            });
                        }
                    }));
            page.addView(row, Rows.blockSmall(this));
        }

        page.addView(Ui.button(this, "+ نقطة",
                v -> Tabs.pointDialog(this, person, this::rebuild)), Rows.block(this, 12));
        page.addView(Ui.muted(this, "النقط مش بتتحسب في صرفت ولا في رصيد أي حساب.", 11),
                Rows.block(this));
    }

    @Override
    protected int litTab() {
        return 2;
    }

    @Override
    protected Runnable addAction() {
        return () -> Tabs.pointDialog(this, person, this::rebuild);
    }
}
