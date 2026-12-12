package com.instinct.masareef;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Alarms are dropped on reboot; put them back. */
public class BootReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context c, Intent i) {
        if (i == null) return;
        String a = i.getAction();
        if (Intent.ACTION_BOOT_COMPLETED.equals(a)
                || "android.intent.action.QUICKBOOT_POWERON".equals(a)
                || "android.intent.action.MY_PACKAGE_REPLACED".equals(a)) {
            Reminders.scheduleAll(c);
        }
    }
}
