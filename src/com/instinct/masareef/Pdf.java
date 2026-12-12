package com.instinct.masareef;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.pdf.PdfDocument;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.List;
import java.util.Locale;

/** Builds the monthly PDF report in Arabic. */
public final class Pdf {

    private static final int W = 595;   // A4 at 72 dpi
    private static final int H = 842;
    private static final float M = 40f;
    private static final float CW = W - 2 * M;

    private final Context ctx;
    private final PdfDocument doc = new PdfDocument();
    private PdfDocument.Page page;
    private Canvas canvas;
    private float y;
    private int pageNo;
    private final Typeface ar;
    private final Typeface arBold;

    private Pdf(Context c) {
        ctx = c;
        // the report uses the same face as the app, so the file he shares looks like the screen
        Typeface t = null;
        Typeface tb = null;
        try {
            t = Typeface.createFromAsset(c.getAssets(), "fonts/NotoKufiArabic-Regular.ttf");
            tb = Typeface.createFromAsset(c.getAssets(), "fonts/NotoKufiArabic-Bold.ttf");
        } catch (RuntimeException ignored) {
        }
        ar = t == null ? Typeface.SANS_SERIF : t;
        arBold = tb == null ? Typeface.create(ar, Typeface.BOLD) : tb;
    }

    /** Writes the report for [start, end) with the given heading and returns the file. */
    public static File buildReport(Context c, long start, long end, String title) throws IOException {
        // a report is read on white paper, so it is drawn in the light palette whatever the app
        // is set to, and the screen's palette is put back afterwards
        final boolean wasDark = Ui.isDark();
        Ui.applyTheme(false);
        try {
            return buildReportInLight(c, start, end, title);
        } finally {
            Ui.applyTheme(wasDark);
        }
    }

    private static File buildReportInLight(Context c, long start, long end, String title)
            throws IOException {
        Pdf p = new Pdf(c);
        p.start();
        p.draw(start, end, title);
        p.finish();
        File dir = ReportFileProvider.reportDir(c);
        File out = new File(dir, "masareef-" + Util.monthKey(start) + ".pdf");
        FileOutputStream fos = new FileOutputStream(out);
        try {
            p.doc.writeTo(fos);
        } finally {
            fos.close();
            p.doc.close();
        }
        return out;
    }

    // ---------- page plumbing ----------
    private void start() {
        pageNo = 0;
        newPage();
    }

    private void newPage() {
        if (page != null) doc.finishPage(page);
        pageNo++;
        PdfDocument.PageInfo info = new PdfDocument.PageInfo.Builder(W, H, pageNo).create();
        page = doc.startPage(info);
        canvas = page.getCanvas();
        Paint bg = new Paint();
        bg.setColor(Color.WHITE);
        canvas.drawRect(0, 0, W, H, bg);
        y = M;
        if (pageNo > 1) {
            TextPaint lp = new TextPaint(Paint.ANTI_ALIAS_FLAG);
            lp.setColor(Color.LTGRAY);
            lp.setTextSize(9);
            lp.setTypeface(ar);
            canvas.drawText("صفحة " + pageNo, M, H - 20, lp);
        }
    }

    private void ensure(float needed) {
        if (y + needed > H - M - 20) newPage();
    }

    private void finish() {
        if (page != null) doc.finishPage(page);
        page = null;
    }

    // ---------- drawing ----------
    private void text(String s, float size, boolean bold, int color, float indent, float spaceAfter) {
        TextPaint tp = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        tp.setTextSize(size);
        tp.setColor(color);
        tp.setTypeface(bold ? arBold : ar);
        int width = (int) (CW - indent);
        if (width < 20) width = 20;
        StaticLayout sl = new StaticLayout(s, tp, width, Layout.Alignment.ALIGN_NORMAL,
                1f, 2f, false);
        ensure(sl.getHeight() + spaceAfter);
        canvas.save();
        canvas.translate(M + indent, y);
        sl.draw(canvas);
        canvas.restore();
        y += sl.getHeight() + spaceAfter;
    }

    private void para(String s, float size, boolean bold, int color) {
        text(s, size, bold, color, 0, 4);
    }

    /** A row with an Arabic label on the right and a Latin-digit value on the left. */
    private void row(String label, String value, float size, boolean bold, int color) {
        float lh = size + 6;
        ensure(lh);
        TextPaint tp = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        tp.setTextSize(size);
        tp.setColor(color);
        tp.setTypeface(bold ? arBold : ar);
        tp.setTextAlign(Paint.Align.RIGHT);
        canvas.drawText(label, W - M, y + size, tp);
        TextPaint vp = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        vp.setTextSize(size);
        vp.setColor(color);
        vp.setTypeface(arBold);
        vp.setTextAlign(Paint.Align.LEFT);
        canvas.drawText(value, M, y + size, vp);
        y += lh;
    }

    private void rule() {
        ensure(10);
        Paint p = new Paint();
        p.setColor(0xFFDDDDDD);
        p.setStrokeWidth(0.7f);
        canvas.drawLine(M, y + 3, W - M, y + 3, p);
        y += 10;
    }

    private void draw(long monthStart, long monthEnd, String title) {
        Db db = Db.get(ctx);
        String cur = db.currency();

        text("تقرير المصاريف", 22, true, Ui.PRIMARY, 0, 2);
        text(title, 15, false, Ui.MUTED, 0, 2);
        text("اتعمل في " + Util.dateWithYear(System.currentTimeMillis()), 11, false, Ui.MUTED, 0, 10);
        rule();

        double expense = db.total(monthStart, monthEnd, "expense");
        double income = db.total(monthStart, monthEnd, "income");
        double repay = db.total(monthStart, monthEnd, "repay");

        text("الملخص", 16, true, Ui.TEXT, 0, 6);
        row("إجمالي المصروفات", Util.num(expense) + " " + cur, 13, true, Ui.RED);
        row("إجمالي الدخل", Util.num(income) + " " + cur, 13, true, Ui.GREEN);
        row("الصافي", Util.num(income - expense) + " " + cur, 13, true, Ui.TEXT);
        if (repay > 0) row("سداد كريدت كارد", Util.num(repay) + " " + cur, 13, false, Ui.TEXT);
        row("رصيد الحسابات الشخصية دلوقتي", Util.num(db.totalPersonal()) + " " + cur, 13, false, Ui.TEXT);
        Db.Account card = db.card();
        if (card != null) {
            row("مديونية الكريدت كارد", Util.num(card.outstanding) + " " + cur, 13, false,
                    card.outstanding > 0 ? Ui.RED : Ui.GREEN);
            row("المتاح من الحد", Util.num(Math.max(0, card.limit - card.outstanding)) + " " + cur, 13, false, Ui.TEXT);
        }
        rule();

        text("المصروفات حسب التصنيف", 16, true, Ui.TEXT, 0, 6);
        List<String[]> cats = db.expensesByCategory(monthStart, monthEnd);
        if (cats.isEmpty()) {
            para("مفيش مصروفات متسجلة الشهر ده.", 12, false, Ui.MUTED);
        } else {
            for (String[] r : cats) {
                double v = Double.parseDouble(r[1]);
                int pct = expense > 0 ? (int) Math.round(v * 100 / expense) : 0;
                row(r[0] + "  (" + pct + "%)", Util.num(v) + " " + cur, 12, false, Ui.TEXT);
            }
        }
        rule();

        text("الديون", 16, true, Ui.TEXT, 0, 6);
        double in = db.debtsTotal("in", true);
        double out = db.debtsTotal("out", true);
        row("ليا عند الناس (مفتوح)", Util.num(in) + " " + cur, 12, false, Ui.GREEN);
        row("عليا للناس (مفتوح)", Util.num(out) + " " + cur, 12, false, Ui.RED);
        List<Db.Debt> debts = db.debts(null);
        int shown = 0;
        for (Db.Debt d : debts) {
            if (d.done) continue;
            if (shown++ >= 20) break;
            String dir = "in".equals(d.direction) ? "ليك" : "عليك";
            String due = d.dueTs > 0 ? Util.date(d.dueTs) + " (" + Util.dueLabel(d.dueTs) + ")" : "بدون تاريخ";
            row(d.person + " — " + dir + " — " + due, Util.num(d.amount - d.paid) + " " + cur, 11, false, Ui.TEXT);
        }
        rule();

        text("الفواتير والاشتراكات الشهرية", 16, true, Ui.TEXT, 0, 6);
        row("الإجمالي الشهري المتوقع", Util.num(db.recurringMonthlyTotal()) + " " + cur, 12, true, Ui.TEXT);
        for (Db.Recur r : db.recurring()) {
            if (!r.active) continue;
            row(r.name + " — يوم " + r.dueDay, Util.num(r.amount) + " " + cur, 11, false, Ui.TEXT);
        }
        rule();

        text("آخر الحركات في الشهر", 16, true, Ui.TEXT, 0, 6);
        List<Db.Txn> txns = db.txnsBetween(monthStart, monthEnd);
        if (txns.isEmpty()) {
            para("مفيش حركات متسجلة.", 12, false, Ui.MUTED);
        } else {
            int n = 0;
            for (Db.Txn t : txns) {
                if (n++ >= 60) break;
                String sign = "expense".equals(t.kind) ? "-" : "repay".equals(t.kind) ? "" : "+";
                String label = Util.dateShort(t.ts) + " — " + t.accountName
                        + (t.category.length() > 0 ? " — " + t.category : "")
                        + (t.note.length() > 0 ? " — " + t.note : "");
                row(label, sign + Util.num(t.amount) + " " + cur, 10.5f, false,
                        "expense".equals(t.kind) ? Ui.RED : Ui.GREEN);
            }
        }
        y += 8;
        para(String.format(Locale.US, "الأسعار بالجنيه المصري: %s", cur), 10, false, Ui.MUTED);
    }
}
