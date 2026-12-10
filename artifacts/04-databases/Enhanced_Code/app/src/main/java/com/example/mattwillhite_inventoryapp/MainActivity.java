package com.example.mattwillhite_inventoryapp;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

public class MainActivity extends AppCompatActivity {

    private EditText editUsername;
    private EditText editPassword;
    private Button buttonLogin;
    private Button buttonCreateAccount;

    private DatabaseHelper databaseHelper;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        // Connect the activity to the login screen controls.
        editUsername = findViewById(R.id.editUsername);
        editPassword = findViewById(R.id.editPassword);
        buttonLogin = findViewById(R.id.buttonLogin);
        buttonCreateAccount = findViewById(R.id.buttonCreateAccount);

        databaseHelper = new DatabaseHelper(this);

        buttonLogin.setOnClickListener(view -> loginUser());
        buttonCreateAccount.setOnClickListener(view -> createAccount());
    }

    // Validates the entered credentials and opens the Inventory screen.
    private void loginUser() {
        String username = editUsername.getText().toString().trim();
        String password = editPassword.getText().toString().trim();

        if (!InputValidator.isValidUsername(username)) {
            editUsername.setError("Enter a username");
            editUsername.requestFocus();
            return;
        }

        if (!InputValidator.isValidPassword(password)) {
            editPassword.setError("Enter a password");
            editPassword.requestFocus();
            return;
        }

        boolean validLogin =
                databaseHelper.checkUser(username, password);

        if (validLogin) {
            Toast.makeText(
                    this,
                    "Login successful",
                    Toast.LENGTH_SHORT
            ).show();

            Intent intent = new Intent(
                    MainActivity.this,
                    InventoryActivity.class
            );

            // Clear the previous activity stack after successful login.
            intent.setFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK |
                            Intent.FLAG_ACTIVITY_CLEAR_TASK
            );

            startActivity(intent);
            finish();

        } else {
            Toast.makeText(
                    this,
                    "Invalid username or password",
                    Toast.LENGTH_SHORT
            ).show();
        }
    }

    // Creates a new user account when the username is not already stored.
    private void createAccount() {
        String username = editUsername.getText().toString().trim();
        String password = editPassword.getText().toString().trim();

        if (!InputValidator.isValidUsername(username)) {
            editUsername.setError("Enter a username");
            editUsername.requestFocus();
            return;
        }

        if (!InputValidator.isValidPassword(password)) {
            editPassword.setError("Enter a password");
            editPassword.requestFocus();
            return;
        }

        boolean accountCreated =
                databaseHelper.addUser(username, password);

        if (accountCreated) {
            Toast.makeText(
                    this,
                    "Account created",
                    Toast.LENGTH_SHORT
            ).show();

        } else {
            Toast.makeText(
                    this,
                    "Username already exists",
                    Toast.LENGTH_SHORT
            ).show();
        }
    }
}