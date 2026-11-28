
package com.example.tp6;

import android.app.DatePickerDialog;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class TasksFragment extends Fragment {

    private LinearLayout tasksContainer;
    private EditText etSearchTasks;
    private TextView tvTotalTasks;
    private TextView tvCompletedTasks;

    private FirebaseFirestore db;
    private FirebaseAuth auth;

    private final List<TaskItem> allTasks = new ArrayList<>();

    private final int oceanBlue = Color.rgb(36, 74, 104);
    private final int softText = Color.rgb(123, 141, 157);
    private final int green = Color.rgb(100, 150, 90);
    private final int deleteRed = Color.rgb(211, 112, 112);

    private static class TaskItem {

        String id;
        String title;
        String subject;
        String description;
        String priority;
        String dueDate;
        boolean completed;

        TaskItem(
                String id,
                String title,
                String subject,
                String description,
                String priority,
                String dueDate,
                boolean completed) {

            this.id = id;
            this.title = title;
            this.subject = subject;
            this.description = description;
            this.priority = priority;
            this.dueDate = dueDate;
            this.completed = completed;
        }
    }

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {

        View view = inflater.inflate(
                R.layout.fragment_tasks, container, false);

        Button btnAddTask = view.findViewById(R.id.btnAddTask);

        tasksContainer = view.findViewById(R.id.tasksContainer);
        tvTotalTasks = view.findViewById(R.id.tvTotalTasks);
        tvCompletedTasks = view.findViewById(R.id.tvCompletedTasks);
        etSearchTasks = view.findViewById(R.id.etSearchTasks);

        db = FirebaseFirestore.getInstance();
        auth = FirebaseAuth.getInstance();

        btnAddTask.setOnClickListener(v -> showAddTaskDialog());

        etSearchTasks.addTextChangedListener(new TextWatcher() {

            @Override
            public void beforeTextChanged(
                    CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(
                    CharSequence s, int start, int before, int count) {

                filterTasks(s.toString());
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        return view;
    }

    @Override
    public void onResume() {
        super.onResume();
        loadTasks();
    }

    private void showAddTaskDialog() {

        View dialogView = LayoutInflater.from(requireContext())
                .inflate(R.layout.dialog_add_task, null);

        EditText etTitle = dialogView.findViewById(R.id.etTaskTitle);
        EditText etSubject = dialogView.findViewById(R.id.etTaskSubject);
        EditText etDescription = dialogView.findViewById(R.id.etTaskDescription);
        EditText etDueDate = dialogView.findViewById(R.id.etTaskDueDate);
        Spinner spPriority = dialogView.findViewById(R.id.spTaskPriority);

        setupPrioritySpinner(spPriority);

        etDueDate.setOnClickListener(v -> showDatePicker(etDueDate));

        AlertDialog dialog = new AlertDialog.Builder(requireContext())
                .setTitle("Create New Task")
                .setView(dialogView)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Save Task", null)
                .create();

        dialog.setOnShowListener(d -> {

            dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                    .setOnClickListener(v -> {

                        String title = etTitle.getText().toString().trim();
                        String subject = etSubject.getText().toString().trim();
                        String description = etDescription.getText().toString().trim();
                        String dueDate = etDueDate.getText().toString().trim();
                        String priority = spPriority.getSelectedItem().toString();

                        if (!validateFields(etTitle, etSubject, etDueDate)) {
                            return;
                        }

                        saveTask(title, subject, description,
                                priority, dueDate, dialog);
                    });
        });

        dialog.show();
    }

    private void setupPrioritySpinner(Spinner spinner) {

        String[] priorities = {"Low", "Medium", "High"};

        ArrayAdapter<String> adapter = new ArrayAdapter<>(
                requireContext(),
                android.R.layout.simple_spinner_item,
                priorities
        );

        adapter.setDropDownViewResource(
                android.R.layout.simple_spinner_dropdown_item);

        spinner.setAdapter(adapter);
    }

    private void showDatePicker(EditText dateField) {

        Calendar calendar = Calendar.getInstance();

        DatePickerDialog picker = new DatePickerDialog(
                requireContext(),
                (datePicker, year, month, day) -> {

                    String date = String.format(
                            Locale.getDefault(),
                            "%02d/%02d/%04d",
                            day, month + 1, year
                    );

                    dateField.setText(date);
                },
                calendar.get(Calendar.YEAR),
                calendar.get(Calendar.MONTH),
                calendar.get(Calendar.DAY_OF_MONTH)
        );

        picker.getDatePicker().setMinDate(
                System.currentTimeMillis() - 1000);

        picker.show();
    }

    private boolean validateFields(
            EditText title,
            EditText subject,
            EditText dueDate) {

        if (title.getText().toString().trim().isEmpty()) {
            title.setError("Task title is required");
            title.requestFocus();
            return false;
        }

        if (subject.getText().toString().trim().isEmpty()) {
            subject.setError("Subject is required");
            subject.requestFocus();
            return false;
        }

        if (dueDate.getText().toString().trim().isEmpty()) {
            dueDate.setError("Please select a due date");
            return false;
        }

        return true;
    }

    private void saveTask(
            String title,
            String subject,
            String description,
            String priority,
            String dueDate,
            AlertDialog dialog) {

        FirebaseUser user = auth.getCurrentUser();

        if (user == null) {
            Toast.makeText(requireContext(),
                    "Please log in again.",
                    Toast.LENGTH_SHORT).show();
            return;
        }

        Map<String, Object> task = new HashMap<>();

        task.put("userId", user.getUid());
        task.put("title", title);
        task.put("subject", subject);
        task.put("description", description);
        task.put("priority", priority);
        task.put("dueDate", dueDate);
        task.put("completed", false);
        task.put("createdAt", FieldValue.serverTimestamp());

        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(false);

        db.collection("tasks")
                .add(task)
                .addOnSuccessListener(documentReference -> {

                    if (!isAdded()) return;

                    dialog.dismiss();

                    Toast.makeText(requireContext(),
                            "Task saved successfully!",
                            Toast.LENGTH_SHORT).show();

                    loadTasks();
                })
                .addOnFailureListener(e -> {

                    if (!isAdded()) return;

                    dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                            .setEnabled(true);

                    Toast.makeText(requireContext(),
                            "Error: " + e.getMessage(),
                            Toast.LENGTH_LONG).show();
                });
    }

    private void loadTasks() {

        FirebaseUser user = auth.getCurrentUser();

        if (user == null || tasksContainer == null) return;

        db.collection("tasks")
                .whereEqualTo("userId", user.getUid())
                .get()
                .addOnSuccessListener(querySnapshot -> {

                    if (!isAdded() || tasksContainer == null) return;

                    allTasks.clear();

                    int total = querySnapshot.size();
                    int completedCount = 0;

                    for (com.google.firebase.firestore.DocumentSnapshot document
                            : querySnapshot.getDocuments()) {

                        String title = document.getString("title");
                        String subject = document.getString("subject");
                        String description = document.getString("description");
                        String priority = document.getString("priority");
                        String dueDate = document.getString("dueDate");

                        boolean completed = Boolean.TRUE.equals(
                                document.getBoolean("completed"));

                        if (completed) {
                            completedCount++;
                        }

                        allTasks.add(new TaskItem(
                                document.getId(),
                                title,
                                subject,
                                description,
                                priority,
                                dueDate,
                                completed
                        ));
                    }

                    tvTotalTasks.setText(
                            String.format(Locale.getDefault(), "%02d", total));

                    tvCompletedTasks.setText(
                            String.format(Locale.getDefault(), "%02d", completedCount));

                    filterTasks(etSearchTasks.getText().toString());
                })
                .addOnFailureListener(e -> {

                    if (!isAdded()) return;

                    Toast.makeText(requireContext(),
                            "Could not load tasks: " + e.getMessage(),
                            Toast.LENGTH_LONG).show();
                });
    }

    private void filterTasks(String query) {

        if (tasksContainer == null) return;

        String search = query.trim().toLowerCase(Locale.ROOT);

        tasksContainer.removeAllViews();

        List<TaskItem> filteredTasks = new ArrayList<>();

        for (TaskItem task : allTasks) {

            boolean matches;

            if (search.equals("pending")
                    || search.equals("unfinished")
                    || search.equals("not completed")) {

                matches = !task.completed;

            } else if (search.equals("completed")
                    || search.equals("done")
                    || search.equals("finished")) {

                matches = task.completed;

            } else {

                matches = contains(task.title, search)
                        || contains(task.subject, search)
                        || contains(task.description, search)
                        || contains(task.priority, search)
                        || contains(task.dueDate, search);
            }

            if (matches) {
                filteredTasks.add(task);
            }
        }

        if (filteredTasks.isEmpty()) {

            String message = allTasks.isEmpty()
                    ? "No tasks available\nStart by adding your first study task."
                    : "No matching tasks found.";

            showEmptyMessage(message);
            return;
        }

        for (TaskItem task : filteredTasks) {

            addTaskCard(
                    task.id,
                    task.title,
                    task.subject,
                    task.description,
                    task.priority,
                    task.dueDate,
                    task.completed
            );
        }
    }

    private boolean contains(String value, String query) {

        return value != null
                && value.toLowerCase(Locale.ROOT).contains(query);
    }

    private void addTaskCard(
            String documentId,
            String title,
            String subject,
            String description,
            String priority,
            String dueDate,
            boolean completed) {

        LinearLayout card = new LinearLayout(requireContext());
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(18), dp(14), dp(18), dp(16));
        card.setBackgroundColor(Color.WHITE);
        card.setElevation(dp(2));

        LinearLayout.LayoutParams cardParams =
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT);

        cardParams.setMargins(0, 0, 0, dp(12));
        card.setLayoutParams(cardParams);

        LinearLayout header = new LinearLayout(requireContext());
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(android.view.Gravity.CENTER_VERTICAL);

        TextView titleView = createText(
                title, 17, oceanBlue, true);

        if (completed) {
            titleView.setPaintFlags(
                    titleView.getPaintFlags()
                            | Paint.STRIKE_THRU_TEXT_FLAG);
            titleView.setTextColor(softText);
        }

        LinearLayout.LayoutParams titleParams =
                new LinearLayout.LayoutParams(0, dp(42), 1);

        titleParams.gravity = android.view.Gravity.CENTER_VERTICAL;

        header.addView(titleView, titleParams);

        ImageButton editButton = new ImageButton(requireContext());

        editButton.setImageResource(android.R.drawable.ic_menu_edit);
        editButton.setColorFilter(oceanBlue);
        editButton.setBackgroundColor(Color.TRANSPARENT);
        editButton.setContentDescription("Edit task");
        editButton.setScaleType(
                android.widget.ImageView.ScaleType.CENTER_INSIDE);
        editButton.setPadding(dp(8), dp(8), dp(8), dp(8));

        header.addView(editButton,
                new LinearLayout.LayoutParams(dp(42), dp(42)));

        card.addView(header);

        card.addView(createText(
                "Subject: " + subject, 13, softText, false));

        if (description != null && !description.isEmpty()) {
            card.addView(createText(
                    description, 13, softText, false));
        }

        card.addView(createText(
                "Priority: " + priority, 13, softText, false));

        card.addView(createText(
                "Due date: " + dueDate, 13, softText, false));

        TextView status = createText(
                completed ? "Status: Completed" : "Status: Pending",
                13,
                completed ? green : oceanBlue,
                true
        );

        card.addView(status);

        LinearLayout actions = new LinearLayout(requireContext());
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.setPadding(0, dp(12), 0, 0);

        Button completeButton = createButton(
                completed ? "Undo" : "Complete", green);

        Button deleteButton = createButton(
                "Delete", deleteRed);

        LinearLayout.LayoutParams completeParams =
                new LinearLayout.LayoutParams(0, dp(44), 1);

        completeParams.setMargins(0, 0, dp(7), 0);

        LinearLayout.LayoutParams deleteParams =
                new LinearLayout.LayoutParams(0, dp(44), 1);

        actions.addView(completeButton, completeParams);
        actions.addView(deleteButton, deleteParams);

        card.addView(actions);

        tasksContainer.addView(card);

        editButton.setOnClickListener(v ->
                showEditTaskDialog(
                        documentId,
                        title,
                        subject,
                        description,
                        priority,
                        dueDate,
                        completed
                ));

        completeButton.setOnClickListener(v ->
                updateTaskStatus(documentId, !completed));

        deleteButton.setOnClickListener(v ->
                confirmDelete(documentId));
    }

    private void showEditTaskDialog(
            String documentId,
            String oldTitle,
            String oldSubject,
            String oldDescription,
            String oldPriority,
            String oldDueDate,
            boolean completed) {

        View dialogView = LayoutInflater.from(requireContext())
                .inflate(R.layout.dialog_add_task, null);

        EditText etTitle = dialogView.findViewById(R.id.etTaskTitle);
        EditText etSubject = dialogView.findViewById(R.id.etTaskSubject);
        EditText etDescription = dialogView.findViewById(R.id.etTaskDescription);
        EditText etDueDate = dialogView.findViewById(R.id.etTaskDueDate);
        Spinner spPriority = dialogView.findViewById(R.id.spTaskPriority);

        setupPrioritySpinner(spPriority);

        etTitle.setText(oldTitle);
        etSubject.setText(oldSubject);
        etDescription.setText(oldDescription);
        etDueDate.setText(oldDueDate);

        String[] priorities = {"Low", "Medium", "High"};

        for (int i = 0; i < priorities.length; i++) {
            if (priorities[i].equals(oldPriority)) {
                spPriority.setSelection(i);
                break;
            }
        }

        etDueDate.setOnClickListener(v -> showDatePicker(etDueDate));

        AlertDialog dialog = new AlertDialog.Builder(requireContext())
                .setTitle("Edit Task")
                .setView(dialogView)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Save Changes", null)
                .create();

        dialog.setOnShowListener(d -> {

            dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                    .setOnClickListener(v -> {

                        String title = etTitle.getText().toString().trim();
                        String subject = etSubject.getText().toString().trim();
                        String description = etDescription.getText().toString().trim();
                        String dueDate = etDueDate.getText().toString().trim();
                        String priority = spPriority.getSelectedItem().toString();

                        if (!validateFields(etTitle, etSubject, etDueDate)) {
                            return;
                        }

                        FirebaseUser user = auth.getCurrentUser();

                        if (user == null) return;

                        Map<String, Object> updates = new HashMap<>();

                        updates.put("title", title);
                        updates.put("subject", subject);
                        updates.put("description", description);
                        updates.put("priority", priority);
                        updates.put("dueDate", dueDate);
                        updates.put("completed", completed);

                        dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                                .setEnabled(false);

                        db.collection("tasks")
                                .document(documentId)
                                .update(updates)
                                .addOnSuccessListener(unused -> {

                                    if (!isAdded()) return;

                                    dialog.dismiss();

                                    Toast.makeText(requireContext(),
                                            "Task updated successfully!",
                                            Toast.LENGTH_SHORT).show();

                                    loadTasks();
                                })
                                .addOnFailureListener(e -> {

                                    if (!isAdded()) return;

                                    dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                                            .setEnabled(true);

                                    Toast.makeText(requireContext(),
                                            "Update failed: " + e.getMessage(),
                                            Toast.LENGTH_LONG).show();
                                });
                    });
        });

        dialog.show();
    }

    private void updateTaskStatus(
            String documentId,
            boolean completed) {

        db.collection("tasks")
                .document(documentId)
                .update("completed", completed)
                .addOnSuccessListener(unused -> {

                    if (!isAdded()) return;

                    Toast.makeText(requireContext(),
                            completed ? "Task completed!" : "Task reopened.",
                            Toast.LENGTH_SHORT).show();

                    loadTasks();
                })
                .addOnFailureListener(e -> {

                    if (!isAdded()) return;

                    Toast.makeText(requireContext(),
                            "Update failed: " + e.getMessage(),
                            Toast.LENGTH_LONG).show();
                });
    }

    private void confirmDelete(String documentId) {

        new AlertDialog.Builder(requireContext())
                .setTitle("Delete Task")
                .setMessage("Are you sure you want to delete this task?")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Delete", (dialog, which) -> {

                    db.collection("tasks")
                            .document(documentId)
                            .delete()
                            .addOnSuccessListener(unused -> {

                                if (!isAdded()) return;

                                Toast.makeText(requireContext(),
                                        "Task deleted successfully.",
                                        Toast.LENGTH_SHORT).show();

                                loadTasks();
                            })
                            .addOnFailureListener(e -> {

                                if (!isAdded()) return;

                                Toast.makeText(requireContext(),
                                        "Delete failed: " + e.getMessage(),
                                        Toast.LENGTH_LONG).show();
                            });
                })
                .show();
    }

    private void showEmptyMessage(String message) {

        TextView emptyText = createText(
                message, 14, softText, false);

        emptyText.setGravity(android.view.Gravity.CENTER);
        emptyText.setPadding(dp(20), dp(35), dp(20), dp(35));

        tasksContainer.addView(emptyText);
    }

    private TextView createText(
            String value,
            int size,
            int color,
            boolean bold) {

        TextView text = new TextView(requireContext());
        text.setText(value);
        text.setTextColor(color);
        text.setTextSize(size);
        text.setPadding(0, dp(7), 0, 0);

        if (bold) {
            text.setTypeface(null, Typeface.BOLD);
        }

        return text;
    }

    private Button createButton(String title, int color) {

        Button button = new Button(requireContext());
        button.setText(title);
        button.setTextSize(11);
        button.setAllCaps(false);
        button.setTextColor(Color.WHITE);
        button.setBackgroundTintList(
                android.content.res.ColorStateList.valueOf(color));

        return button;
    }

    private int dp(int value) {
        return (int) (value * getResources()
                .getDisplayMetrics().density);
    }
}
