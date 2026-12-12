package com.instinct.masareef;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class ReminderReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context c, Intent i) {
        if (i == null) return;
        String kind = i.getStringExtra(Reminders.EXTRA_KIND);
        if (Reminders.KIND_DAILY.equals(kind)) {
            Reminders.notifyDaily(c);
            // chain to tomorrow's reminder
            Reminders.scheduleDaily(c);
        } else if (Reminders.KIND_DEBT.equals(kind)) {
            Reminders.notifyDebt(c, i.getLongExtra(Reminders.EXTRA_ID, 0));
        } else if (Reminders.KIND_CARD.equals(kind)) {
            Reminders.notifyCard(c, i.getLongExtra(Reminders.EXTRA_ID, 0));
        } else if (Reminders.KIND_WEEKLY.equals(kind)) {
            Reminders.notifyWeekly(c);
        }
    }
}
