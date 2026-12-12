package com.instinct.masareef;

import java.util.Calendar;
import java.util.Locale;

/**
 * Every number the app computes, in one place with no Android imports, so it can be run and
 * tested on a plain JVM (`./run_tests.sh`) instead of only on a phone.
 *
 * Nothing here touches the database, the screen or the clock unless it is handed a time.
 * The app's other classes call these; they do not reimplement them.
 */
public final class Maths {

    /** Day of the month a card payment is due (in the month after the purchase). */
    public static final int DUE_DAY = 25;

    /** -1 = the statement closes on the last day of the month (NBE rule, max 55 days). */
    public static final int STATEMENT_DAY = -1;

    /** 0 = no cutoff: every purchase rolls to the next month's due day. */
    public static final int CUTOFF_DAY = 0;

    /** Below this, a figure is zero. One place, so every screen agrees. */
    public static final double EPS = 0.004;

    private Maths() {}

    // ---------------------------------------------------------------- calendar

    public static Calendar cal(long ts) {
        Calendar k = Calendar.getInstance();
        k.setTimeInMillis(ts);
        return k;
    }

    private static void zeroTime(Calendar k) {
        k.set(Calendar.HOUR_OF_DAY, 0);
        k.set(Calendar.MINUTE, 0);
        k.set(Calendar.SECOND, 0);
        k.set(Calendar.MILLISECOND, 0);
    }

    public static long startOfDay(long ts) {
        Calendar k = cal(ts);
        zeroTime(k);
        return k.getTimeInMillis();
    }

    public static long endOfDay(long ts) {
        return startOfDay(ts) + 24L * 60L * 60L * 1000L;
    }

    public static long day(int year, int monthZero, int dayOfMonth) {
        Calendar k = Calendar.getInstance();
        k.clear();
        k.set(year, monthZero, dayOfMonth, 0, 0, 0);
        return k.getTimeInMillis();
    }

    /**
     * The fiscal year runs 1 July to 30 June. This is the first day of the fiscal year the given
     * day falls in: 11 December 2026 gives 1 July 2026, and 2 March 2027 gives 1 July 2026 too.
     */
    public static long fiscalStart(long ts) {
        Calendar k = cal(ts);
        int y = k.get(Calendar.YEAR);
        if (k.get(Calendar.MONTH) < Calendar.JULY) y--;
        return day(y, Calendar.JULY, 1);
    }

    /** The first day of the next fiscal year: the exclusive end of the one that holds the day. */
    public static long fiscalNext(long ts) {
        Calendar k = cal(fiscalStart(ts));
        return day(k.get(Calendar.YEAR) + 1, Calendar.JULY, 1);
    }

    public static long monthStart(long ts, int offsetMonths) {
        Calendar k = cal(ts);
        k.set(Calendar.DAY_OF_MONTH, 1);
        zeroTime(k);
        k.add(Calendar.MONTH, offsetMonths);
        return k.getTimeInMillis();
    }

    /** Start of the salary cycle that contains ts. startDay <= 1 means the calendar month. */
    public static long cycleStart(long ts, int startDay) {
        if (startDay <= 1) return monthStart(ts, 0);
        Calendar s = cal(ts);
        int today = s.get(Calendar.DAY_OF_MONTH);
        s.set(Calendar.DAY_OF_MONTH, Math.min(startDay, s.getActualMaximum(Calendar.DAY_OF_MONTH)));
        zeroTime(s);
        if (today < s.get(Calendar.DAY_OF_MONTH)) {
            s.add(Calendar.MONTH, -1);
            s.set(Calendar.DAY_OF_MONTH,
                    Math.min(startDay, s.getActualMaximum(Calendar.DAY_OF_MONTH)));
            zeroTime(s);
        }
        return s.getTimeInMillis();
    }

    /** Start of the cycle that follows the one beginning at cycleStartTs. */
    public static long cycleEnd(long cycleStartTs, int startDay) {
        Calendar s = cal(cycleStartTs);
        s.add(Calendar.MONTH, 1);
        int maxDay = s.getActualMaximum(Calendar.DAY_OF_MONTH);
        s.set(Calendar.DAY_OF_MONTH, Math.min(Math.max(startDay, 1), maxDay));
        zeroTime(s);
        return s.getTimeInMillis();
    }

    public static long addMonths(long ts, int months) {
        Calendar k = cal(ts);
        k.add(Calendar.MONTH, months);
        return k.getTimeInMillis();
    }

    /** A purchase in month M is due on DUE_DAY of M+1 (or M+2 past the cutoff day). */
    public static long dueDateFor(long purchaseTs) {
        return dueDateFor(purchaseTs, DUE_DAY, CUTOFF_DAY);
    }

    public static long dueDateFor(long purchaseTs, int dueDay, int cutoffDay) {
        Calendar c = cal(purchaseTs);
        int purchaseDay = c.get(Calendar.DAY_OF_MONTH);
        c.set(Calendar.DAY_OF_MONTH, 1);
        zeroTime(c);
        c.add(Calendar.MONTH, 1);
        if (cutoffDay > 0 && purchaseDay > cutoffDay) c.add(Calendar.MONTH, 1);
        int maxDay = c.getActualMaximum(Calendar.DAY_OF_MONTH);
        c.set(Calendar.DAY_OF_MONTH, Math.min(dueDay, maxDay));
        return c.getTimeInMillis();
    }

    /**
     * Whole days from one day to another, counted on calendar days so a daylight-saving night
     * can never make a claim a day younger or older than it really is. Never negative.
     */
    public static int ageDays(long fromTs, long toTs) {
        if (fromTs <= 0) return 0;
        double days = (startOfDay(toTs) - startOfDay(fromTs)) / 86400000.0;
        int n = (int) Math.round(days);
        return Math.max(0, n);
    }

    // ----------------------------------------------------------------- numbers

    /** Two decimals, sign placed by hand so RTL never moves it to the right. */
    public static String num(double v) {
        double a = Math.abs(v);
        // a whole amount reads as a whole number: "4,056" not "4,056.00"
        String body = Math.abs(a - Math.rint(a)) < 0.005
                ? String.format(Locale.US, "%,.0f", a)
                : String.format(Locale.US, "%,.2f", a);
        return v < -EPS ? "-" + body : body;
    }

    /** A number safe to drop into an RTL sentence: the sign stays on the left. */
    public static String numLtr(double v) {
        return "\u202A" + num(v) + "\u202C";
    }

    /** Converts Arabic-Indic (٠-٩) and Persian (۰-۹) digits to plain ASCII digits. */
    public static String normalizeDigits(String in) {
        if (in == null) return "";
        StringBuilder sb = new StringBuilder(in.length());
        for (int i = 0; i < in.length(); i++) {
            char ch = in.charAt(i);
            if (ch >= '\u0660' && ch <= '\u0669') sb.append((char) ('0' + (ch - '\u0660')));
            else if (ch >= '\u06F0' && ch <= '\u06F9') sb.append((char) ('0' + (ch - '\u06F0')));
            else if (ch == '\u066B' || ch == '\u060C') sb.append('.');
            else sb.append(ch);
        }
        return sb.toString();
    }

    /** Parses "12+35*2" or "12.5" into a value; NaN when it is not a valid amount. */
    /** True for a digit in any script the phone may send: Latin, Arabic-Indic, or Persian. */
    public static boolean isDigitAny(char ch) {
        return (ch >= '0' && ch <= '9')
                || (ch >= '\u0660' && ch <= '\u0669')
                || (ch >= '\u06F0' && ch <= '\u06F9');
    }

    /**
     * Everything a numeric field is allowed to keep, so a paste of "1,500 جنيه" becomes 1,500 and
     * a pasted letter never reaches the field. Digits in any script stay as typed.
     */
    public static String keepNumeric(CharSequence src, boolean decimal) {
        if (src == null) return "";
        StringBuilder sb = new StringBuilder(src.length());
        for (int i = 0; i < src.length(); i++) {
            char ch = src.charAt(i);
            if (isDigitAny(ch)) sb.append(ch);
            else if (decimal && (ch == '.' || ch == '\u066B' || ch == ',' || ch == '\u066C')) {
                sb.append(ch);
            }
        }
        return sb.toString();
    }

    public static double parseAmount(String raw) {
        if (raw == null) return Double.NaN;
        String t = normalizeDigits(raw.trim());
        if (t.length() == 0) return Double.NaN;
        double v = Calc.eval(t);
        if (Double.isNaN(v)) {
            try {
                v = Double.parseDouble(t.replace(",", "").replace(" ", ""));
            } catch (NumberFormatException e) {
                return Double.NaN;
            }
        }
        return v;
    }

    // ------------------------------------------------------- the two home figures

    /**
     * [0] what is left of the income before settling, [1] after the card and the debts.
     * Both screens and the tests use this, so the two figures can never disagree.
     */
    /**
     * The period pair, consistent by construction. Before settlement is the period's income
     * minus what actually left his own accounts; after settlement is the same minus the period's
     * card purchases. So the two pairs on screen (spend with/without the card, and what is left
     * after/before) differ by exactly the same number, and income minus the with-card spend is
     * the remaining figure in both variants.
     */
    public static double[] netPeriod(double income, double pocketSpend, double cardSpend) {
        double before = income - pocketSpend;
        double after = before - Math.max(0, cardSpend);
        return new double[]{before, after};
    }

    public static double[] netFigures(double income, double spent, double cardDebt,
                                      double debtsOwed) {
        double before = income - spent;
        double after = before - Math.max(0, cardDebt) - Math.max(0, debtsOwed);
        return new double[]{before, after};
    }

    /**
     * Which purchase each payment covered: payments go to the oldest purchase first, and a
     * purchase is only settled when it is fully covered. This is the one rule the card uses;
     * `paidAcc` comes back filled with the account each item was paid from.
     */
    public static double[] allocate(double[] payments, long[] paymentFrom, double[] itemAmounts,
                                    long[] paidAcc) {
        int n = itemAmounts.length;
        double[] paid = new double[n];
        if (paidAcc != null) java.util.Arrays.fill(paidAcc, 0L);
        int idx = 0;
        for (int p = 0; p < payments.length; p++) {
            double rem = payments[p];
            long from = paymentFrom != null && p < paymentFrom.length ? paymentFrom[p] : 0;
            while (rem > EPS && idx < n) {
                double left = itemAmounts[idx] - paid[idx];
                if (left <= EPS) {
                    idx++;
                    continue;
                }
                double take = Math.min(rem, left);
                paid[idx] += take;
                if (paidAcc != null) paidAcc[idx] = from;
                rem -= take;
                if (itemAmounts[idx] - paid[idx] <= EPS) idx++;
            }
        }
        return paid;
    }
}
