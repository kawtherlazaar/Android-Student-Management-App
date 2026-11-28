
package com.example.tp6;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.media.Ringtone;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;
import android.os.IBinder;
import android.util.Log;

import androidx.core.app.NotificationCompat;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.HashMap;
import java.util.Map;

public class FocusAlarmService extends Service {

    private static final String CHANNEL_ID = "focus_alarm_channel";
    private static final int NOTIFICATION_ID = 1001;

    private Ringtone ringtone;

    @Override
    public void onCreate() {
        super.onCreate();
        createNotificationChannel();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {

        if (intent != null && "DISMISS".equals(intent.getAction())) {
            stopAlarm();
            return START_NOT_STICKY;
        }

        saveFocusSession(intent);

        Intent dismissIntent = new Intent(this, FocusAlarmService.class);
        dismissIntent.setAction("DISMISS");

        PendingIntent dismissPendingIntent = PendingIntent.getService(
                this,
                200,
                dismissIntent,
                PendingIntent.FLAG_UPDATE_CURRENT |
                        PendingIntent.FLAG_IMMUTABLE
        );

        Notification notification = new NotificationCompat.Builder(this, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_launcher_foreground)
                .setContentTitle("Focus Time Finished!")
                .setContentText("Your focus session is complete.")
                .setPriority(NotificationCompat.PRIORITY_MAX)
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setOngoing(true)
                .setAutoCancel(false)
                .addAction(0, "DISMISS", dismissPendingIntent)
                .build();

        startForeground(NOTIFICATION_ID, notification);

        playAlarm();

        return START_NOT_STICKY;
    }

    private void saveFocusSession(Intent intent) {

        if (intent == null) return;

        String userId = intent.getStringExtra("userId");
        int durationMinutes = intent.getIntExtra("durationMinutes", 0);

        if (userId == null || userId.isEmpty() || durationMinutes <= 0) {
            Log.e("FocusSession", "Missing userId or duration");
            return;
        }

        Map<String, Object> session = new HashMap<>();
        session.put("userId", userId);
        session.put("durationMinutes", durationMinutes);
        session.put("completedAt", Timestamp.now());

        FirebaseFirestore.getInstance()
                .collection("focusSessions")
                .add(session)
                .addOnSuccessListener(documentReference ->
                        Log.d("FocusSession", "Session saved successfully")
                )
                .addOnFailureListener(e ->
                        Log.e("FocusSession", "Failed to save session", e)
                );
    }

    private void createNotificationChannel() {

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {

            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID,
                    "Focus Alarm",
                    NotificationManager.IMPORTANCE_HIGH
            );

            channel.setDescription("Focus timer completion alarm");
            channel.setSound(null, null);

            NotificationManager manager =
                    getSystemService(NotificationManager.class);

            manager.createNotificationChannel(channel);
        }
    }

    private void playAlarm() {

        try {
            Uri sound = RingtoneManager.getDefaultUri(
                    RingtoneManager.TYPE_ALARM
            );

            if (sound == null) {
                sound = RingtoneManager.getDefaultUri(
                        RingtoneManager.TYPE_NOTIFICATION
                );
            }

            ringtone = RingtoneManager.getRingtone(this, sound);

            if (ringtone != null) {

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    ringtone.setLooping(true);
                }

                ringtone.play();
            }

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void stopAlarm() {

        if (ringtone != null && ringtone.isPlaying()) {
            ringtone.stop();
        }

        ringtone = null;

        NotificationManager manager =
                (NotificationManager) getSystemService(NOTIFICATION_SERVICE);

        manager.cancel(NOTIFICATION_ID);

        stopForeground(true);
        stopSelf();
    }

    @Override
    public void onDestroy() {

        if (ringtone != null && ringtone.isPlaying()) {
            ringtone.stop();
        }

        ringtone = null;

        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
