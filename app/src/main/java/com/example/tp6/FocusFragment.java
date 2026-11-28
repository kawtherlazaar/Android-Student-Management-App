
package com.example.tp6;

import android.Manifest;
import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.provider.Settings;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.Locale;

public class FocusFragment extends Fragment {

    private static final int NOTIFICATION_PERMISSION_CODE = 101;

    private TextView tvTimer;
    private TextView tvTimerStatus;
    private TextView tvCompletedSessions;

    private EditText etFocusDuration;

    private Button btnSetDuration;
    private Button btnStart;
    private Button btnPause;
    private Button btnReset;

    private CountDownTimer countDownTimer;
    private ListenerRegistration sessionsListener;

    private long timeLeft = 25 * 60 * 1000L;
    private long selectedDuration = 25 * 60 * 1000L;

    private boolean isRunning = false;

    public FocusFragment() {
    }

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {

        View view = inflater.inflate(
                R.layout.fragment_focus,
                container,
                false
        );

        tvTimer = view.findViewById(R.id.tvTimer);
        tvTimerStatus = view.findViewById(R.id.tvTimerStatus);
        tvCompletedSessions = view.findViewById(R.id.tvCompletedSessions);

        etFocusDuration = view.findViewById(R.id.etFocusDuration);

        btnSetDuration = view.findViewById(R.id.btnSetDuration);
        btnStart = view.findViewById(R.id.btnStart);
        btnPause = view.findViewById(R.id.btnPause);
        btnReset = view.findViewById(R.id.btnReset);

        etFocusDuration.setText("25");

        updateTimer();
        loadCompletedSessions();

        btnSetDuration.setOnClickListener(v -> setDuration());
        btnStart.setOnClickListener(v -> startTimer());
        btnPause.setOnClickListener(v -> pauseTimer());
        btnReset.setOnClickListener(v -> resetTimer());

        updateButtons();

        return view;
    }

    private void loadCompletedSessions() {

        if (FirebaseAuth.getInstance().getCurrentUser() == null) return;

        String userId = FirebaseAuth.getInstance().getCurrentUser().getUid();

        sessionsListener = FirebaseFirestore.getInstance()
                .collection("focusSessions")
                .whereEqualTo("userId", userId)
                .addSnapshotListener((snapshots, error) -> {

                    if (error != null || snapshots == null || tvCompletedSessions == null) {
                        return;
                    }

                    tvCompletedSessions.setText(
                            "Completed sessions: " + snapshots.size()
                    );
                });
    }

    private void setDuration() {

        if (isRunning) {
            tvTimerStatus.setText("Pause the timer before changing duration");
            return;
        }

        String value = etFocusDuration.getText().toString().trim();

        if (value.isEmpty()) {
            etFocusDuration.setError("Enter duration");
            return;
        }

        int minutes;

        try {
            minutes = Integer.parseInt(value);
        } catch (NumberFormatException e) {
            etFocusDuration.setError("Invalid duration");
            return;
        }

        if (minutes < 1 || minutes > 999) {
            etFocusDuration.setError("Enter between 1 and 999 minutes");
            return;
        }

        cancelScheduledAlarm();

        selectedDuration = minutes * 60 * 1000L;
        timeLeft = selectedDuration;

        updateTimer();
        tvTimerStatus.setText("Duration set to " + minutes + " minutes");
        updateButtons();
    }

    private void startTimer() {

        if (isRunning || timeLeft <= 0) return;

        if (Build.VERSION.SDK_INT >= 33 &&
                ContextCompat.checkSelfPermission(
                        requireContext(),
                        Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED) {

            requestPermissions(
                    new String[]{Manifest.permission.POST_NOTIFICATIONS},
                    NOTIFICATION_PERMISSION_CODE
            );

            tvTimerStatus.setText("Allow notifications, then press Start again");
            return;
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {

            AlarmManager manager =
                    (AlarmManager) requireContext().getSystemService(
                            Context.ALARM_SERVICE
                    );

            if (!manager.canScheduleExactAlarms()) {

                Intent settingsIntent = new Intent(
                        Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                        Uri.parse("package:" + requireContext().getPackageName())
                );

                startActivity(settingsIntent);

                tvTimerStatus.setText(
                        "Allow alarms and reminders, then press Start again"
                );

                return;
            }
        }

        scheduleAlarm();

        isRunning = true;
        tvTimerStatus.setText("Stay focused. You've got this!");

        countDownTimer = new CountDownTimer(timeLeft, 1000) {

            @Override
            public void onTick(long millisUntilFinished) {
                timeLeft = millisUntilFinished;
                updateTimer();
            }

            @Override
            public void onFinish() {

                timeLeft = 0;
                isRunning = false;

                tvTimerStatus.setText("Focus session completed!");

                updateTimer();
                updateButtons();
            }
        }.start();

        updateButtons();
    }

    private void scheduleAlarm() {

        String userId = FirebaseAuth.getInstance()
                .getCurrentUser()
                .getUid();

        int durationMinutes = (int) (selectedDuration / 60000);

        AlarmManager manager = (AlarmManager)
                requireContext().getSystemService(Context.ALARM_SERVICE);

        Intent intent = new Intent(
                requireContext(),
                FocusAlarmReceiver.class
        );

        intent.putExtra("userId", userId);
        intent.putExtra("durationMinutes", durationMinutes);

        PendingIntent pendingIntent = PendingIntent.getBroadcast(
                requireContext(),
                300,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT |
                        PendingIntent.FLAG_IMMUTABLE
        );

        long alarmTime = System.currentTimeMillis() + timeLeft;

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            manager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    alarmTime,
                    pendingIntent
            );
        } else {
            manager.setExact(
                    AlarmManager.RTC_WAKEUP,
                    alarmTime,
                    pendingIntent
            );
        }
    }

    private void cancelScheduledAlarm() {

        if (getContext() == null) return;

        AlarmManager manager = (AlarmManager)
                requireContext().getSystemService(Context.ALARM_SERVICE);

        Intent intent = new Intent(
                requireContext(),
                FocusAlarmReceiver.class
        );

        PendingIntent pendingIntent = PendingIntent.getBroadcast(
                requireContext(),
                300,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT |
                        PendingIntent.FLAG_IMMUTABLE
        );

        manager.cancel(pendingIntent);
        pendingIntent.cancel();
    }

    private void pauseTimer() {

        if (countDownTimer != null) {
            countDownTimer.cancel();
            countDownTimer = null;
        }

        cancelScheduledAlarm();

        isRunning = false;
        tvTimerStatus.setText("Timer paused");
        updateButtons();
    }

    private void resetTimer() {

        if (countDownTimer != null) {
            countDownTimer.cancel();
            countDownTimer = null;
        }

        cancelScheduledAlarm();

        isRunning = false;
        timeLeft = selectedDuration;

        tvTimerStatus.setText("Timer reset");
        updateTimer();
        updateButtons();
    }

    private void updateTimer() {

        int minutes = (int) (timeLeft / 1000) / 60;
        int seconds = (int) (timeLeft / 1000) % 60;

        tvTimer.setText(
                String.format(Locale.getDefault(), "%02d:%02d", minutes, seconds)
        );
    }

    private void updateButtons() {

        if (btnStart == null) return;

        btnStart.setEnabled(!isRunning && timeLeft > 0);
        btnPause.setEnabled(isRunning);

        btnStart.setAlpha(isRunning || timeLeft <= 0 ? 0.5f : 1f);
        btnPause.setAlpha(isRunning ? 1f : 0.5f);
    }

    @Override
    public void onDestroyView() {

        if (countDownTimer != null) {
            countDownTimer.cancel();
            countDownTimer = null;
        }

        if (sessionsListener != null) {
            sessionsListener.remove();
            sessionsListener = null;
        }

        super.onDestroyView();
    }
}
