package com.instinct.masareef;

import android.app.Application;
import android.content.Context;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.PrintWriter;
import java.io.StringWriter;

public class App extends Application {

    private static final String CRASH = "last_crash.txt";

    @Override
    public void onCreate() {
        super.onCreate();
        catchCrashes();
        Db.get(this).backfillCardDue();
        Reminders.ensureChannels(this);
        Reminders.scheduleAll(this);
    }

    /**
     * A crash on a phone I cannot see leaves nothing behind: the app closes and that is all he
     * can report. This writes the trace to the app's own folder, and the next launch shows it on
     * screen so he can photograph it - no cable, no log viewer.
     */
    private void catchCrashes() {
        final Thread.UncaughtExceptionHandler previous =
                Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((t, e) -> {
            try {
                StringWriter sw = new StringWriter();
                e.printStackTrace(new PrintWriter(sw));
                FileOutputStream f = new FileOutputStream(new File(getFilesDir(), CRASH), false);
                f.write(sw.toString().getBytes("UTF-8"));
                f.close();
            } catch (Throwable ignored) {
                // the crash itself matters more than the note about it
            }
            if (previous != null) previous.uncaughtException(t, e);
        });
    }

    /** The last crash's trace, once: reading it clears it so it is shown a single time. */
    static String takeCrash(Context c) {
        File f = new File(c.getFilesDir(), CRASH);
        if (!f.exists()) return null;
        try {
            FileInputStream in = new FileInputStream(f);
            byte[] b = new byte[(int) Math.min(f.length(), 4000)];
            int n = in.read(b);
            in.close();
            f.delete();
            return n <= 0 ? null : new String(b, 0, n, "UTF-8");
        } catch (Throwable e) {
            f.delete();
            return null;
        }
    }
}
