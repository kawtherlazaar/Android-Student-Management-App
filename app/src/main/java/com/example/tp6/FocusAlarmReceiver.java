package com.example.tp6;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import androidx.core.content.ContextCompat;

public class FocusAlarmReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {

        Intent serviceIntent = new Intent(
                context,
                FocusAlarmService.class
        );

        if (intent != null) {
            serviceIntent.putExtra(
                    "userId",
                    intent.getStringExtra("userId")
            );

            serviceIntent.putExtra(
                    "durationMinutes",
                    intent.getIntExtra("durationMinutes", 0)
            );
        }

        ContextCompat.startForegroundService(
                context,
                serviceIntent
        );
    }
}