
package com.example.tp6;

import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class HomeFragment extends Fragment {

    private TextView tvTotalTasks;
    private TextView tvCompletedTasks;
    private TextView tvPendingTasks;
    private TextView tvStudyHours;

    private LinearLayout layoutUpcomingTasks;

    private FirebaseFirestore db;
    private FirebaseAuth auth;

    private final SimpleDateFormat dateFormat =
            new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {

        View view = inflater.inflate(
                R.layout.fragment_home,
                container,
                false
        );

        tvTotalTasks = view.findViewById(R.id.tvTotalTasks);
        tvCompletedTasks = view.findViewById(R.id.tvCompletedTasks);
        tvPendingTasks = view.findViewById(R.id.tvPendingTasks);
        tvStudyHours = view.findViewById(R.id.tvStudyHours);

        layoutUpcomingTasks =
                view.findViewById(R.id.layoutUpcomingTasks);

        db = FirebaseFirestore.getInstance();
        auth = FirebaseAuth.getInstance();

        return view;
    }

    @Override
    public void onResume() {
        super.onResume();

        loadTaskStatistics();
        loadStudyHours();
        loadUpcomingTasks();
    }

    private void loadTaskStatistics() {

        FirebaseUser user = auth.getCurrentUser();

        if (user == null) {
            tvTotalTasks.setText("00");
            tvCompletedTasks.setText("00");
            tvPendingTasks.setText("00");
            return;
        }

        db.collection("tasks")
                .whereEqualTo("userId", user.getUid())
                .get()
                .addOnSuccessListener(querySnapshot -> {

                    if (!isAdded()) return;

                    int total = querySnapshot.size();
                    int completed = 0;

                    for (DocumentSnapshot document :
                            querySnapshot.getDocuments()) {

                        Boolean isCompleted =
                                document.getBoolean("completed");

                        if (Boolean.TRUE.equals(isCompleted)) {
                            completed++;
                        }
                    }

                    int pending = total - completed;

                    tvTotalTasks.setText(
                            String.format(Locale.getDefault(), "%02d", total));

                    tvCompletedTasks.setText(
                            String.format(Locale.getDefault(), "%02d", completed));

                    tvPendingTasks.setText(
                            String.format(Locale.getDefault(), "%02d", pending));
                })
                .addOnFailureListener(e -> {

                    if (!isAdded()) return;

                    Toast.makeText(
                            requireContext(),
                            "Unable to load task statistics.",
                            Toast.LENGTH_SHORT
                    ).show();
                });
    }

    private void loadStudyHours() {

        FirebaseUser user = auth.getCurrentUser();

        if (user == null) {
            tvStudyHours.setText("00h 00m");
            return;
        }

        db.collection("focusSessions")
                .whereEqualTo("userId", user.getUid())
                .get()
                .addOnSuccessListener(querySnapshot -> {

                    if (!isAdded()) return;

                    int totalMinutes = 0;

                    for (DocumentSnapshot document :
                            querySnapshot.getDocuments()) {

                        Long duration =
                                document.getLong("durationMinutes");

                        if (duration != null) {
                            totalMinutes += duration.intValue();
                        }
                    }

                    int hours = totalMinutes / 60;
                    int minutes = totalMinutes % 60;

                    tvStudyHours.setText(
                            String.format(
                                    Locale.getDefault(),
                                    "%02dh %02dm",
                                    hours,
                                    minutes
                            )
                    );
                })
                .addOnFailureListener(e -> {

                    if (!isAdded()) return;

                    Toast.makeText(
                            requireContext(),
                            "Unable to load study hours.",
                            Toast.LENGTH_SHORT
                    ).show();
                });
    }

    private void loadUpcomingTasks() {

        FirebaseUser user = auth.getCurrentUser();

        if (user == null) {
            showEmptyTasks();
            return;
        }

        db.collection("tasks")
                .whereEqualTo("userId", user.getUid())
                .whereEqualTo("completed", false)
                .get()
                .addOnSuccessListener(querySnapshot -> {

                    if (!isAdded()) return;

                    List<DocumentSnapshot> tasks =
                            new ArrayList<>();

                    for (DocumentSnapshot document :
                            querySnapshot.getDocuments()) {

                        String dueDate =
                                document.getString("dueDate");

                        if (dueDate != null) {
                            try {
                                dateFormat.setLenient(false);
                                Date parsedDate =
                                        dateFormat.parse(dueDate);

                                if (parsedDate != null) {
                                    tasks.add(document);
                                }

                            } catch (ParseException e) {
                                // Ignore tasks with invalid dates.
                            }
                        }
                    }

                    Collections.sort(tasks, (task1, task2) -> {

                        try {
                            Date date1 = dateFormat.parse(
                                    task1.getString("dueDate"));

                            Date date2 = dateFormat.parse(
                                    task2.getString("dueDate"));

                            return date1.compareTo(date2);

                        } catch (Exception e) {
                            return 0;
                        }
                    });

                    displayUpcomingTasks(tasks);
                })
                .addOnFailureListener(e -> {

                    if (!isAdded()) return;

                    Toast.makeText(
                            requireContext(),
                            "Unable to load upcoming tasks.",
                            Toast.LENGTH_SHORT
                    ).show();
                });
    }

    private void displayUpcomingTasks(
            List<DocumentSnapshot> tasks) {

        layoutUpcomingTasks.removeAllViews();

        if (tasks.isEmpty()) {
            showEmptyTasks();
            return;
        }

        int count = Math.min(tasks.size(), 3);

        for (int i = 0; i < count; i++) {

            DocumentSnapshot document = tasks.get(i);

            String title = document.getString("title");
            String subject = document.getString("subject");
            String dueDate = document.getString("dueDate");

            if (title == null) title = "Untitled task";
            if (subject == null) subject = "No subject";

            addTaskItem(title, subject, dueDate);

            if (i < count - 1) {

                View divider = new View(requireContext());

                LinearLayout.LayoutParams dividerParams =
                        new LinearLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                1
                        );

                dividerParams.setMargins(0, 14, 0, 14);

                divider.setLayoutParams(dividerParams);
                divider.setBackgroundColor(
                        Color.rgb(225, 235, 243)
                );

                layoutUpcomingTasks.addView(divider);
            }
        }
    }

    private void addTaskItem(
            String title,
            String subject,
            String dueDate) {

        LinearLayout item = new LinearLayout(requireContext());

        item.setOrientation(LinearLayout.VERTICAL);

        LinearLayout.LayoutParams itemParams =
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                );

        item.setLayoutParams(itemParams);

        TextView tvTitle = new TextView(requireContext());

        tvTitle.setText(title);
        tvTitle.setTextColor(Color.rgb(36, 74, 104));
        tvTitle.setTextSize(15);
        tvTitle.setTypeface(null, Typeface.BOLD);

        item.addView(tvTitle);

        TextView tvDetails = new TextView(requireContext());

        tvDetails.setText(subject + "  •  Due: " + dueDate);
        tvDetails.setTextColor(Color.rgb(120, 145, 165));
        tvDetails.setTextSize(12);

        LinearLayout.LayoutParams detailsParams =
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                );

        detailsParams.topMargin = 5;

        tvDetails.setLayoutParams(detailsParams);

        item.addView(tvDetails);

        layoutUpcomingTasks.addView(item);
    }

    private void showEmptyTasks() {

        layoutUpcomingTasks.removeAllViews();

        TextView title = new TextView(requireContext());

        title.setText("No upcoming tasks");
        title.setTextColor(Color.rgb(36, 74, 104));
        title.setTextSize(15);
        title.setTypeface(null, Typeface.BOLD);

        layoutUpcomingTasks.addView(title);

        TextView description = new TextView(requireContext());

        description.setText(
                "Your scheduled activities will appear here."
        );

        description.setTextColor(Color.rgb(120, 145, 165));
        description.setTextSize(13);

        LinearLayout.LayoutParams params =
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                );

        params.topMargin = 7;

        description.setLayoutParams(params);

        layoutUpcomingTasks.addView(description);
    }
}
