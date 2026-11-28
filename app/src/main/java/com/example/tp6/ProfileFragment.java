
package com.example.tp6;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.widget.SwitchCompat;
import androidx.fragment.app.Fragment;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

public class ProfileFragment extends Fragment {

    private TextView tvProfileName;
    private TextView tvProfileEmail;
    private Button btnLogout;
    private Button btnChangePassword;
    private SwitchCompat switchDarkMode;

    public ProfileFragment() {
    }

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {

        View view = inflater.inflate(
                R.layout.fragment_profile,
                container,
                false
        );

        tvProfileName = view.findViewById(R.id.tvProfileName);
        tvProfileEmail = view.findViewById(R.id.tvProfileEmail);
        btnLogout = view.findViewById(R.id.btnLogout);
        btnChangePassword = view.findViewById(R.id.btnChangePassword);
        switchDarkMode = view.findViewById(R.id.switchDarkMode);

        loadUserInformation();
        setupDarkMode();

        btnChangePassword.setOnClickListener(v -> changePassword());
        btnLogout.setOnClickListener(v -> logout());

        return view;
    }

    private void setupDarkMode() {
        switchDarkMode.setChecked(
                ThemeManager.isDarkMode(requireContext())
        );

        switchDarkMode.setOnCheckedChangeListener((buttonView, isChecked) -> {
            ThemeManager.setDarkMode(requireContext(), isChecked);
        });
    }

    private void loadUserInformation() {

        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();

        if (user == null) return;

        String email = user.getEmail();

        tvProfileEmail.setText(email != null ? email : "");

        String name = user.getDisplayName();

        if (name == null || name.trim().isEmpty()) {
            if (email != null && email.contains("@")) {
                name = email.substring(0, email.indexOf("@"));
            } else {
                name = getString(R.string.student);
            }
        }

        tvProfileName.setText(name);
    }

    private void changePassword() {

        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();

        if (user == null || user.getEmail() == null) {
            Toast.makeText(
                    requireContext(),
                    "Unable to find your account email.",
                    Toast.LENGTH_LONG
            ).show();
            return;
        }

        new AlertDialog.Builder(requireContext())
                .setTitle(R.string.password_reset_title)
                .setMessage(
                        getString(R.string.password_reset_message)
                                + "\n\n" + user.getEmail()
                )
                .setPositiveButton(R.string.send_email, (dialog, which) -> {

                    FirebaseAuth.getInstance()
                            .sendPasswordResetEmail(user.getEmail())
                            .addOnSuccessListener(unused -> {
                                if (isAdded()) {
                                    Toast.makeText(
                                            requireContext(),
                                            R.string.password_email_sent,
                                            Toast.LENGTH_LONG
                                    ).show();
                                }
                            })
                            .addOnFailureListener(e -> {
                                if (isAdded()) {
                                    Toast.makeText(
                                            requireContext(),
                                            getString(
                                                    R.string.password_email_error,
                                                    e.getMessage()
                                            ),
                                            Toast.LENGTH_LONG
                                    ).show();
                                }
                            });
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void logout() {

        FirebaseAuth.getInstance().signOut();

        if (getActivity() != null) {
            android.content.Intent intent =
                    new android.content.Intent(
                            requireActivity(),
                            LoginActivity.class
                    );

            intent.setFlags(
                    android.content.Intent.FLAG_ACTIVITY_NEW_TASK |
                            android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK
            );

            startActivity(intent);
        }
    }
}
