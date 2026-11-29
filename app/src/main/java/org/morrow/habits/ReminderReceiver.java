package org.morrow.habits;

import android.Manifest;
import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;

import java.time.LocalDateTime;
import java.time.ZoneId;

public final class ReminderReceiver extends BroadcastReceiver {
    static final String ACTION = "org.morrow.habits.DAILY_REMINDER";
    private static final String CHANNEL = "daily_check_in";

    static SharedPreferences preferences(Context context) {
        return context.getSharedPreferences("reminder", Context.MODE_PRIVATE);
    }

    static boolean allowed(Context context) {
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        NotificationChannel channel = manager.getNotificationChannel(CHANNEL);
        return manager.areNotificationsEnabled()
                && (channel == null || channel.getImportance() != NotificationManager.IMPORTANCE_NONE)
                && (Build.VERSION.SDK_INT < 33 || context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                == PackageManager.PERMISSION_GRANTED);
    }

    static void schedule(Context context) {
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        manager.createNotificationChannel(new NotificationChannel(
                CHANNEL, "Daily check-in", NotificationManager.IMPORTANCE_DEFAULT));
        PendingIntent alarm = PendingIntent.getBroadcast(context, 1,
                new Intent(context, ReminderReceiver.class).setAction(ACTION),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        AlarmManager alarms = context.getSystemService(AlarmManager.class);
        alarms.cancel(alarm);
        SharedPreferences p = preferences(context);
        try (HabitStore store = new HabitStore(context)) {
            if (!store.profile().completed) return;
        }
        if (!p.getBoolean("enabled", true) || !allowed(context)) {
            return;
        }
        long next = Tracking.nextReminder(LocalDateTime.now(), p.getInt("hour", 21),
                p.getInt("minute", 0)).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
        alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next, alarm);
    }

    @Override public void onReceive(Context context, Intent intent) {
        if (ACTION.equals(intent.getAction())
                && preferences(context).getBoolean("enabled", true) && allowed(context)) {
            PendingIntent open = PendingIntent.getActivity(context, 2,
                    new Intent(context, MainActivity.class),
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            Notification notification = new Notification.Builder(context, CHANNEL)
                    .setSmallIcon(android.R.drawable.ic_popup_reminder)
                    .setContentTitle("A little progress, every day.")
                    .setContentText("Open MORROW to record today's habits.")
                    .setContentIntent(open).setAutoCancel(true).build();
            context.getSystemService(NotificationManager.class).notify(7, notification);
        }
        schedule(context);
    }
}
