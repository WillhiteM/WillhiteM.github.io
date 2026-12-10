package com.example.mattwillhite_inventoryapp;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

public class SettingsActivity extends AuthenticatedActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // Prevent access without an authenticated session.
        if (!SessionManager.isLoggedIn()) {
            returnToLogin();
            return;
        }

        // Prevent access without an authenticated session.
        if (!SessionManager.isLoggedIn()) {
            returnToLogin();
            return;
        }

        setContentView(R.layout.activity_settings);

        // Connect the settings screen controls.
        TextView textCurrentUsername =
                findViewById(R.id.textCurrentUsername);

        Button buttonSmsSettings =
                findViewById(R.id.buttonSmsSettings);

        Button buttonLogout =
                findViewById(R.id.buttonLogout);

        Button buttonBackToInventory =
                findViewById(R.id.buttonBackToInventory);

        // Display the authenticated user's username.
        textCurrentUsername.setText(
                SessionManager.getCurrentUsername()
        );

        // Open the existing SMS settings screen.
        buttonSmsSettings.setOnClickListener(view -> {

            Intent intent = new Intent(
                    SettingsActivity.this,
                    SmsPermissionActivity.class
            );

            startActivity(intent);
        });

        // Confirm logout before ending the session.
        buttonLogout.setOnClickListener(view -> showLogoutDialog());

        // Return to the inventory screen.
        buttonBackToInventory.setOnClickListener(view -> finish());
    }

    // Displays a confirmation dialog before logging out.
    private void showLogoutDialog() {

        new AlertDialog.Builder(this)
                .setTitle("Logout")
                .setMessage("Are you sure you want to log out?")
                .setPositiveButton("Logout", (dialog, which) -> {
                    SessionManager.clearSession();
                    returnToLogin();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }
}