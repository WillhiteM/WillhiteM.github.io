package com.example.mattwillhite_inventoryapp;

import android.content.Intent;

import androidx.appcompat.app.AppCompatActivity;

public abstract class AuthenticatedActivity extends AppCompatActivity {

    @Override
    protected void onStart() {
        super.onStart();

        if (!isFinishing() && !SessionManager.isLoggedIn()) {
            returnToLogin();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (!isFinishing() && !SessionManager.isLoggedIn()) {
            returnToLogin();
        }
    }

    // Redirects unauthenticated users to the login screen.
    protected void returnToLogin() {

        if (isFinishing()) {
            return;
        }

        SessionManager.clearSession();

        Intent intent = new Intent(this, MainActivity.class);

        intent.setFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK |
                        Intent.FLAG_ACTIVITY_CLEAR_TASK
        );

        startActivity(intent);
        finish();
    }
}