package com.instinct.masareef;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;

import java.util.Calendar;
import java.util.List;

/** Local alarms and notifications: one daily nudge, one reminder before each debt due date. */
public final class Reminders {

    public static final String CH_DAILY = "daily_nudge";
    public static final String CH_DEBT = "debt_due";
    public static final String CH_WEEKLY = "weekly_summary";

    public static final String EXTRA_KIND = "kind";
    public static final String EXTRA_ID = "id";
    public static final String KIND_DAILY = "daily";
    public static final String KIND_DEBT = "debt";
    public static final String KIND_CARD = "card";
    public static final String KIND_WEEKLY = "weekly";

    private static final int RC_DAILY = 100;

    private Reminders() {}

    public static void ensureChannels(Context c) {
        if (Build.VERSION.SDK_INT < 26) return;
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        NotificationChannel daily = new NotificationChannel(CH_DAILY, "تذكير تسجيل المصروف",
                NotificationManager.IMPORTANCE_DEFAULT);
        daily.setDescription("تذكير يومي لو نسيت تسجّل مصروف");
        nm.createNotificationChannel(daily);
        NotificationChannel debt = new NotificationChannel(CH_DEBT, "تذكير مواعيد الديون",
                NotificationManager.IMPORTANCE_HIGH);
        debt.setDescription("تنبيه قبل ميعاد دين بمدة محددة");
        nm.createNotificationChannel(debt);
        NotificationChannel weekly = new NotificationChannel(CH_WEEKLY, "الملخص الأسبوعي",
                NotificationManager.IMPORTANCE_DEFAULT);
        weekly.setDescription("ملخص أسبوعي بالمصروف واللي فاضل");
        nm.createNotificationChannel(weekly);
    }

    public static void scheduleAll(Context c) {
        ensureChannels(c);
        scheduleDaily(c);
        scheduleDebts(c);
        scheduleCards(c);
        scheduleWeekly(c);
    }

    // ---------------- weekly summary ----------------
    public static boolean weeklyEnabled(Context c) {
        return "1".equals(Db.get(c).setting("weekly_enabled", "0"));
    }

    public static int weeklyDay(Context c) {
        return parseInt(Db.get(c).setting("weekly_day", "6"), 6);
    }

    public static int weeklyHour(Context c) {
        return parseInt(Db.get(c).setting("weekly_hour", "20"), 20);
    }

    public static int weeklyMinute(Context c) {
        return parseInt(Db.get(c).setting("weekly_min", "0"), 0);
    }

    public static long nextWeekly(Context c) {
        Calendar k = Calendar.getInstance();
        k.set(Calendar.HOUR_OF_DAY, weeklyHour(c));
        k.set(Calendar.MINUTE, weeklyMinute(c));
        k.set(Calendar.SECOND, 0);
        k.set(Calendar.MILLISECOND, 0);
        int target = weeklyDay(c);
        while (k.get(Calendar.DAY_OF_WEEK) != target
                || k.getTimeInMillis() <= System.currentTimeMillis()) {
            k.add(Calendar.DAY_OF_MONTH, 1);
        }
        return k.getTimeInMillis();
    }

    public static void scheduleWeekly(Context c) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        PendingIntent pi = pending(c, 6001, KIND_WEEKLY, 0);
        if (!weeklyEnabled(c)) {
            am.cancel(pi);
            return;
        }
        set(c, nextWeekly(c), pi);
    }

    /** Spent so far this cycle, what is left of the salary, and any budget already blown. */
    public static void notifyWeekly(Context c) {
        Db db = Db.get(c);
        int startDay = db.cycleStartDay();
        long from = Util.cycleStart(System.currentTimeMillis(), startDay);
        long to = Util.cycleEnd(from, startDay);
        double spent = db.total(from, to, "expense");
        StringBuilder sb = new StringBuilder();
        sb.append("صرفت ").append(Util.num(spent)).append(" ").append(db.currency())
                .append(" الشهر ده");
        double salary = db.salary();
        if (salary > 0) {
            double left = salary - spent;
            sb.append(" · فاضل من المرتب ").append(Util.num(left));
        }
        int over = 0;
        for (Object[] b : db.budgets()) {
            long catId = (Long) b[1];
            double cap = (Double) b[2];
            if (cap > 0 && db.spentInCategory(catId, from, to) > cap) over++;
        }
        if (over > 0) sb.append(" · ").append(over).append(" ميزانية اتعدت");
        post(c, CH_WEEKLY, 6002, "ملخص الأسبوع", sb.toString(), MainActivity.class);
        scheduleWeekly(c);
    }

    public static boolean dailyEnabled(Context c) {
        return "1".equals(Db.get(c).setting("daily_enabled", "1"));
    }

    public static int dailyHour(Context c) {
        return parseInt(Db.get(c).setting("daily_hour", "21"), 21);
    }

    public static int dailyMinute(Context c) {
        return parseInt(Db.get(c).setting("daily_min", "0"), 0);
    }

    public static int debtLeadDays(Context c) {
        return parseInt(Db.get(c).setting("debt_lead", "2"), 2);
    }

    private static int parseInt(String s, int def) {
        try {
            return Integer.parseInt(s.trim());
        } catch (Exception e) {
            return def;
        }
    }

    private static PendingIntent pending(Context c, int requestCode, String kind, long id) {
        Intent i = new Intent(c, ReminderReceiver.class);
        i.setAction("com.instinct.masareef.REMIND." + kind + "." + id);
        i.putExtra(EXTRA_KIND, kind);
        i.putExtra(EXTRA_ID, id);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= 23) flags |= PendingIntent.FLAG_IMMUTABLE;
        return PendingIntent.getBroadcast(c, requestCode, i, flags);
    }

    private static void set(Context c, long at, PendingIntent pi) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        if (at < System.currentTimeMillis() + 1000) at = System.currentTimeMillis() + 5000;
        // exact when the system lets us: a bill due at 9am should not arrive at 2pm in Doze.
        // From Android 12 the app must be granted exact alarms, and it can be taken back, so
        // both the check and the call are guarded and the inexact path stays as the fallback.
        boolean exact = Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms();
        if (exact) {
            try {
                if (Build.VERSION.SDK_INT >= 23) {
                    am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
                } else {
                    am.setExact(AlarmManager.RTC_WAKEUP, at, pi);
                }
                return;
            } catch (SecurityException ignored) {
                // permission withdrawn between the check and the call: fall through
            }
        }
        if (Build.VERSION.SDK_INT >= 23) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
        } else {
            am.set(AlarmManager.RTC_WAKEUP, at, pi);
        }
    }

    /** Next occurrence of the daily reminder time. */
    public static long nextDaily(Context c) {
        Calendar k = Calendar.getInstance();
        k.set(Calendar.HOUR_OF_DAY, dailyHour(c));
        k.set(Calendar.MINUTE, dailyMinute(c));
        k.set(Calendar.SECOND, 0);
        k.set(Calendar.MILLISECOND, 0);
        if (k.getTimeInMillis() <= System.currentTimeMillis()) {
            k.add(Calendar.DAY_OF_MONTH, 1);
        }
        return k.getTimeInMillis();
    }

    public static void scheduleDaily(Context c) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        PendingIntent pi = pending(c, RC_DAILY, KIND_DAILY, 0);
        if (!dailyEnabled(c)) {
            am.cancel(pi);
            return;
        }
        set(c, nextDaily(c), pi);
    }

    /** Two alarms per open debt: a heads-up before the due date, and the due date itself. */
    public static void scheduleDebts(Context c) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        List<Db.Debt> debts = Db.get(c).debts(null);
        long now = System.currentTimeMillis();
        int lead = debtLeadDays(c);
        for (Db.Debt d : debts) {
            int rcSoon = 1000 + (int) (d.id * 2);
            int rcDue = rcSoon + 1;
            PendingIntent soon = pending(c, rcSoon, KIND_DEBT, d.id);
            PendingIntent due = pending(c, rcDue, KIND_DEBT, d.id);
            if (d.done || d.dueTs <= 0) {
                am.cancel(soon);
                am.cancel(due);
                continue;
            }
            long at = 10 * 60 * 60 * 1000L;
            long soonAt = Util.startOfDay(d.dueTs) - lead * 24L * 60 * 60 * 1000 + at;
            long dueAt = Util.startOfDay(d.dueTs) + at;
            if (soonAt > now) set(c, soonAt, soon);
            else am.cancel(soon);
            if (dueAt > now) set(c, dueAt, due);
            else am.cancel(due);
        }
    }

    /** One heads-up before the next card due date, and one on the day itself. */
    public static void scheduleCards(Context c) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        Db db = Db.get(c);
        Db.Account card = db.card();
        if (card == null) return;
        int rcSoon = 5000 + (int) (card.id * 2);
        int rcDue = rcSoon + 1;
        PendingIntent soon = pending(c, rcSoon, KIND_CARD, card.id);
        PendingIntent duePi = pending(c, rcDue, KIND_CARD, card.id);
        long due = db.cardNextDue(card.id);
        long now = System.currentTimeMillis();
        if (due <= 0) {
            am.cancel(soon);
            am.cancel(duePi);
            return;
        }
        long at = 10 * 60 * 60 * 1000L;
        long soonAt = Util.startOfDay(due) - debtLeadDays(c) * 24L * 60 * 60 * 1000 + at;
        long dueAt = Util.startOfDay(due) + at;
        if (soonAt > now) set(c, soonAt, soon);
        else am.cancel(soon);
        if (dueAt > now) set(c, dueAt, duePi);
        else am.cancel(duePi);
    }

    public static void notifyCard(Context c, long cardId) {
        Db db = Db.get(c);
        Db.Account card = db.account(cardId);
        if (card == null || card.outstanding <= 0) return;
        long due = db.cardNextDue(cardId);
        String when = due > 0 ? "أقرب استحقاق " + Util.date(due) + " (" + Util.dueLabel(due) + ")" : "";
        post(c, CH_DEBT, 4000 + (int) cardId, "استحقاق كريدت كارد",
                Util.money(c, card.outstanding) + " مطلوبة — " + when, MainActivity.class);
    }

    public static void notifyDaily(Context c) {
        Db db = Db.get(c);
        long today = Util.startOfDay(System.currentTimeMillis());
        if (db.hasExpenseOn(today, today + 24L * 60 * 60 * 1000)) return;
        post(c, CH_DAILY, 2001, "ماتنساش مصروف النهاردة",
                "لسه مسجّلتش أي مصروف النهاردة. دقيقة واحدة وتقفلها.", MainActivity.class);
    }

    public static void postTest(Context c) {
        ensureChannels(c);
        post(c, CH_DAILY, 9001, "الإشعارات شغالة",
                "ده إشعار تجريبي من مصاريفي. التذكير اليومي هيتابع لوحده.", MainActivity.class);
    }

    public static void notifyDebt(Context c, long debtId) {
        Db.Debt d = Db.get(c).debt(debtId);
        if (d == null || d.done) return;
        String title = "in".equals(d.direction) ? "دين ليك مستحق" : "دين عليك مستحق";
        String when = Util.daysUntil(d.dueTs) == 0 ? "النهاردة" : Util.dueLabel(d.dueTs);
        String text = d.person + " — " + Util.money(c, d.amount - d.paid) + " — " + when;
        post(c, CH_DEBT, 3000 + (int) debtId, title, text, MainActivity.class);
    }

    private static void post(Context c, String channel, int id, String title, String text, Class<?> target) {
        if (Build.VERSION.SDK_INT >= 33
                && c.checkSelfPermission("android.permission.POST_NOTIFICATIONS") != PackageManager.PERMISSION_GRANTED) {
            return;
        }
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        Intent open = new Intent(c, target);
        open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= 23) flags |= PendingIntent.FLAG_IMMUTABLE;
        PendingIntent pi = PendingIntent.getActivity(c, id + 7, open, flags);

        Notification.Builder b;
        if (Build.VERSION.SDK_INT >= 26) b = new Notification.Builder(c, channel);
        else b = new Notification.Builder(c);
        b.setSmallIcon(android.R.drawable.ic_popup_reminder)
                .setColor(0xFF4F46E5)
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(new Notification.BigTextStyle().bigText(text))
                .setAutoCancel(true)
                .setContentIntent(pi);
        if (Build.VERSION.SDK_INT < 26) b.setPriority(Notification.PRIORITY_DEFAULT);
        nm.notify(id, b.build());
    }
}
