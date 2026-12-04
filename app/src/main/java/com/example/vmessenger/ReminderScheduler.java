package com.example.vmessenger;

import android.Manifest;
import android.app.AlarmManager;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.util.Log;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

public final class ReminderScheduler {
    private static final String TAG = "ReminderScheduler";
    private static final String CHANNEL_ID = "smart_reminders";
    private ReminderScheduler() {
    }

    public static void createNotificationChannel(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID,
                    "Smart Reminders",
                    NotificationManager.IMPORTANCE_HIGH
            );

            channel.setDescription(
                    "Notifications for reminders extracted from chats"
            );

            NotificationManager manager =
                    context.getSystemService(NotificationManager.class);

            if (manager != null) {
                manager.createNotificationChannel(channel);
            }
        }
    }

    public static boolean schedule(
            Context context,
            String reminderId,
            String title,
            String date
    ) {
        try {
            if (date == null || date.trim().isEmpty()
                    || "null".equalsIgnoreCase(date.trim())
                    || "Not specified".equalsIgnoreCase(date.trim())) {
                return false;
            }

            SimpleDateFormat formatter = new SimpleDateFormat(
                    "yyyy-MM-dd",
                    Locale.US
            );
            formatter.setLenient(false);

            Date parsedDate = formatter.parse(date.trim());

            if (parsedDate == null) {
                return false;
            }

            java.util.Calendar calendar =
                    java.util.Calendar.getInstance();

            calendar.setTime(parsedDate);
            calendar.set(java.util.Calendar.HOUR_OF_DAY, 9);
            calendar.set(java.util.Calendar.MINUTE, 0);
            calendar.set(java.util.Calendar.SECOND, 0);
            calendar.set(java.util.Calendar.MILLISECOND, 0);

            long triggerAt = calendar.getTimeInMillis();

            if (triggerAt <= System.currentTimeMillis()) {
                Log.d(TAG, "Reminder date is not in the future: " + date);
                return false;
            }

            createNotificationChannel(context);

            int notificationId = reminderId.hashCode()
                    & 0x7fffffff;

            Intent intent = new Intent(
                    context,
                    ReminderReceiver.class
            );

            intent.putExtra("title", title);
            intent.putExtra("reminderId", reminderId);

            PendingIntent pendingIntent = PendingIntent.getBroadcast(
                    context,
                    notificationId,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT
                            | PendingIntent.FLAG_IMMUTABLE
            );

            AlarmManager alarmManager =
                    (AlarmManager) context.getSystemService(
                            Context.ALARM_SERVICE
                    );

            if (alarmManager == null) {
                return false;
            }

            // Inexact scheduling avoids requiring exact-alarm access.
            alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAt,
                    pendingIntent
            );

            Log.d(TAG, "Reminder scheduled: " + title + " on " + date);
            return true;

        } catch (Exception e) {
            Log.e(TAG, "Could not schedule reminder", e);
            return false;
        }
    }

    public static void showNotification(
            Context context,
            String title,
            String reminderId
    ) {
        createNotificationChannel(context);

        if (Build.VERSION.SDK_INT >= 33
                && ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
        ) != PackageManager.PERMISSION_GRANTED) {
            Log.w(TAG, "Notification permission not granted");
            return;
        }

        NotificationCompat.Builder builder =
                new NotificationCompat.Builder(context, CHANNEL_ID)
                        .setSmallIcon(android.R.drawable.ic_dialog_info)
                        .setContentTitle("MemoryChat Reminder")
                        .setContentText(title)
                        .setStyle(
                                new NotificationCompat.BigTextStyle()
                                        .bigText(title)
                        )
                        .setPriority(NotificationCompat.PRIORITY_HIGH)
                        .setAutoCancel(true);

        NotificationManagerCompat.from(context).notify(
                reminderId.hashCode() & 0x7fffffff,
                builder.build()
        );
    }
}
