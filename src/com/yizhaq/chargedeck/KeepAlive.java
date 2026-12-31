package com.yizhaq.chargedeck;

import android.app.*;
import android.content.*;
import android.os.*;

/** Foreground service: keeps the app running while a channel is charging and the screen is off. */
public class KeepAlive extends Service {
    static String state = "never started";
    @Override public IBinder onBind(Intent i) { return null; }

    @Override public int onStartCommand(Intent i, int f, int id) {
        if (i == null) { stopSelf(); return START_NOT_STICKY; }
        try { startForeground(1, build(this, "run", i.getStringExtra("title"), i.getStringExtra("text"), true)); state = "ok"; } catch (Exception e) { state = String.valueOf(e); stopSelf(); }
        return START_NOT_STICKY;
    }
    @Override public void onTaskRemoved(Intent i) { stopSelf(); }

    static void alert(Context c, int id, String text) {
        try { ((NotificationManager) c.getSystemService(NOTIFICATION_SERVICE)).notify(id, build(c, "alert", "ChargeDeck", text, false)); } catch (Exception e) { }
    }

    static Notification build(Context c, String ch, String title, String text, boolean ongoing) {
        Notification.Builder b = new Notification.Builder(c);
        if (Build.VERSION.SDK_INT >= 26) try { // API 26 classes are not in the API 23 platform we compile against
            Class<?> k = Class.forName("android.app.NotificationChannel");
            Object o = k.getConstructor(String.class, CharSequence.class, int.class).newInstance(ch, ongoing ? "Charging status" : "Finished and errors", ongoing ? 2 : 4);
            NotificationManager.class.getMethod("createNotificationChannel", k).invoke(c.getSystemService(NOTIFICATION_SERVICE), o);
            Notification.Builder.class.getMethod("setChannelId", String.class).invoke(b, ch);
        } catch (Exception e) { }
        Intent open = new Intent(c, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        b.setSmallIcon(R.drawable.stat).setContentTitle(title).setContentText(text).setOngoing(ongoing).setAutoCancel(!ongoing)
            .setOnlyAlertOnce(ongoing).setContentIntent(PendingIntent.getActivity(c, 0, open, PendingIntent.FLAG_IMMUTABLE));
        if (!ongoing) b.setDefaults(Notification.DEFAULT_ALL).setPriority(Notification.PRIORITY_HIGH);
        return b.build();
    }
}
