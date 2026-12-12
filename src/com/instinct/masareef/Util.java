package com.instinct.masareef;

import android.content.Context;

import java.util.Calendar;

/**
 * Android-side helpers. The arithmetic itself lives in {@link Maths}, which has no Android
 * imports and is covered by ./run_tests.sh; everything here delegates to it.
 */
public final class Util {

    public static final String[] MONTHS_AR = {
            "يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو",
            "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر"
    };

    private Util() {}

    public static String numLtr(double v) {
        return Maths.numLtr(v);
    }

    public static String num(double v) {
        return Maths.num(v);
    }

    public static String money(Context c, double v) {
        return num(v) + " " + Db.get(c).currency();
    }

    public static Calendar cal(long ts) {
        return Maths.cal(ts);
    }

    public static long now() {
        return System.currentTimeMillis();
    }

    public static long startOfDay(long ts) {
        return Maths.startOfDay(ts);
    }

    public static long endOfDay(long ts) {
        return Maths.endOfDay(ts);
    }

    public static long day(int year, int monthZero, int dayOfMonth) {
        return Maths.day(year, monthZero, dayOfMonth);
    }

    public static long fiscalStart(long ts) {
        return Maths.fiscalStart(ts);
    }

    public static long fiscalNext(long ts) {
        return Maths.fiscalNext(ts);
    }

    public static long monthStart(long ts, int offsetMonths) {
        return Maths.monthStart(ts, offsetMonths);
    }

    public static long cycleStart(long ts, int startDay) {
        return Maths.cycleStart(ts, startDay);
    }

    public static long cycleEnd(long cycleStartTs, int startDay) {
        return Maths.cycleEnd(cycleStartTs, startDay);
    }

    public static long addMonths(long ts, int months) {
        return Maths.addMonths(ts, months);
    }

    /**
     * The one date format of the app: the day and the month's name, the way he says a date out
     * loud. A year is only added where a record would otherwise be ambiguous, through
     * {@link #dateWithYear(long)}.
     */
    public static String date(long ts) {
        return dateShort(ts);
    }

    /** Day, month's name and year, for the few places where the year has to be on the record. */
    public static String dateWithYear(long ts) {
        Calendar k = cal(ts);
        return k.get(Calendar.DAY_OF_MONTH) + " " + MONTHS_AR[k.get(Calendar.MONTH)] + " "
                + k.get(Calendar.YEAR);
    }

    public static String dateShort(long ts) {
        Calendar k = cal(ts);
        return k.get(Calendar.DAY_OF_MONTH) + " " + MONTHS_AR[k.get(Calendar.MONTH)];
    }

    public static String monthTitle(long ts) {
        Calendar k = cal(ts);
        return MONTHS_AR[k.get(Calendar.MONTH)] + " " + k.get(Calendar.YEAR);
    }

    public static String monthKey(long ts) {
        Calendar k = cal(ts);
        return k.get(Calendar.YEAR) + "-" + (k.get(Calendar.MONTH) + 1);
    }

    public static String weekday(long ts) {
        String[] ar = {"الأحد", "الاثنين", "الثلاثاء", "الأربعاء", "الخميس", "الجمعة", "السبت"};
        return ar[cal(ts).get(Calendar.DAY_OF_WEEK) - 1];
    }

    /** Days from today until ts (negative when in the past). */
    public static long daysUntil(long ts) {
        long a = startOfDay(now());
        long b = startOfDay(ts);
        return Math.round((b - a) / (24.0 * 60 * 60 * 1000));
    }

    public static String dueLabel(long ts) {
        long d = daysUntil(ts);
        if (d == 0) return "النهاردة";
        if (d == 1) return "بكرة";
        if (d == -1) return "امبارح";
        if (d > 1) return "بعد " + d + " يوم";
        return "متأخر " + (-d) + " يوم";
    }

    public static String orDash(String s) {
        return s == null || s.trim().length() == 0 ? "—" : s;
    }

    public static String normalizeDigits(String in) {
        return Maths.normalizeDigits(in);
    }

    public static double parseAmount(String raw) {
        return Maths.parseAmount(raw);
    }
}
