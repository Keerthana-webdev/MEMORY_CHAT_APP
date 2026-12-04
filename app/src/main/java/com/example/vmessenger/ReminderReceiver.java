package com.example.vmessenger;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.util.Log;

public class ReminderReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        String title = intent.getStringExtra("title");
        String reminderId = intent.getStringExtra("reminderId");

        if (title == null || title.trim().isEmpty()) {
            title = "Your scheduled chat reminder is due.";
        }

        if (reminderId == null) {
            reminderId = title;
        }

        Log.d("ReminderReceiver", "Reminder triggered: " + title);

        ReminderScheduler.showNotification(
                context,
                title,
                reminderId
        );
    }
}
