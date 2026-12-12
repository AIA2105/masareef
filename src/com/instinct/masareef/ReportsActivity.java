package com.instinct.masareef;

import android.content.ClipData;
import android.content.Intent;
import android.net.Uri;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.File;
import java.util.List;

/**
 * One month, read top to bottom.
 *
 * The screen has exactly one period control: the month's name with an arrow on each side, and a
 * horizontal swipe. Everything below it belongs to that month. The job of this screen is to
 * answer "how did this month go", so it holds the three headline figures, then where the money
 * went by category, then where the card and the debts stand, then the way out (share).
 */
public class ReportsActivity extends BaseActivity {

    private int offset;   // 0 = this month, -1 = last month ...
    private boolean loadedOffset;
    private long monthStart;
    private long monthEnd;
    private String periodTitle = "";

    @Override
    protected boolean rebuildOnResume() {
        return false;
    }

    @Override
    protected void build() {
        setTitleText("التقرير الشهري");
        if (!loadedOffset) {
            try {
                offset = Integer.parseInt(db.setting("ui_report_offset", "0"));
            } catch (NumberFormatException ignored) {
            }
            loadedOffset = true;
        }
        final int startDay = db.cycleStartDay();
        monthStart = Util.cycleStart(Util.addMonths(
                Util.cycleStart(System.currentTimeMillis(), startDay), offset), startDay);
        monthEnd = Util.cycleEnd(monthStart, startDay);
        periodTitle = startDay <= 1 ? Util.monthTitle(monthStart)
                : "دورة " + Util.dateShort(monthStart) + " ← " + Util.dateShort(monthEnd - 1);

        // ---- the only period control on this screen
        LinearLayout nav = Ui.horizontal(this);
        nav.setGravity(Gravity.CENTER_VERTICAL);
        nav.addView(navButton("›", v -> older()), new LinearLayout.LayoutParams(
                Ui.dp(this, Ui.TOUCH), Ui.dp(this, Ui.TOUCH)));
        TextView title = Ui.text(this, periodTitle, 20, Ui.TEXT, true);
        title.setGravity(Gravity.CENTER);
        nav.addView(title, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        nav.addView(navButton("‹", v -> newer()), new LinearLayout.LayoutParams(
                Ui.dp(this, Ui.TOUCH), Ui.dp(this, Ui.TOUCH)));
        page.addView(nav, Rows.blockSmall(this));
        page.addView(Ui.muted(this, "اسحب لليمين أو الشمال تغيّر الشهر", 11),
                Rows.blockSmall(this));

        double expense = db.total(monthStart, monthEnd, "expense");
        double income = db.total(monthStart, monthEnd, "income");
        List<String[]> cats = db.expensesByCategory(monthStart, monthEnd);
        Db.Account card = db.card();
        double cardOwed = card == null ? 0 : Math.max(0, card.outstanding);
        double debtsOwed = db.debtsTotal("out", true);
        boolean quiet = expense <= Maths.EPS && income <= Maths.EPS && cats.isEmpty();

        if (quiet) {
            // an empty month says so, instead of showing a screen of zeros
            LinearLayout empty = Ui.card(this);
            empty.addView(Ui.text(this, "الشهر ده فاضي", Ui.T_BODY + 1.5f, Ui.TEXT, true));
            empty.addView(Ui.muted(this, "مفيش مصاريف ولا دخل مسجل في " + periodTitle
                    + ". جرّب شهر تاني بالسحب أو بالسهمين.", 12.5f));
            page.addView(empty, Rows.block(this));
            enableSwipe();
            return;
        }

        // ---- the month's one number first, then its two sides, each stated once
        double net = income - expense;
        page.addView(Ui.hero(this, "الصافي", Util.num(net),
                periodTitle + " · الدخل ناقص المصروفات"), Rows.block(this));

        LinearLayout pair = Ui.horizontal(this);
        pair.addView(Ui.statCard(this, "الدخل", Util.num(income), Ui.GREEN, null));
        pair.addView(Ui.spacer(this, 12));
        // what he already spent is settled, not owed: red stays for the card and the debts below
        pair.addView(Ui.statCard(this, "المصروفات", Util.num(expense), Ui.TEXT, null));
        page.addView(pair, Rows.blockSmall(this));

        // ---- where the money went
        page.addView(Rows.sectionHead(this, "الفلوس راحت فين", null, null));
        LinearLayout list = Ui.card(this);
        int shown = 0;
        for (String[] row : cats) {
            if (shown++ >= 8) break;
            double v = Double.parseDouble(row[1]);
            int pct = expense > 0 ? (int) Math.round(v * 100 / expense) : 0;
            LinearLayout line = Ui.horizontal(this);
            line.setGravity(Gravity.CENTER_VERTICAL);
            line.addView(Ui.text(this, row[0], Ui.T_BODY, Ui.TEXT, true),
                    new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            line.addView(Ui.text(this, pct + "%", Ui.T_CAPTION, Ui.MUTED, false));
            list.addView(line, Rows.blockSmall(this));
            list.addView(Ui.progress(this, expense > 0 ? (float) (v / expense) : 0, Ui.PRIMARY, 6),
                    Rows.blockSmall(this));
            LinearLayout amountRow = Ui.horizontal(this);
            amountRow.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
            amountRow.addView(Ui.money(this, v, Ui.T_BODY, Ui.MUTED));
            list.addView(amountRow);
        }
        page.addView(list, Rows.blockSmall(this));

        // ---- the card and the debts, as they stand now (not month figures: the card's spending
        //      is already inside المصروفات, and saying it twice would be two names for one number)
        page.addView(Rows.sectionHead(this, "الكارت والديون دلوقتي", null, null));
        LinearLayout owing = Ui.card(this);
        if (cardOwed > Maths.EPS) {
            owing.addView(statLine("عليك للكارت", cardOwed, Ui.RED, false));
        } else {
            owing.addView(Ui.muted(this, "مفيش مستحق على الكارت", 12.5f));
        }
        if (debtsOwed > Maths.EPS) {
            owing.addView(statLine("ديون عليك", debtsOwed, Ui.RED, false));
        } else {
            owing.addView(Ui.muted(this, "مفيش ديون عليك", 12.5f));
        }
        page.addView(owing, Rows.blockSmall(this));

        // ---- one way out: the share sheet offers the PDF and the text
        page.addView(Ui.button(this, "مشاركة التقرير", v -> shareSheet()), Rows.block(this));

        enableSwipe();
    }

    /** A figure with its own name: the name is the only place that quantity is stated. */
    private LinearLayout statLine(String label, double value, int color, boolean strong) {
        LinearLayout row = Ui.horizontal(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.addView(Ui.text(this, label, strong ? Ui.T_BODY : Ui.T_SMALL,
                strong ? Ui.TEXT : Ui.MUTED, strong), new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(Ui.money(this, value, strong ? Ui.T_FIGURE : Ui.T_BODY + 1.5f, color));
        return row;
    }

    private void older() {
        offset--;
        db.setSetting("ui_report_offset", String.valueOf(offset));
        rebuild();
    }

    private void newer() {
        if (offset >= 0) return;
        offset++;
        db.setSetting("ui_report_offset", String.valueOf(offset));
        rebuild();
    }

    /** Swiping sideways moves one month; a vertical drag is left to the scroll. */
    private void enableSwipe() {
        View root = findViewById(android.R.id.content);
        if (root == null) return;
        final int threshold = Ui.dp(this, 56);
        root.setOnTouchListener(new View.OnTouchListener() {
            private float downX;
            private float downY;

            @Override
            public boolean onTouch(View v, MotionEvent e) {
                if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
                    downX = e.getX();
                    downY = e.getY();
                    return false;
                }
                if (e.getActionMasked() == MotionEvent.ACTION_UP) {
                    float dx = e.getX() - downX;
                    float dy = e.getY() - downY;
                    if (Math.abs(dx) > threshold && Math.abs(dx) > Math.abs(dy) * 1.6f) {
                        // RTL: dragging right brings the older month, like turning a page back
                        if (dx > 0) older();
                        else newer();
                    }
                }
                return false;
            }
        });
    }

    private Button navButton(String label, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextSize(20);
        b.setTextColor(Ui.PRIMARY);
        b.setBackground(Ui.round(Ui.SOFT, 999, this));
        b.setPadding(0, 0, 0, 0);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setOnClickListener(l);
        Ui.press(b);
        return b;
    }

    /** One button, two formats: a sheet, not two buttons that look like two different jobs. */
    private void shareSheet() {
        Ui.sheet(this, "مشاركة تقرير " + periodTitle,
                new String[]{"PDF", "ملخص نصي"}, which -> {
                    if (which == 0) sharePdf(monthStart, monthEnd, periodTitle);
                    else shareText(monthStart, monthEnd, periodTitle);
                });
    }

    private void sharePdf(long from, long to, String periodTitle) {
        try {
            File f = Pdf.buildReport(this, from, to, periodTitle);
            Uri uri = ReportFileProvider.uriFor(f.getName());
            Intent send = new Intent(Intent.ACTION_SEND);
            send.setType("application/pdf");
            send.putExtra(Intent.EXTRA_STREAM, uri);
            send.putExtra(Intent.EXTRA_SUBJECT, "تقرير مصاريفي — " + periodTitle);
            send.putExtra(Intent.EXTRA_TEXT, "تقرير مصاريفي — " + periodTitle);
            send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            send.setClipData(ClipData.newRawUri("report", uri));
            startActivity(Intent.createChooser(send, "ابعت التقرير"));
        } catch (Exception e) {
            toast("مش قادر أطلع الـ PDF: " + e);
        }
    }

    private void shareText(long from, long to, String periodTitle) {
        double expense = db.total(from, to, "expense");
        double income = db.total(from, to, "income");
        StringBuilder sb = new StringBuilder();
        sb.append("تقرير مصاريفي — ").append(periodTitle).append("\n\n");
        sb.append("المصروفات: ").append(Util.money(this, expense)).append("\n");
        sb.append("الدخل: ").append(Util.money(this, income)).append("\n");
        sb.append("الصافي: ").append(Util.money(this, income - expense)).append("\n\n");
        for (String[] r : db.expensesByCategory(from, to)) {
            sb.append("• ").append(r[0]).append(": ").append(Util.num(Double.parseDouble(r[1])))
                    .append(" ").append(db.currency()).append("\n");
        }
        Intent send = new Intent(Intent.ACTION_SEND);
        send.setType("text/plain");
        send.putExtra(Intent.EXTRA_SUBJECT, "تقرير مصاريفي — " + periodTitle);
        send.putExtra(Intent.EXTRA_TEXT, sb.toString());
        startActivity(Intent.createChooser(send, "ابعت الملخص"));
    }

    @Override
    protected int litTab() {
        return 0;
    }
}
