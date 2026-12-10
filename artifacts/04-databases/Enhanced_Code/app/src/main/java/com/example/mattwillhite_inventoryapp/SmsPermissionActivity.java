package com.example.mattwillhite_inventoryapp;

import android.Manifest;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

public class SmsPermissionActivity extends AuthenticatedActivity {

    private static final String PREFS_NAME = "inventory_preferences";
    private static final String KEY_PHONE_NUMBER = "phone_number";

    private EditText editPhoneNumber;
    private Button buttonAllowSms;
    private Button buttonNotNow;

    private SharedPreferences sharedPreferences;
    private ActivityResultLauncher<String> smsPermissionLauncher;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // Prevent access without an authenticated session.
        if (!SessionManager.isLoggedIn()) {
            returnToLogin();
            return;
        }
        setContentView(R.layout.activity_sms_permission);

        // Connect the activity to the SMS settings controls.
        editPhoneNumber = findViewById(R.id.editPhoneNumber);
        buttonAllowSms = findViewById(R.id.buttonAllowSms);
        buttonNotNow = findViewById(R.id.buttonNotNow);

        sharedPreferences = getSharedPreferences(
                PREFS_NAME,
                MODE_PRIVATE
        );

        // Reload the saved inventory manager phone number.
        String savedPhoneNumber =
                sharedPreferences.getString(
                        KEY_PHONE_NUMBER,
                        ""
                );

        editPhoneNumber.setText(savedPhoneNumber);

        // Handles the user's response to the runtime SMS permission request.
        smsPermissionLauncher = registerForActivityResult(
                new ActivityResultContracts.RequestPermission(),
                isGranted -> {

                    if (isGranted) {
                        Toast.makeText(
                                this,
                                "SMS notifications enabled",
                                Toast.LENGTH_SHORT
                        ).show();
                    } else {
                        Toast.makeText(
                                this,
                                "SMS notifications not enabled",
                                Toast.LENGTH_SHORT
                        ).show();
                    }

                    finish();
                }
        );

        buttonAllowSms.setOnClickListener(
                view -> saveNumberAndRequestPermission()
        );

        // Returns to Inventory without changing SMS permission.
        buttonNotNow.setOnClickListener(view -> finish());
    }

    // Saves the manager phone number before checking SMS permission.
    private void saveNumberAndRequestPermission() {

        String phoneNumber =
                editPhoneNumber.getText().toString().trim();

        if (phoneNumber.isEmpty()) {
            editPhoneNumber.setError("Enter a phone number");
            editPhoneNumber.requestFocus();
            return;
        }

        sharedPreferences.edit()
                .putString(KEY_PHONE_NUMBER, phoneNumber)
                .apply();

        requestSmsPermission();
    }

    // Uses the existing permission or requests SEND_SMS when needed.
    private void requestSmsPermission() {

        if (ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.SEND_SMS
        ) == PackageManager.PERMISSION_GRANTED) {

            Toast.makeText(
                    this,
                    "SMS notifications are enabled",
                    Toast.LENGTH_SHORT
            ).show();

            finish();

        } else {
            smsPermissionLauncher.launch(
                    Manifest.permission.SEND_SMS
            );
        }
    }
}