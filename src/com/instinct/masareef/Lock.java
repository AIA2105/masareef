package com.instinct.masareef;

import android.app.Activity;
import android.app.KeyguardManager;
import android.content.Context;
import android.content.Intent;

/**
 * App lock on top of the device credential. Framework only: KeyguardManager asks the system
 * to confirm the PIN, pattern, password or fingerprint the phone already has.
 */
public final class Lock {

    public static final int RC = 77;

    /** When this process last passed the check. Static, so it survives activity switches. */
    private static long lastUnlock;

    private Lock() {}

    public static boolean enabled(Context c) {
        return "1".equals(Db.get(c).setting("lock_enabled", "0"));
    }

    /** Minutes after leaving the app during which it does not ask again. */
    public static int graceMinutes(Context c) {
        String raw = Db.get(c).setting("lock_grace", "1");
        try {
            int v = Integer.parseInt(raw.trim());
            return Math.max(0, v);
        } catch (Exception e) {
            return 1;
        }
    }

    public static void setEnabled(Context c, boolean on) {
        Db.get(c).setSetting("lock_enabled", on ? "1" : "0");
        if (!on) stamp();
    }

    public static void stamp() {
        lastUnlock = System.currentTimeMillis();
    }

    public static boolean needsCheck(Context c) {
        if (!enabled(c)) return false;
        if (lastUnlock == 0) return true;
        long elapsed = System.currentTimeMillis() - lastUnlock;
        return elapsed > graceMinutes(c) * 60000L;
    }

    /** True when the screen may be built now; false when the credential prompt was launched. */
    public static boolean gate(Activity a) {
        if (!needsCheck(a)) {
            stamp();
            return true;
        }
        KeyguardManager km = (KeyguardManager) a.getSystemService(Context.KEYGUARD_SERVICE);
        Intent i = null;
        if (km != null) {
            i = km.createConfirmDeviceCredentialIntent("مصاريفي", "افتح بقفل الموبايل");
        }
        if (i == null) {
            stamp();
            return true;
        }
        a.startActivityForResult(i, RC);
        return false;
    }
}
