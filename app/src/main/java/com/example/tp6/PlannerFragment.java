
package com.example.tp6;

import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.GridLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class PlannerFragment extends Fragment {

    private TextView tvPlannerDate;
    private TextView tvPlannerEmpty;
    private TextView tvCalendarMonth;

    private Button btnPreviousMonth;
    private Button btnNextMonth;
    private Button btnAddExam;

    private GridLayout calendarGrid;
    private LinearLayout plannerActivitiesContainer;

    private Calendar selectedDate;
    private Calendar displayedMonth;

    private FirebaseFirestore db;
    private FirebaseAuth auth;

    private ListenerRegistration tasksListener;
    private ListenerRegistration examsListener;
    private ListenerRegistration sessionsListener;

    private List<DocumentSnapshot> tasks = new ArrayList<>();
    private List<DocumentSnapshot> exams = new ArrayList<>();
    private List<DocumentSnapshot> sessions = new ArrayList<>();

    private final int oceanBlue = Color.rgb(36, 74, 104);
    private final int softText = Color.rgb(123, 141, 157);

    private final int taskGreen = Color.rgb(131, 169, 139);
    private final int examRed = Color.rgb(214, 107, 107);
    private final int sessionBlue = Color.rgb(111, 168, 220);

    private final int lightBlue = Color.rgb(234, 244, 255);

    public PlannerFragment() {
    }

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {

        View view = inflater.inflate(
                R.layout.fragment_planner,
                container,
                false
        );

        tvPlannerDate = view.findViewById(R.id.tvPlannerDate);
        tvPlannerEmpty = view.findViewById(R.id.tvPlannerEmpty);
        tvCalendarMonth = view.findViewById(R.id.tvCalendarMonth);

        btnPreviousMonth = view.findViewById(R.id.btnPreviousMonth);
        btnNextMonth = view.findViewById(R.id.btnNextMonth);
        btnAddExam = view.findViewById(R.id.btnAddExam);

        calendarGrid = view.findViewById(R.id.calendarGrid);

        plannerActivitiesContainer =
                view.findViewById(R.id.plannerActivitiesContainer);

        db = FirebaseFirestore.getInstance();
        auth = FirebaseAuth.getInstance();

        selectedDate = Calendar.getInstance();

        displayedMonth = Calendar.getInstance();
        displayedMonth.set(Calendar.DAY_OF_MONTH, 1);

        updateSelectedDate();
        renderCalendar();

        btnPreviousMonth.setOnClickListener(v -> {
            displayedMonth.add(Calendar.MONTH, -1);
            renderCalendar();
        });

        btnNextMonth.setOnClickListener(v -> {
            displayedMonth.add(Calendar.MONTH, 1);
            renderCalendar();
        });

        btnAddExam.setOnClickListener(v -> showAddMenu());

        listenToTasks();
        listenToExams();
        listenToSessions();

        return view;
    }

    private int dp(int value) {
        return (int) (value * getResources()
                .getDisplayMetrics().density);
    }

    private String formatDate(Calendar calendar) {
        return new SimpleDateFormat(
                "dd/MM/yyyy",
                Locale.getDefault()
        ).format(calendar.getTime());
    }

    private Calendar parseDate(String date) {

        Calendar calendar = Calendar.getInstance();

        try {
            SimpleDateFormat format = new SimpleDateFormat(
                    "dd/MM/yyyy",
                    Locale.getDefault()
            );

            format.setLenient(false);
            calendar.setTime(format.parse(date));

        } catch (Exception e) {
            calendar = Calendar.getInstance();
        }

        return calendar;
    }

    private void updateSelectedDate() {

        SimpleDateFormat format = new SimpleDateFormat(
                "EEEE, dd MMMM yyyy",
                Locale.ENGLISH
        );

        tvPlannerDate.setText(format.format(selectedDate.getTime()));
    }

    private void showAddMenu() {

        String[] options = {
                "Add Exam",
                "Add Study Session"
        };

        new AlertDialog.Builder(requireContext())
                .setTitle("Add Activity")
                .setItems(options, (dialog, which) -> {

                    if (which == 0) {
                        openExamDialog(null, null, null, null);

                    } else {
                        openSessionDialog(
                                null, null, null, null, null, null
                        );
                    }
                })
                .show();
    }

    private void renderCalendar() {

        if (calendarGrid == null) return;

        calendarGrid.removeAllViews();

        SimpleDateFormat monthFormat = new SimpleDateFormat(
                "MMMM yyyy",
                Locale.ENGLISH
        );

        tvCalendarMonth.setText(
                monthFormat.format(displayedMonth.getTime())
        );

        String[] weekdays = {
                "Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"
        };

        for (int i = 0; i < 7; i++) {

            TextView dayName = new TextView(requireContext());

            dayName.setText(weekdays[i]);
            dayName.setTextColor(softText);
            dayName.setTextSize(12);
            dayName.setTypeface(null, Typeface.BOLD);
            dayName.setGravity(Gravity.CENTER);

            GridLayout.LayoutParams params =
                    new GridLayout.LayoutParams();

            params.width = 0;
            params.height = dp(35);
            params.columnSpec = GridLayout.spec(i, 1f);

            calendarGrid.addView(dayName, params);
        }

        Calendar firstDay = (Calendar) displayedMonth.clone();

        int daysInMonth = displayedMonth.getActualMaximum(
                Calendar.DAY_OF_MONTH
        );

        int firstDayOffset =
                (firstDay.get(Calendar.DAY_OF_WEEK) + 5) % 7;

        for (int i = 0; i < firstDayOffset; i++) {
            addCalendarCell("", null);
        }

        for (int day = 1; day <= daysInMonth; day++) {

            Calendar date = (Calendar) displayedMonth.clone();
            date.set(Calendar.DAY_OF_MONTH, day);

            String dateString = formatDate(date);

            boolean hasExam = hasExamOnDate(dateString);
            boolean hasSession = hasSessionOnDate(dateString);
            boolean hasTask = hasTaskOnDate(dateString);

            boolean isSelected =
                    selectedDate.get(Calendar.YEAR) ==
                            date.get(Calendar.YEAR)
                            && selectedDate.get(Calendar.MONTH) ==
                            date.get(Calendar.MONTH)
                            && selectedDate.get(Calendar.DAY_OF_MONTH) ==
                            date.get(Calendar.DAY_OF_MONTH);

            addCalendarCell(
                    String.valueOf(day),
                    date,
                    hasExam,
                    hasSession,
                    hasTask,
                    isSelected
            );
        }
    }

    private void addCalendarCell(String value, Calendar date) {

        addCalendarCell(
                value, date, false, false, false, false
        );
    }

    private void addCalendarCell(
            String value,
            Calendar date,
            boolean hasExam,
            boolean hasSession,
            boolean hasTask,
            boolean isSelected) {

        TextView dayView = new TextView(requireContext());

        dayView.setText(value);
        dayView.setGravity(Gravity.CENTER);
        dayView.setTextSize(13);

        GridLayout.LayoutParams params =
                new GridLayout.LayoutParams();

        params.width = 0;
        params.height = dp(43);

        params.columnSpec = GridLayout.spec(
                calendarGrid.getChildCount() % 7,
                1f
        );

        params.setMargins(dp(2), dp(2), dp(2), dp(2));

        if (!value.isEmpty()) {

            GradientDrawable background = new GradientDrawable();
            background.setCornerRadius(dp(10));

            if (hasExam) {
                background.setColor(examRed);
                dayView.setTextColor(Color.WHITE);
                dayView.setTypeface(null, Typeface.BOLD);

            } else if (hasSession) {
                background.setColor(sessionBlue);
                dayView.setTextColor(Color.WHITE);
                dayView.setTypeface(null, Typeface.BOLD);

            } else if (hasTask) {
                background.setColor(taskGreen);
                dayView.setTextColor(Color.WHITE);
                dayView.setTypeface(null, Typeface.BOLD);

            } else if (isSelected) {
                background.setColor(oceanBlue);
                dayView.setTextColor(Color.WHITE);
                dayView.setTypeface(null, Typeface.BOLD);

            } else {
                background.setColor(lightBlue);
                dayView.setTextColor(oceanBlue);
            }

            dayView.setBackground(background);

            dayView.setOnClickListener(v -> {

                selectedDate = (Calendar) date.clone();

                updateSelectedDate();
                renderCalendar();
                displayDailyActivities();
            });
        }

        calendarGrid.addView(dayView, params);
    }

    private boolean hasExamOnDate(String date) {

        for (DocumentSnapshot exam : exams) {

            if (date.equals(exam.getString("examDate"))) {
                return true;
            }
        }

        return false;
    }

    private boolean hasSessionOnDate(String date) {

        for (DocumentSnapshot session : sessions) {

            if (date.equals(session.getString("sessionDate"))) {
                return true;
            }
        }

        return false;
    }

    private boolean hasTaskOnDate(String date) {

        for (DocumentSnapshot task : tasks) {

            if (date.equals(task.getString("dueDate"))) {
                return true;
            }
        }

        return false;
    }

    private void listenToTasks() {

        if (auth.getCurrentUser() == null) return;

        String userId = auth.getCurrentUser().getUid();

        tasksListener = db.collection("tasks")
                .whereEqualTo("userId", userId)
                .addSnapshotListener((snapshot, error) -> {

                    if (!isAdded()) return;
                    if (error != null) return;

                    if (snapshot != null) {
                        tasks.clear();
                        tasks.addAll(snapshot.getDocuments());

                        renderCalendar();
                        displayDailyActivities();
                    }
                });
    }

    private void listenToExams() {

        if (auth.getCurrentUser() == null) return;

        String userId = auth.getCurrentUser().getUid();

        examsListener = db.collection("exams")
                .whereEqualTo("userId", userId)
                .addSnapshotListener((snapshot, error) -> {

                    if (!isAdded()) return;
                    if (error != null) return;

                    if (snapshot != null) {

                        exams.clear();
                        exams.addAll(snapshot.getDocuments());

                        renderCalendar();
                        displayDailyActivities();
                    }
                });
    }

    private void listenToSessions() {

        if (auth.getCurrentUser() == null) return;

        String userId = auth.getCurrentUser().getUid();

        sessionsListener = db.collection("studySessions")
                .whereEqualTo("userId", userId)
                .addSnapshotListener((snapshot, error) -> {

                    if (!isAdded()) return;
                    if (error != null) return;

                    if (snapshot != null) {

                        sessions.clear();
                        sessions.addAll(snapshot.getDocuments());

                        renderCalendar();
                        displayDailyActivities();
                    }
                });
    }

    private void displayDailyActivities() {

        if (plannerActivitiesContainer == null) return;
        if (auth.getCurrentUser() == null) return;

        String selectedDateString = formatDate(selectedDate);

        plannerActivitiesContainer.removeAllViews();

        int count = 0;

        for (DocumentSnapshot task : tasks) {

            String dueDate = task.getString("dueDate");

            if (!selectedDateString.equals(dueDate)) {
                continue;
            }

            count++;

            addTaskCard(
                    task.getString("title"),
                    task.getString("subject"),
                    task.getString("priority"),
                    Boolean.TRUE.equals(task.getBoolean("completed"))
            );
        }

        for (DocumentSnapshot exam : exams) {

            String examDate = exam.getString("examDate");

            if (!selectedDateString.equals(examDate)) {
                continue;
            }

            count++;

            addExamCard(
                    exam.getId(),
                    exam.getString("title"),
                    exam.getString("subject"),
                    examDate
            );
        }

        for (DocumentSnapshot session : sessions) {

            String sessionDate = session.getString("sessionDate");

            if (!selectedDateString.equals(sessionDate)) {
                continue;
            }

            count++;

            addSessionCard(
                    session.getId(),
                    session.getString("title"),
                    session.getString("subject"),
                    sessionDate,
                    session.getString("startTime"),
                    session.getString("duration")
            );
        }

        if (count == 0) {

            tvPlannerEmpty.setText(
                    "No activities scheduled for this date."
            );

            tvPlannerEmpty.setVisibility(View.VISIBLE);

        } else {
            tvPlannerEmpty.setVisibility(View.GONE);
        }
    }

    private LinearLayout createCard(int color) {

        LinearLayout card = new LinearLayout(requireContext());

        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(16), dp(14), dp(16), dp(14));

        GradientDrawable background = new GradientDrawable();
        background.setColor(Color.WHITE);
        background.setCornerRadius(dp(12));
        background.setStroke(dp(2), color);

        card.setBackground(background);
        card.setElevation(dp(2));

        LinearLayout.LayoutParams params =
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                );

        params.setMargins(0, 0, 0, dp(12));

        card.setLayoutParams(params);

        return card;
    }

    private TextView createText(
            String value,
            int size,
            int color,
            boolean bold) {

        TextView text = new TextView(requireContext());

        text.setText(value == null ? "" : value);
        text.setTextSize(size);
        text.setTextColor(color);
        text.setPadding(0, dp(5), 0, dp(5));

        if (bold) {
            text.setTypeface(null, Typeface.BOLD);
        }

        return text;
    }

    private Button createActionButton(String label, int color) {

        Button button = new Button(requireContext());

        button.setText(label);
        button.setAllCaps(false);
        button.setTextColor(Color.WHITE);
        button.setBackgroundTintList(
                android.content.res.ColorStateList.valueOf(color)
        );

        return button;
    }

    private void addTaskCard(
            String title,
            String subject,
            String priority,
            boolean completed) {

        LinearLayout card = createCard(taskGreen);

        card.addView(createText(
                title,
                16,
                taskGreen,
                true
        ));

        card.addView(createText(
                "Subject: " + subject,
                13,
                softText,
                false
        ));

        card.addView(createText(
                "Priority: " + priority,
                13,
                softText,
                false
        ));

        card.addView(createText(
                completed ? "Completed" : "Pending",
                13,
                completed ? taskGreen : oceanBlue,
                true
        ));

        plannerActivitiesContainer.addView(card);
    }

    private void addExamCard(
            String examId,
            String title,
            String subject,
            String examDate) {

        LinearLayout card = createCard(examRed);

        card.addView(createText(
                title, 16, examRed, true
        ));

        card.addView(createText(
                "Subject: " + subject, 13, softText, false
        ));

        card.addView(createText(
                "Date: " + examDate, 13, softText, false
        ));

        card.addView(createText(
                "EXAM", 12, examRed, true
        ));

        Button editButton = createActionButton(
                "Edit Exam", oceanBlue
        );

        editButton.setOnClickListener(v ->
                openExamDialog(examId, title, subject, examDate)
        );

        card.addView(editButton);

        Button deleteButton = createActionButton(
                "Delete Exam", examRed
        );

        deleteButton.setOnClickListener(v -> {

            new AlertDialog.Builder(requireContext())
                    .setTitle("Delete Exam")
                    .setMessage("Are you sure you want to delete this exam?")
                    .setNegativeButton("Cancel", null)
                    .setPositiveButton("Delete", (dialog, which) -> {

                        db.collection("exams")
                                .document(examId)
                                .delete();
                    })
                    .show();
        });

        card.addView(deleteButton);

        plannerActivitiesContainer.addView(card);
    }

    private void addSessionCard(
            String sessionId,
            String title,
            String subject,
            String sessionDate,
            String startTime,
            String duration) {

        LinearLayout card = createCard(sessionBlue);

        card.addView(createText(
                title, 16, sessionBlue, true
        ));

        card.addView(createText(
                "Subject: " + subject, 13, softText, false
        ));

        card.addView(createText(
                "Date: " + sessionDate, 13, softText, false
        ));

        card.addView(createText(
                "Start time: " + startTime, 13, softText, false
        ));

        card.addView(createText(
                "Duration: " + duration, 13, softText, false
        ));

        card.addView(createText(
                "STUDY SESSION", 12, sessionBlue, true
        ));

        Button editButton = createActionButton(
                "Edit Session", oceanBlue
        );

        editButton.setOnClickListener(v ->
                openSessionDialog(
                        sessionId,
                        title,
                        subject,
                        sessionDate,
                        startTime,
                        duration
                )
        );

        card.addView(editButton);

        Button deleteButton = createActionButton(
                "Delete Session", examRed
        );

        deleteButton.setOnClickListener(v -> {

            new AlertDialog.Builder(requireContext())
                    .setTitle("Delete Study Session")
                    .setMessage("Are you sure you want to delete this session?")
                    .setNegativeButton("Cancel", null)
                    .setPositiveButton("Delete", (dialog, which) -> {

                        db.collection("studySessions")
                                .document(sessionId)
                                .delete();
                    })
                    .show();
        });

        card.addView(deleteButton);

        plannerActivitiesContainer.addView(card);
    }

    private void openExamDialog(
            String examId,
            String existingTitle,
            String existingSubject,
            String existingDate) {

        boolean isEditing = examId != null;

        LinearLayout layout = new LinearLayout(requireContext());
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(dp(20), dp(10), dp(20), 0);

        EditText etTitle = new EditText(requireContext());
        etTitle.setHint("Exam title");

        EditText etSubject = new EditText(requireContext());
        etSubject.setHint("Subject");

        if (isEditing) {
            etTitle.setText(existingTitle);
            etSubject.setText(existingSubject);
        }

        Button btnDate = new Button(requireContext());
        btnDate.setAllCaps(false);

        Calendar examDate = isEditing
                ? parseDate(existingDate)
                : (Calendar) selectedDate.clone();

        btnDate.setText("Exam date: " + formatDate(examDate));

        btnDate.setOnClickListener(v -> {

            DatePickerDialog picker = new DatePickerDialog(
                    requireContext(),
                    (datePicker, year, month, day) -> {

                        examDate.set(year, month, day);

                        btnDate.setText(
                                "Exam date: " + formatDate(examDate)
                        );
                    },
                    examDate.get(Calendar.YEAR),
                    examDate.get(Calendar.MONTH),
                    examDate.get(Calendar.DAY_OF_MONTH)
            );

            picker.show();
        });

        layout.addView(etTitle);
        layout.addView(etSubject);
        layout.addView(btnDate);

        AlertDialog dialog = new AlertDialog.Builder(requireContext())
                .setTitle(isEditing ? "Edit Exam" : "Add New Exam")
                .setView(layout)
                .setNegativeButton("Cancel", null)
                .setPositiveButton(isEditing ? "Update" : "Save", null)
                .create();

        dialog.setOnShowListener(d -> {

            dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                    .setOnClickListener(v -> {

                        String title = etTitle.getText()
                                .toString().trim();

                        String subject = etSubject.getText()
                                .toString().trim();

                        if (title.isEmpty()) {
                            etTitle.setError("Enter exam title");
                            return;
                        }

                        if (subject.isEmpty()) {
                            etSubject.setError("Enter subject");
                            return;
                        }

                        saveExam(
                                examId,
                                title,
                                subject,
                                examDate
                        );

                        dialog.dismiss();
                    });
        });

        dialog.show();
    }

    private void saveExam(
            String examId,
            String title,
            String subject,
            Calendar examDate) {

        if (auth.getCurrentUser() == null) return;

        Map<String, Object> exam = new HashMap<>();

        exam.put("userId", auth.getCurrentUser().getUid());
        exam.put("title", title);
        exam.put("subject", subject);
        exam.put("examDate", formatDate(examDate));

        if (examId == null) {

            exam.put("createdAt", FieldValue.serverTimestamp());

            db.collection("exams")
                    .add(exam)
                    .addOnSuccessListener(documentReference ->
                            selectDate(examDate)
                    );

        } else {

            db.collection("exams")
                    .document(examId)
                    .update(
                            "title", title,
                            "subject", subject,
                            "examDate", formatDate(examDate)
                    )
                    .addOnSuccessListener(unused ->
                            selectDate(examDate)
                    );
        }
    }

    private void openSessionDialog(
            String sessionId,
            String existingTitle,
            String existingSubject,
            String existingDate,
            String existingTime,
            String existingDuration) {

        boolean isEditing = sessionId != null;

        LinearLayout layout = new LinearLayout(requireContext());
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(dp(20), dp(10), dp(20), 0);

        EditText etTitle = new EditText(requireContext());
        etTitle.setHint("Session title");

        EditText etSubject = new EditText(requireContext());
        etSubject.setHint("Subject");

        EditText etDuration = new EditText(requireContext());
        etDuration.setHint("Duration in minutes");
        etDuration.setInputType(
                android.text.InputType.TYPE_CLASS_NUMBER
        );

        if (isEditing) {
            etTitle.setText(existingTitle);
            etSubject.setText(existingSubject);
            etDuration.setText(existingDuration);
        }

        Calendar sessionDate = isEditing
                ? parseDate(existingDate)
                : (Calendar) selectedDate.clone();

        final String[] startTime = {
                isEditing && existingTime != null
                        ? existingTime : "09:00"
        };

        Button btnDate = new Button(requireContext());
        btnDate.setAllCaps(false);
        btnDate.setText("Date: " + formatDate(sessionDate));

        btnDate.setOnClickListener(v -> {

            DatePickerDialog picker = new DatePickerDialog(
                    requireContext(),
                    (datePicker, year, month, day) -> {

                        sessionDate.set(year, month, day);

                        btnDate.setText(
                                "Date: " + formatDate(sessionDate)
                        );
                    },
                    sessionDate.get(Calendar.YEAR),
                    sessionDate.get(Calendar.MONTH),
                    sessionDate.get(Calendar.DAY_OF_MONTH)
            );

            picker.show();
        });

        Button btnTime = new Button(requireContext());
        btnTime.setAllCaps(false);
        btnTime.setText("Start time: " + startTime[0]);

        btnTime.setOnClickListener(v -> {

            String[] parts = startTime[0].split(":");

            int hour = Integer.parseInt(parts[0]);
            int minute = Integer.parseInt(parts[1]);

            TimePickerDialog picker = new TimePickerDialog(
                    requireContext(),
                    (timePicker, selectedHour, selectedMinute) -> {

                        startTime[0] = String.format(
                                Locale.getDefault(),
                                "%02d:%02d",
                                selectedHour,
                                selectedMinute
                        );

                        btnTime.setText(
                                "Start time: " + startTime[0]
                        );
                    },
                    hour,
                    minute,
                    true
            );

            picker.show();
        });

        layout.addView(etTitle);
        layout.addView(etSubject);
        layout.addView(btnDate);
        layout.addView(btnTime);
        layout.addView(etDuration);

        AlertDialog dialog = new AlertDialog.Builder(requireContext())
                .setTitle(isEditing
                        ? "Edit Study Session"
                        : "Add Study Session")
                .setView(layout)
                .setNegativeButton("Cancel", null)
                .setPositiveButton(isEditing ? "Update" : "Save", null)
                .create();

        dialog.setOnShowListener(d -> {

            dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                    .setOnClickListener(v -> {

                        String title = etTitle.getText()
                                .toString().trim();

                        String subject = etSubject.getText()
                                .toString().trim();

                        String duration = etDuration.getText()
                                .toString().trim();

                        if (title.isEmpty()) {
                            etTitle.setError("Enter session title");
                            return;
                        }

                        if (subject.isEmpty()) {
                            etSubject.setError("Enter subject");
                            return;
                        }

                        if (duration.isEmpty()) {
                            etDuration.setError("Enter duration");
                            return;
                        }

                        int minutes;

                        try {
                            minutes = Integer.parseInt(duration);
                        } catch (NumberFormatException e) {
                            etDuration.setError("Enter a valid duration");
                            return;
                        }

                        if (minutes <= 0) {
                            etDuration.setError(
                                    "Duration must be greater than zero"
                            );
                            return;
                        }

                        saveSession(
                                sessionId,
                                title,
                                subject,
                                sessionDate,
                                startTime[0],
                                duration
                        );

                        dialog.dismiss();
                    });
        });

        dialog.show();
    }

    private void saveSession(
            String sessionId,
            String title,
            String subject,
            Calendar sessionDate,
            String startTime,
            String duration) {

        if (auth.getCurrentUser() == null) return;

        Map<String, Object> session = new HashMap<>();

        session.put("userId", auth.getCurrentUser().getUid());
        session.put("title", title);
        session.put("subject", subject);
        session.put("sessionDate", formatDate(sessionDate));
        session.put("startTime", startTime);
        session.put("duration", duration);

        if (sessionId == null) {

            session.put("createdAt", FieldValue.serverTimestamp());

            db.collection("studySessions")
                    .add(session)
                    .addOnSuccessListener(documentReference ->
                            selectDate(sessionDate)
                    );

        } else {

            db.collection("studySessions")
                    .document(sessionId)
                    .update(
                            "title", title,
                            "subject", subject,
                            "sessionDate", formatDate(sessionDate),
                            "startTime", startTime,
                            "duration", duration
                    )
                    .addOnSuccessListener(unused ->
                            selectDate(sessionDate)
                    );
        }
    }

    private void selectDate(Calendar date) {

        selectedDate = (Calendar) date.clone();

        displayedMonth = (Calendar) date.clone();
        displayedMonth.set(Calendar.DAY_OF_MONTH, 1);

        updateSelectedDate();
        renderCalendar();
        displayDailyActivities();
    }

    @Override
    public void onDestroyView() {

        if (tasksListener != null) {
            tasksListener.remove();
            tasksListener = null;
        }

        if (examsListener != null) {
            examsListener.remove();
            examsListener = null;
        }

        if (sessionsListener != null) {
            sessionsListener.remove();
            sessionsListener = null;
        }

        super.onDestroyView();
    }
}
