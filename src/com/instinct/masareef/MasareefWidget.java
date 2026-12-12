package com.instinct.masareef;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.widget.RemoteViews;

/** Home-screen widget: the available number, and a + that opens the add screen directly. */
public class MasareefWidget extends AppWidgetProvider {

    @Override
    public void onUpdate(Context c, AppWidgetManager manager, int[] ids) {
        for (int id : ids) {
            manager.updateAppWidget(id, views(c));
        }
    }

    public static void refresh(Context c) {
        try {
            AppWidgetManager manager = AppWidgetManager.getInstance(c);
            if (manager == null) return;
            ComponentName me = new ComponentName(c, MasareefWidget.class);
            int[] ids = manager.getAppWidgetIds(me);
            if (ids == null || ids.length == 0) return;
            for (int id : ids) manager.updateAppWidget(id, views(c));
        } catch (RuntimeException ignored) {
        }
    }

    private static RemoteViews views(Context c) {
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget);
        Db db = Db.get(c);
        v.setTextViewText(R.id.widget_label, "المتاح ليك دلوقتي");
        v.setTextViewText(R.id.widget_amount, Util.num(db.totalPersonal()) + " " + db.currency());

        Intent open = new Intent(c, MainActivity.class);
        open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        v.setOnClickPendingIntent(R.id.widget_root, pending(c, open, 7101));

        Intent add = new Intent(c, AddExpenseActivity.class);
        add.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        v.setOnClickPendingIntent(R.id.widget_plus, pending(c, add, 7102));
        return v;
    }

    private static PendingIntent pending(Context c, Intent i, int rc) {
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (android.os.Build.VERSION.SDK_INT >= 23) flags |= PendingIntent.FLAG_IMMUTABLE;
        return PendingIntent.getActivity(c, rc, i, flags);
    }
}
