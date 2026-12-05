package com.example.mattwillhite_inventoryapp;

import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

public class AddItemActivity extends AppCompatActivity {

    private EditText editItemName;
    private EditText editItemQuantity;
    private Button buttonSaveItem;
    private Button buttonCancelAddItem;

    private DatabaseHelper databaseHelper;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_add_item);

        // Connect the activity to the Add Item screen controls.
        editItemName = findViewById(R.id.editItemName);
        editItemQuantity = findViewById(R.id.editItemQuantity);
        buttonSaveItem = findViewById(R.id.buttonSaveItem);
        buttonCancelAddItem = findViewById(R.id.buttonCancelAddItem);

        databaseHelper = new DatabaseHelper(this);

        buttonSaveItem.setOnClickListener(view -> saveItem());

        // Cancel closes this screen without changing the database.
        buttonCancelAddItem.setOnClickListener(view -> finish());
    }

    // Validates the user input and saves a new inventory item to SQLite.
    private void saveItem() {
        String itemName = editItemName.getText().toString().trim();
        String quantityText = editItemQuantity.getText().toString().trim();

        if (itemName.isEmpty()) {
            editItemName.setError("Enter an item name");
            editItemName.requestFocus();
            return;
        }

        if (quantityText.isEmpty()) {
            editItemQuantity.setError("Enter a quantity");
            editItemQuantity.requestFocus();
            return;
        }

        int quantity;

        try {
            quantity = Integer.parseInt(quantityText);
        } catch (NumberFormatException e) {
            editItemQuantity.setError("Enter a valid quantity");
            editItemQuantity.requestFocus();
            return;
        }

        if (quantity < 0) {
            editItemQuantity.setError("Quantity cannot be negative");
            editItemQuantity.requestFocus();
            return;
        }

        boolean itemAdded =
                databaseHelper.addInventoryItem(itemName, quantity);

        if (itemAdded) {
            Toast.makeText(
                    this,
                    "Item added",
                    Toast.LENGTH_SHORT
            ).show();

            finish();
        } else {
            Toast.makeText(
                    this,
                    "Unable to add item",
                    Toast.LENGTH_SHORT
            ).show();
        }
    }
}