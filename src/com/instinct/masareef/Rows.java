package com.instinct.masareef;

import android.content.Context;
import android.graphics.Typeface;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Shared list rows: one movement, one debt, one bill. */
public final class Rows {

    private Rows() {}

    public static int glyphFor(String icon) {
        if (icon == null) return IconView.TAG;
        switch (icon) {
            case "food":
                return IconView.FOOD;
            case "car":
                return IconView.CAR;
            case "bill":
                return IconView.BILL;
            case "shop":
                return IconView.SHOP;
            case "health":
                return IconView.HEALTH;
            case "play":
                return IconView.PLAY;
            case "book":
                return IconView.BOOK;
            case "gift":
                return IconView.GIFT;
            case "wallet":
                return IconView.WALLET;
            case "card":
                return IconView.CARD;
            case "transfer":
                return IconView.TRANSFER;
            default:
                return IconView.TAG;
        }
    }

    /** Rounded soft square holding the category icon. */
    public static FrameLayout iconTile(Context c, int glyph, int color) {
        FrameLayout box = new FrameLayout(c);
        box.setBackground(Ui.round(Ui.SOFT, 13, c));
        IconView icon = new IconView(c, glyph, color, 18);
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(Ui.dp(c, 18), Ui.dp(c, 18));
        p.gravity = Gravity.CENTER;
        box.addView(icon, p);
        return box;
    }

    private static LinearLayout shell(Context c) {
        LinearLayout row = Ui.horizontal(c);
        row.setBackground(Ui.round(Ui.CARD, Ui.RADIUS_CARD, c));
        row.setPadding(Ui.dp(c, Ui.PAD_H), Ui.dp(c, Ui.PAD_V),
                Ui.dp(c, Ui.PAD_H), Ui.dp(c, Ui.PAD_V));
        return row;
    }

    private static LinearLayout.LayoutParams flex() {
        return new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
    }

    /** What kind of movement this is, in his words. */
    public static String kindLabel(Db.Txn t) {
        if ("transfer".equals(t.kind)) return "تحويل";
        if ("repay".equals(t.kind)) return "سداد كارت";
        if ("income".equals(t.kind)) return "دخل";
        if ("claim".equals(t.kind)) return "ليا عند الشركة";
        if ("claim_in".equals(t.kind)) return "استرداد من الشركة";
        return "مصروف";
    }

    /** Line 2 of every list row: the date, on its own line. */
    private static TextView dateLine(Context c, String text) {
        TextView v = Ui.text(c, text, Ui.T_ROW_2, Ui.MUTED, false);
        v.setPadding(0, Ui.dp(c, 3), 0, 0);
        return v;
    }

    /** Line 3 of every list row: where it happened and what it was. */
    private static TextView detailLine(Context c, String text) {
        TextView v = Ui.text(c, text, Ui.T_ROW_3, Ui.FAINT, false);
        v.setPadding(0, Ui.dp(c, 1), 0, 0);
        return v;
    }

    /**
     * The single figure of a row with the word that says what it means under it. The caption is
     * what keeps the number from being guessed at: the money that actually left, what is still
     * left, or what is expected when nothing has been paid yet.
     */
    private static LinearLayout figureWithCaption(Context c, String text, int color,
                                                  String caption, int captionColor) {
        LinearLayout box = Ui.vertical(c);
        box.setGravity(Gravity.END);
        TextView v = Ui.text(c, text, 15, color, true);
        v.setTypeface(Ui.face(c, true));
        v.setGravity(Gravity.END);
        Ui.ltr(v);
        box.addView(v);
        TextView cap = Ui.text(c, caption, Ui.T_CAPTION, captionColor, false);
        cap.setGravity(Gravity.END);
        box.addView(cap);
        return box;
    }

    /** The single figure of a row, on the numeric side of its title line. */
    private static TextView figure(Context c, String text, int color) {
        TextView v = Ui.text(c, text, 15, color, true);
        v.setTypeface(Ui.face(c, true));
        v.setGravity(Gravity.END);
        Ui.ltr(v);
        return v;
    }

    /** Joins the non-empty parts with the app's separator, so a detail line never has gaps. */
    private static String parts(String... items) {
        StringBuilder b = new StringBuilder();
        for (String s : items) {
            if (s == null || s.length() == 0) continue;
            if (b.length() > 0) b.append(" \u00b7 ");
            b.append(s);
        }
        return b.toString();
    }

    /** One movement: name and figure, then the date, then the account, kind and extras. */
    public static LinearLayout txn(Context c, Db.Txn t, View.OnClickListener click) {
        return txn(c, t, null, click);
    }

    /** One movement with a kind tag in front of its name (search results use this). */
    public static LinearLayout txn(Context c, Db.Txn t, String kindTag, View.OnClickListener click) {
        LinearLayout row = shell(c);

        Db.Category cat = t.catId > 0 ? Db.get(c).category(t.catId) : null;
        int glyph = t.catId > 0 ? glyphFor(cat == null ? "tag" : cat.icon)
                : ("transfer".equals(t.kind) ? IconView.TRANSFER
                : "income".equals(t.kind) ? IconView.WALLET : IconView.TAG);
        row.addView(iconTile(c, glyph, Ui.PRIMARY),
                new LinearLayout.LayoutParams(Ui.dp(c, 36), Ui.dp(c, 36)));

        LinearLayout col = Ui.vertical(c);
        LinearLayout.LayoutParams cp = flex();
        cp.rightMargin = Ui.dp(c, 10);
        cp.leftMargin = Ui.dp(c, 4);

        String title = t.note != null && t.note.length() > 0 ? t.note
                : (t.category != null && t.category.length() > 0 ? t.category : kindLabel(t));

        // line 1: the movement's own name, with its figure on the numeric side
        LinearLayout line1 = Ui.horizontal(c);
        if (kindTag != null) {
            TextView tag = Ui.pill(c, kindTag, Ui.SOFT, Ui.PRIMARY);
            LinearLayout.LayoutParams kp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            kp.rightMargin = Ui.dp(c, 6);
            line1.addView(tag, kp);
        }
        line1.addView(Ui.text(c, title, Ui.T_TITLE, Ui.TEXT, true), flex());
        if (!t.accounted) {
            TextView pill = Ui.pill(c, "غير محسوب", Ui.SEG, Ui.MUTED);
            LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            pp.rightMargin = Ui.dp(c, 6);
            line1.addView(pill, pp);
        }
        boolean out = "expense".equals(t.kind) || "claim".equals(t.kind);
        boolean repay = "repay".equals(t.kind);
        boolean transfer = "transfer".equals(t.kind);
        // red is money that must go out. A claim is money already out and expected back, so it
        // stays neutral instead of shouting at him every time it appears in a list.
        boolean claim = "claim".equals(t.kind) || "claim_in".equals(t.kind);
        String amount = transfer ? Util.num(t.amount)
                : (out ? "- " : repay ? "" : "+ ") + Util.num(t.amount);
        int color = !t.accounted ? Ui.FAINT : claim ? Ui.SLATE
                : transfer ? Ui.SLATE : out ? Ui.RED : repay ? Ui.MUTED : Ui.GREEN;
        line1.addView(figure(c, amount, color));
        col.addView(line1);

        // line 2: the date
        col.addView(dateLine(c, Util.dateShort(t.ts)));

        // line 3: the details
        String details;
        if (transfer) {
            Db.Account to = t.toAcc > 0 ? Db.get(c).account(t.toAcc) : null;
            details = parts("تحويل", "من " + t.accountName,
                    to == null ? null : "إلى " + to.name);
        } else {
            String catName = t.category != null && t.category.length() > 0 ? t.category : null;
            details = parts(t.accountName, kindLabel(t),
                    catName != null && !catName.equals(title) ? catName : null,
                    t.instTotal > 1 ? "قسط " + t.instNo + "/" + t.instTotal : null,
                    t.settled ? "مسدد" : null);
        }
        col.addView(detailLine(c, details));
        row.addView(col, cp);

        if (click != null) {
            row.setOnClickListener(click);
            Ui.press(row);
        }
        row.setLayoutParams(blockSmall(c));
        return row;
    }

    /**
     * A purchase on the card: its name and what is left of it, the date, then the card and the
     * payment. A settled row shows its cost struck through and says what was paid, from where.
     */
    public static LinearLayout cardItem(Context c, Db.Txn t, View.OnClickListener click) {
        LinearLayout row = shell(c);
        Db.Category cat = t.catId > 0 ? Db.get(c).category(t.catId) : null;
        int glyph = t.catId > 0 ? glyphFor(cat == null ? "tag" : cat.icon) : IconView.TAG;
        row.addView(iconTile(c, glyph, Ui.PRIMARY),
                new LinearLayout.LayoutParams(Ui.dp(c, 36), Ui.dp(c, 36)));

        LinearLayout col = Ui.vertical(c);
        LinearLayout.LayoutParams cp = flex();
        cp.rightMargin = Ui.dp(c, 10);
        cp.leftMargin = Ui.dp(c, 4);

        String title = t.note != null && t.note.length() > 0 ? t.note
                : (t.category != null && t.category.length() > 0 ? t.category : "بند كارت");

        LinearLayout line1 = Ui.horizontal(c);
        line1.addView(Ui.text(c, title, Ui.T_TITLE, Ui.TEXT, true), flex());
        TextView amount;
        if (t.settled) {
            amount = figure(c, Util.num(t.amount), Ui.FAINT);
            amount.setPaintFlags(amount.getPaintFlags()
                    | android.graphics.Paint.STRIKE_THRU_TEXT_FLAG);
        } else {
            amount = figure(c, Util.num(Math.max(0, t.amount - t.paid)), Ui.RED);
        }
        line1.addView(amount);
        col.addView(line1);

        col.addView(dateLine(c, Util.dateShort(t.ts)));

        String paidFrom = null;
        if (t.settled) {
            paidFrom = "اتسدد " + Util.num(t.paid);
            if (t.paidAcc > 0) {
                Db.Account src = Db.get(c).account(t.paidAcc);
                if (src != null) paidFrom = paidFrom + " من " + src.name;
            }
        } else if (t.paid > 0.004) {
            paidFrom = "اتدفع " + Util.num(t.paid) + " من " + Util.num(t.amount);
        }
        col.addView(detailLine(c, parts("على الكارت",
                t.instTotal > 1 ? "قسط " + t.instNo + "/" + t.instTotal : null, paidFrom)));
        row.addView(col, cp);

        if (click != null) {
            row.setOnClickListener(click);
            Ui.press(row);
        }
        row.setLayoutParams(blockSmall(c));
        return row;
    }

    /** A deleted movement: struck through and muted, with the day it was removed. */
    public static LinearLayout txnDeleted(Context c, Db.Txn t, View.OnClickListener click) {
        LinearLayout row = shell(c);
        row.addView(iconTile(c, IconView.TRASH, Ui.FAINT),
                new LinearLayout.LayoutParams(Ui.dp(c, 36), Ui.dp(c, 36)));

        LinearLayout col = Ui.vertical(c);
        LinearLayout.LayoutParams cp = flex();
        cp.rightMargin = Ui.dp(c, 10);
        cp.leftMargin = Ui.dp(c, 4);

        String title = t.note != null && t.note.length() > 0 ? t.note
                : (t.category != null && t.category.length() > 0 ? t.category : "حركة");

        LinearLayout line1 = Ui.horizontal(c);
        TextView h = Ui.text(c, title, Ui.T_TITLE, Ui.FAINT, true);
        h.setPaintFlags(h.getPaintFlags() | android.graphics.Paint.STRIKE_THRU_TEXT_FLAG);
        line1.addView(h, flex());
        TextView v = figure(c, Util.num(t.amount), Ui.FAINT);
        v.setPaintFlags(v.getPaintFlags() | android.graphics.Paint.STRIKE_THRU_TEXT_FLAG);
        line1.addView(v);
        col.addView(line1);

        col.addView(dateLine(c, "اتشالت " + Util.dateShort(t.deletedTs)));
        col.addView(detailLine(c, parts(t.accountName,
                t.category != null && t.category.length() > 0 && !t.category.equals(title)
                        ? t.category : null)));
        row.addView(col, cp);

        if (click != null) {
            row.setOnClickListener(click);
            Ui.press(row);
        }
        row.setLayoutParams(blockSmall(c));
        return row;
    }

    /** A debt: the person and what is left, the due date, then the direction and the notes. */
    public static LinearLayout debt(Context c, final Db.Debt d, View.OnClickListener click) {
        LinearLayout row = shell(c);
        row.addView(iconTile(c, IconView.DEBT, Ui.PRIMARY),
                new LinearLayout.LayoutParams(Ui.dp(c, 36), Ui.dp(c, 36)));

        LinearLayout col = Ui.vertical(c);
        LinearLayout.LayoutParams cp = flex();
        cp.rightMargin = Ui.dp(c, 10);
        cp.leftMargin = Ui.dp(c, 4);

        LinearLayout line1 = Ui.horizontal(c);
        line1.addView(Ui.text(c, d.person + (d.done ? "  \u2713" : ""), Ui.T_TITLE,
                d.done ? Ui.MUTED : Ui.TEXT, true), flex());
        if (!d.done && d.dueTs > 0 && Util.daysUntil(d.dueTs) < 0) {
            TextView late = Ui.pill(c, "متأخر", Ui.RED_SOFT, Ui.RED);
            LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            pp.rightMargin = Ui.dp(c, 6);
            line1.addView(late, pp);
        }
        double remain = Math.max(0, d.amount - d.paid);
        int color = d.done ? Ui.FAINT : ("in".equals(d.direction) ? Ui.GREEN : Ui.RED);
        line1.addView(figure(c, Util.num(remain), color));
        col.addView(line1);

        col.addView(dateLine(c, d.dueTs > 0 ? Util.dueLabel(d.dueTs) : "بدون تاريخ"));
        col.addView(detailLine(c, parts("in".equals(d.direction) ? "ليك" : "عليك",
                d.paid > 0.004
                        ? "اتدفع " + Util.num(d.paid) + " من " + Util.num(d.amount) : null,
                d.note)));
        row.addView(col, cp);

        if (click != null) {
            row.setOnClickListener(click);
            Ui.press(row);
        }
        row.setLayoutParams(blockSmall(c));
        return row;
    }

    /**
     * One bill: the three lines, a hairline, and the pay row that belongs to the same block.
     * Tapping the lines opens the bill's record; tapping the pay row pays it. On a settled bill
     * the row keeps its word, because a top-up is still allowed, but its ink goes quiet so the
     * finished rows do not compete with the ones still owed.
     */
    public static LinearLayout recur(Context c, Db.Recur r, boolean paid, String payWord,
                                     View.OnClickListener openRecord, View.OnClickListener payClick) {
        LinearLayout block = Ui.vertical(c);
        block.setBackground(Ui.round(Ui.CARD, Ui.RADIUS_CARD, c));

        LinearLayout main = Ui.horizontal(c);
        main.setBackground(Ui.round(Ui.CARD, Ui.RADIUS_CARD, c));
        main.setPadding(Ui.dp(c, Ui.PAD_H), Ui.dp(c, Ui.PAD_V),
                Ui.dp(c, Ui.PAD_H), Ui.dp(c, Ui.PAD_V));
        main.addView(iconTile(c, "sub".equals(r.kind) ? IconView.PLAY : IconView.BILL, Ui.PRIMARY),
                new LinearLayout.LayoutParams(Ui.dp(c, 36), Ui.dp(c, 36)));

        LinearLayout col = Ui.vertical(c);
        LinearLayout.LayoutParams cp = flex();
        cp.rightMargin = Ui.dp(c, 10);
        cp.leftMargin = Ui.dp(c, 4);

        // what he actually paid leads when the bill came in higher than expected: the settled
        // amount is the money that left, not the estimate
        String mk = Util.monthKey(System.currentTimeMillis());
        double realPaid = Db.get(c).recurPaidTotalIn(r.id, mk);
        double paidSoFar = realPaid > 0.004 ? realPaid : Db.get(c).recurPaidIn(r, mk);
        boolean over = paid && realPaid > r.amount + 0.004;
        double left = Math.max(0, r.amount - paidSoFar);

        // line 1: the name, and the one figure that is his to act on, with the word under it
        // that says what that figure is: the money that really left, what is still left, or what
        // is expected when nothing has been paid yet. The caption is the state, so there is no
        // second word further down saying the same thing.
        boolean part = !paid && paidSoFar > 0.004;
        String caption = paid ? "مدفوع" : (part ? "فاضل" : "متوقع");
        int figColor = paid ? Ui.FAINT : (part ? Ui.AMBER : Ui.RED);
        LinearLayout line1 = Ui.horizontal(c);
        line1.addView(Ui.text(c, r.name + (r.active ? "" : "  (موقوف)"), Ui.T_TITLE,
                r.active ? Ui.TEXT : Ui.MUTED, true), flex());
        line1.addView(figureWithCaption(c, Util.num(paid ? realPaid : left), figColor,
                caption, figColor));
        col.addView(line1);

        // line 2: when it falls due and which kind it is, then the one number that is not already
        // on the card - what he has paid on a part paid bill, or the estimate where the bill came
        // in over it. One line only: if it ever runs out of room the tail gives way, never the day
        // or the kind.
        String extra = paid ? (over ? " · متوقع " + Util.num(r.amount) : "")
                : (part ? " · اتدفع " + Util.num(paidSoFar) : "");
        TextView due = dateLine(c, "يوم " + r.dueDay + " من الشهر · "
                + ("sub".equals(r.kind) ? "اشتراك" : "فاتورة") + extra
                + (r.note != null && r.note.length() > 0 ? " · " + r.note : ""));
        due.setSingleLine(true);
        due.setEllipsize(TextUtils.TruncateAt.END);
        col.addView(due);
        main.addView(col, cp);
        block.addView(main);

        View rule = new View(c);
        rule.setBackgroundColor(Ui.LINE);
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(c, 1));
        rp.leftMargin = Ui.dp(c, Ui.PAD_H);
        rp.rightMargin = Ui.dp(c, Ui.PAD_H);
        block.addView(rule, rp);

        TextView pay = Ui.text(c, payWord, 13, paid ? Ui.MUTED : Ui.PRIMARY, true);
        pay.setGravity(Gravity.CENTER);
        pay.setPadding(0, Ui.dp(c, 13), 0, Ui.dp(c, 13));
        pay.setBackground(Ui.round(Ui.CARD, Ui.RADIUS_CARD, c));
        if (payClick != null) {
            pay.setOnClickListener(payClick);
            Ui.press(pay);
        }
        block.addView(pay);

        if (openRecord != null) {
            main.setOnClickListener(openRecord);
            Ui.press(main);
        }
        block.setLayoutParams(blockSmall(c));
        return block;
    }

    public static LinearLayout stat(Context c, String label, String value, int valueColor) {
        return Ui.statCard(c, label, value, valueColor, null);
    }

    public static LinearLayout.LayoutParams block(Context c) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.topMargin = Ui.dp(c, 12);
        return p;
    }

    public static LinearLayout.LayoutParams block(Context c, int topDp) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.topMargin = Ui.dp(c, topDp);
        return p;
    }

    public static LinearLayout.LayoutParams blockSmall(Context c) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.topMargin = Ui.dp(c, Ui.GAP_SMALL);
        return p;
    }

    /**
     * A line of money that must go out: red, right aligned, one line, no bar and no container.
     * Bills, subscriptions and debts use the same shape.
     */
    public static TextView redLine(Context c, String text) {
        TextView t = Ui.text(c, text, 12.5f, Ui.RED, true);
        t.setMaxLines(2);
        return t;
    }

    /** Small heading with an optional tappable action on the far side. */
    public static LinearLayout sectionHead(Context c, String title, String action,
                                           View.OnClickListener l) {
        LinearLayout row = Ui.horizontal(c);
        row.setPadding(0, Ui.dp(c, 20), 0, Ui.dp(c, Ui.GAP_TITLE));
        row.addView(Ui.text(c, title, Ui.T_SECTION, Ui.TEXT, true));
        View spacer = new View(c);
        row.addView(spacer, new LinearLayout.LayoutParams(0, 1, 1f));
        if (action != null) {
            TextView a = Ui.text(c, action, 12.5f, Ui.PRIMARY, true);
            if (l != null) a.setOnClickListener(l);
            row.addView(a);
        }
        return row;
    }
}
