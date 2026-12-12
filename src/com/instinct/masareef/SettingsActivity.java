package com.instinct.masareef;

import android.app.AlertDialog;
import android.app.TimePickerDialog;
import android.content.Intent;
import android.net.Uri;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.TimePicker;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.List;

/** Everything that is not a daily number: salary, cycle, categories, budgets, lock, backup. */
public class SettingsActivity extends BaseActivity {

    private static final int RC_IMPORT = 501;

    @Override
    protected void build() {
        setTitleText("الإعدادات");

        // ---- appearance
        page.addView(section("المظهر"));
        page.addView(row("وضع التطبيق", themeLabel(), v -> pickTheme()), Rows.blockSmall(this));

        // ---- money
        page.addView(section("الفلوس"));
        page.addView(row("المرتب الشهري", Util.num(db.salary()) + " " + db.currency(),
                v -> editSalary()), Rows.blockSmall(this));
        Db.Account salaryAcc = db.salaryAccount();
        String salaryWhere;
        if (salaryAcc == null) {
            salaryWhere = "مفيش حساب شخصي";
        } else if (!db.salaryAccountIsDefault()) {
            salaryWhere = salaryAcc.name;
        } else if (db.hasBankAccount()) {
            salaryWhere = salaryAcc.name + " · الحساب البنكي";
        } else {
            salaryWhere = salaryAcc.name + " · مفيش حساب بنكي، فالمرتب بيتحصل عليه";
        }
        page.addView(row("المرتب بيتحصل على", salaryWhere, v -> pickSalaryAccount()),
                Rows.blockSmall(this));

        page.addView(row("تحصيل المرتب تلقائي",
                db.salaryAuto() ? "بيتسجل كدخل أول كل دورة" : "متوقف · سجّله بنفسك",
                v -> {
                    db.setSalaryAuto(!db.salaryAuto());
                    if (db.salaryAuto()) Db.get(this).ensureSalaryPosted();
                    rebuild();
                }), Rows.blockSmall(this));

        final long cycFrom = Util.cycleStart(System.currentTimeMillis(), db.cycleStartDay());
        final long cycTo = Util.cycleEnd(cycFrom, db.cycleStartDay());
        final boolean posted = db.salaryPosted(cycFrom, cycTo);
        page.addView(row("مرتب الشهر ده", posted ? "متسجل كدخل" : "لسه متسجلش",
                v -> {
                    if (posted) {
                        toast("المرتب متسجل الشهر ده بالفعل");
                        return;
                    }
                    if (db.salary() <= 0.004) {
                        toast("حدد المرتب الشهري الأول");
                        return;
                    }
                    if (db.postSalaryNow()) {
                        toast("اتسجل المرتب كدخل");
                        rebuild();
                    }
                }), Rows.blockSmall(this));

        page.addView(row("بداية الشهر", "يوم " + db.cycleStartDay(), v -> editCycle()),
                Rows.blockSmall(this));
        page.addView(row("العملة", db.currency(), v -> editCurrency()), Rows.blockSmall(this));
        page.addView(row("العملة جنب الأرقام الكبيرة",
                "1".equals(db.setting("currency_big", "0")) ? "ظاهرة" : "مخفية",
                v -> {
                    db.setSetting("currency_big",
                            "1".equals(db.setting("currency_big", "0")) ? "0" : "1");
                    rebuild();
                }), Rows.blockSmall(this));

        // ---- categories and budgets
        page.addView(section("التصنيفات والميزانيات"));
        page.addView(row("التصنيفات", "أضف وعدّل وامسح", v -> go(CategoriesActivity.class)),
                Rows.blockSmall(this));
        page.addView(row("ميزانية كل تصنيف", "حد شهري لكل تصنيف", v -> go(BudgetsActivity.class)),
                Rows.blockSmall(this));

        // ---- trash
        page.addView(section("المحذوف"));
        page.addView(row("السلة", "كل اللي حذفته خلال شهر · استرجاع",
                v -> go(TrashActivity.class)), Rows.blockSmall(this));

        // ---- reminders
        page.addView(section("التذكيرات"));
        LinearLayout daily = Ui.card(this);
        final CheckBox on = new CheckBox(this);
        on.setText("فاكرني لو مسجّلتش مصروف في اليوم");
        on.setTextSize(13);
        on.setChecked(Reminders.dailyEnabled(this));
        on.setOnCheckedChangeListener((b, checked) -> {
            db.setSetting("daily_enabled", checked ? "1" : "0");
            Reminders.scheduleDaily(this);
        });
        daily.addView(on);
        final TextView timeLabel = Ui.text(this, "الميعاد: " + two(Reminders.dailyHour(this)) + ":"
                + two(Reminders.dailyMinute(this)), 14, Ui.TEXT, false);
        timeLabel.setPadding(0, Ui.dp(this, 6), 0, 0);
        timeLabel.setOnClickListener(v -> new TimePickerDialog(this,
                (TimePicker view, int h, int m) -> {
                    db.setSetting("daily_hour", String.valueOf(h));
                    db.setSetting("daily_min", String.valueOf(m));
                    timeLabel.setText("الميعاد: " + two(h) + ":" + two(m));
                    Reminders.scheduleDaily(this);
                }, Reminders.dailyHour(this), Reminders.dailyMinute(this), true).show());
        daily.addView(timeLabel);
        page.addView(daily, Rows.blockSmall(this));

        page.addView(row("دقة التنبيهات", exactAlarmLabel(), v -> openExactAlarmSettings()),
                Rows.blockSmall(this));
        page.addView(row("تنبيه قبل ميعاد الدين", Reminders.debtLeadDays(this) + " يوم",
                v -> pickLead()), Rows.blockSmall(this));

        LinearLayout weekly = Ui.card(this);
        final CheckBox weeklyOn = new CheckBox(this);
        weeklyOn.setText("ملخص أسبوعي بالإشعارات");
        weeklyOn.setTextSize(13);
        weeklyOn.setChecked("1".equals(db.setting("weekly_enabled", "0")));
        weeklyOn.setOnCheckedChangeListener((b, checked) -> {
            db.setSetting("weekly_enabled", checked ? "1" : "0");
            Reminders.scheduleWeekly(this);
        });
        weekly.addView(weeklyOn);
        final TextView weeklyTime = Ui.text(this, "يوم " + weekdayName(Reminders.weeklyDay(this))
                + " · " + two(Reminders.weeklyHour(this)) + ":"
                + two(Reminders.weeklyMinute(this)), 14, Ui.TEXT, false);
        weeklyTime.setPadding(0, Ui.dp(this, 6), 0, 0);
        weeklyTime.setOnClickListener(v -> new TimePickerDialog(this,
                (TimePicker view, int h, int m) -> {
                    db.setSetting("weekly_hour", String.valueOf(h));
                    db.setSetting("weekly_min", String.valueOf(m));
                    weeklyTime.setText("يوم " + weekdayName(Reminders.weeklyDay(this))
                            + " · " + two(h) + ":" + two(m));
                    Reminders.scheduleWeekly(this);
                }, Reminders.weeklyHour(this), Reminders.weeklyMinute(this), true).show());
        weekly.addView(weeklyTime);
        final TextView weeklyDay = Ui.text(this, "تغيير اليوم", 12.5f, Ui.PRIMARY, true);
        weeklyDay.setPadding(0, Ui.dp(this, 8), 0, 0);
        weeklyDay.setOnClickListener(v -> new AlertDialog.Builder(this).setTitle("يوم الملخص")
                .setItems(new String[]{"السبت", "الأحد", "الاثنين", "الثلاثاء", "الأربعاء",
                        "الخميس", "الجمعة"}, (d, w) -> {
                    int[] days = {7, 1, 2, 3, 4, 5, 6};
                    db.setSetting("weekly_day", String.valueOf(days[w]));
                    Reminders.scheduleWeekly(this);
                    rebuild();
                }).show());
        weekly.addView(weeklyDay);
        page.addView(weekly, Rows.blockSmall(this));

        // ---- lock
        page.addView(section("قفل التطبيق"));
        LinearLayout lock = Ui.card(this);
        final CheckBox lockOn = new CheckBox(this);
        lockOn.setText("اطلب قفل الموبايل عند الفتح");
        lockOn.setTextSize(13);
        lockOn.setChecked(Lock.enabled(this));
        lockOn.setOnCheckedChangeListener((b, checked) -> Lock.setEnabled(this, checked));
        lock.addView(lockOn);
        final TextView grace = Ui.text(this, "مش هيسأل تاني خلال "
                + Lock.graceMinutes(this) + " دقيقة من الخروج", 12, Ui.MUTED, false);
        grace.setPadding(0, Ui.dp(this, 6), 0, 0);
        grace.setOnClickListener(v -> new AlertDialog.Builder(this).setTitle("مدة السماح")
                .setItems(new String[]{"فورًا", "دقيقة", "5 دقايق", "15 دقيقة", "ساعة"}, (d, w) -> {
                    int[] vals = {0, 1, 5, 15, 60};
                    db.setSetting("lock_grace", String.valueOf(vals[w]));
                    rebuild();
                }).show());
        lock.addView(grace);
        page.addView(lock, Rows.blockSmall(this));

        // ---- backup
        page.addView(section("النسخ الاحتياطي"));
        page.addView(Ui.softButton(this, "تصدير نسخة من كل البيانات", v -> exportNow()),
                Rows.blockSmall(this));
        page.addView(Ui.ghostButton(this, "استرجاع من ملف نسخة", v -> importNow()),
                Rows.blockSmall(this));
        page.addView(Ui.muted(this, "الملف بيطلع من شيت المشاركة زي الـ PDF، فتقدر تحفظه على "
                + "Drive أو تبعته لنفسك على واتساب. الاسترجاع بيعرض اللي في الملف الأول "
                + "ويسألك قبل ما يمسح الحالي.", 11), Rows.blockSmall(this));

        LinearLayout about = Ui.card(this);
        about.addView(Ui.muted(this, "كل البيانات على الموبايل بس، مفيش إنترنت ولا حسابات. "
                + "الإصدار 2.0", 11));
        page.addView(about, Rows.block(this));
    }

    private LinearLayout row(String title, String value, View.OnClickListener l) {
        LinearLayout box = Ui.horizontal(this);
        box.setBackground(Ui.round(Ui.CARD, 16, this));
        box.setPadding(Ui.dp(this, Ui.PAD_H), Ui.dp(this, Ui.PAD_V), Ui.dp(this, Ui.PAD_H), Ui.dp(this, Ui.PAD_V));
        box.addView(Ui.text(this, title, 14, Ui.TEXT, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        box.addView(Ui.text(this, value, 13, Ui.PRIMARY, true));
        box.setOnClickListener(l);
        return box;
    }

    /** Where the salary lands, so the accounts can be made to add up. */
    private void pickSalaryAccount() {
        final List<Db.Account> list = db.accounts(true);
        if (list.isEmpty()) {
            toast("ضيف حساب شخصي الأول");
            return;
        }
        final String[] names = new String[list.size()];
        for (int i = 0; i < list.size(); i++) names[i] = list.get(i).name;
        new android.app.AlertDialog.Builder(this)
                .setTitle("المرتب بيتحصل على")
                .setItems(names, (d, which) -> {
                    db.setSalaryAccId(list.get(which).id);
                    rebuild();
                })
                .setNegativeButton("إلغاء", null).show();
    }

    private void editSalary() {
        final EditText e = input("المرتب الشهري", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        e.setText(String.valueOf((long) db.salary()));
        LinearLayout box = Ui.vertical(this);
        box.setPadding(Ui.dp(this, 18), Ui.dp(this, 8), Ui.dp(this, 18), 0);
        box.addView(e);
        dialog().setTitle("المرتب الشهري").setView(box)
                .setPositiveButton("حفظ", (d, w) -> {
                    double v = Util.parseAmount(e.getText().toString());
                    if (Double.isNaN(v) || v < 0) v = 0;
                    db.setSetting("salary", String.valueOf(v));
                    rebuild();
                }).setNegativeButton("إلغاء", null).show();
    }

    private void editCycle() {
        final EditText e = input("يوم بداية الشهر (1-28)", InputType.TYPE_CLASS_NUMBER);
        e.setText(String.valueOf(db.cycleStartDay()));
        LinearLayout box = Ui.vertical(this);
        box.setPadding(Ui.dp(this, 18), Ui.dp(this, 8), Ui.dp(this, 18), 0);
        box.addView(e);
        box.addView(Ui.muted(this, "لو خليتها 1 تبقى الشهور الميلادية. لو خليتها يوم القبض "
                + "هحسب من يوم القبض.", 11));
        dialog().setTitle("بداية الشهر").setView(box)
                .setPositiveButton("حفظ", (d, w) -> {
                    int day = 1;
                    try {
                        day = Integer.parseInt(e.getText().toString().trim());
                    } catch (Exception ignored) {
                    }
                    if (day < 1) day = 1;
                    if (day > 28) day = 28;
                    db.setSetting("cycle_start", String.valueOf(day));
                    rebuild();
                }).setNegativeButton("إلغاء", null).show();
    }

    private void editCurrency() {
        final EditText e = input("رمز العملة", InputType.TYPE_CLASS_TEXT);
        e.setText(db.currency());
        LinearLayout box = Ui.vertical(this);
        box.setPadding(Ui.dp(this, 18), Ui.dp(this, 8), Ui.dp(this, 18), 0);
        box.addView(e);
        dialog().setTitle("العملة").setView(box)
                .setPositiveButton("حفظ", (d, w) -> {
                    String c = e.getText().toString().trim();
                    if (c.length() == 0) c = "ج.م";
                    db.setSetting("currency", c);
                    rebuild();
                }).setNegativeButton("إلغاء", null).show();
    }

    /** Whether a reminder can land on the minute, or only roughly. Says which, and offers the fix. */
    private String exactAlarmLabel() {
        if (android.os.Build.VERSION.SDK_INT < 31) return "مظبوطة على الدقيقة";
        android.app.AlarmManager am =
                (android.app.AlarmManager) getSystemService(ALARM_SERVICE);
        boolean ok = am != null && am.canScheduleExactAlarms();
        return ok ? "مظبوطة على الدقيقة" : "تقريبية · اضغط للسماح";
    }

    private void openExactAlarmSettings() {
        if (android.os.Build.VERSION.SDK_INT < 31) {
            toast("التنبيهات على النسخة دي مظبوطة على الدقيقة");
            return;
        }
        android.app.AlarmManager am =
                (android.app.AlarmManager) getSystemService(ALARM_SERVICE);
        if (am != null && am.canScheduleExactAlarms()) {
            toast("التنبيهات مظبوطة على الدقيقة");
            return;
        }
        try {
            startActivity(new android.content.Intent(
                    android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM));
        } catch (Exception e) {
            toast("مش لاقي إعدادات التنبيهات على الجهاز");
        }
    }

    private void pickLead() {
        new AlertDialog.Builder(this).setTitle("تنبيه قبل ميعاد الدين")
                .setItems(new String[]{"يوم", "يومين", "3 أيام", "أسبوع"}, (d, w) -> {
                    int[] vals = {1, 2, 3, 7};
                    db.setSetting("debt_lead", String.valueOf(vals[w]));
                    Reminders.scheduleDebts(this);
                    Reminders.scheduleCards(this);
                    rebuild();
                }).show();
    }

    // ---------------- backup ----------------
    private void exportNow() {
        try {
            String stamp = new SimpleDateFormat("yyyy-MM-dd-HHmm", Locale.US).format(new Date());
            File out = new File(ReportFileProvider.reportDir(this), "masareef-backup-" + stamp + ".db");
            db.exportTo(out);
            Uri uri = ReportFileProvider.uriFor(out.getName());
            Intent send = new Intent(Intent.ACTION_SEND);
            send.setType("application/octet-stream");
            send.putExtra(Intent.EXTRA_STREAM, uri);
            send.putExtra(Intent.EXTRA_SUBJECT, "نسخة احتياطية — مصاريفي");
            send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(send, "حفظ أو مشاركة النسخة"));
        } catch (Exception e) {
            toast("التصدير فشل: " + e.getMessage());
        }
    }

    private void importNow() {
        Intent pick = new Intent(Intent.ACTION_GET_CONTENT);
        pick.setType("*/*");
        pick.addCategory(Intent.CATEGORY_OPENABLE);
        try {
            startActivityForResult(Intent.createChooser(pick, "اختار ملف النسخة"), RC_IMPORT);
        } catch (Exception e) {
            toast("مش لاقي تطبيق يفتح الملفات");
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        if (requestCode == RC_IMPORT) {
            if (resultCode == RESULT_OK && data != null && data.getData() != null) {
                restoreFrom(data.getData());
            }
            return;
        }
        super.onActivityResult(requestCode, resultCode, data);
    }

    private void restoreFrom(Uri uri) {
        try {
            File tmp = new File(getCacheDir(), "restore.db");
            java.io.InputStream in = getContentResolver().openInputStream(uri);
            java.io.OutputStream out = new java.io.FileOutputStream(tmp);
            byte[] buf = new byte[8192];
            int n;
            while (in != null && (n = in.read(buf)) > 0) out.write(buf, 0, n);
            if (in != null) in.close();
            out.close();

            String summary = Db.describeBackup(tmp);
            if (summary == null) {
                toast("الملف ده مش نسخة من مصاريفي");
                return;
            }
            // a backup from a newer build would be opened by older code: refuse it, never half-open it
            int version = Db.backupVersion(tmp);
            if (version > Db.SCHEMA) {
                toast("النسخة دي من إصدار أحدث من التطبيق. حدّث التطبيق الأول.");
                return;
            }
            if (!Db.backupIsSound(tmp)) {
                toast("الملف تالف. مش هلمس بياناتك.");
                return;
            }
            final File file = tmp;
            dialog().setTitle("الملف بيحتوي على")
                    .setMessage(summary + "\n\nنسخة رقم " + version + " من " + Db.SCHEMA
                            + "\n\nالاسترجاع هيمسح كل البيانات الحالية ويحل محلها. متأكد؟")
                    .setPositiveButton("استرجع", (d, w) -> {
                        try {
                            db.importFrom(file);
                            Reminders.scheduleAll(this);
                            toast("تم الاسترجاع");
                            recreate();
                        } catch (Exception e) {
                            toast("الاسترجاع فشل: " + e.getMessage());
                        }
                    })
                    .setNegativeButton("إلغاء", null).show();
        } catch (Exception e) {
            toast("مش قادر أقرا الملف");
        }
    }

    private static String two(int v) {
        return v < 10 ? "0" + v : String.valueOf(v);
    }

    private static String weekdayName(int calField) {
        String[] ar = {"", "الأحد", "الاثنين", "الثلاثاء", "الأربعاء", "الخميس", "الجمعة", "السبت"};
        if (calField < 1 || calField > 7) return "الجمعة";
        return ar[calField];
    }

    @Override
    protected int litTab() {
        return 0;
    }

    private String themeLabel() {
        String mode = db.setting("theme", "system");
        if ("dark".equals(mode)) return "غامق دايماً";
        if ("light".equals(mode)) return "فاتح دايماً";
        return "زي إعداد الموبايل";
    }

    /** System, light or dark: the whole app repaints the moment he picks one. */
    private void pickTheme() {
        final String[] labels = {"زي إعداد الموبايل", "فاتح دايماً", "غامق دايماً"};
        final String[] values = {"system", "light", "dark"};
        String current = db.setting("theme", "system");
        int selected = 0;
        for (int i = 0; i < values.length; i++) if (values[i].equals(current)) selected = i;
        new AlertDialog.Builder(this)
                .setTitle("وضع التطبيق")
                .setSingleChoiceItems(labels, selected, (d, w) -> {
                    db.setSetting("theme", values[w]);
                    d.dismiss();
                    recreate();
                })
                .setNegativeButton("إلغاء", null)
                .show();
    }
}
