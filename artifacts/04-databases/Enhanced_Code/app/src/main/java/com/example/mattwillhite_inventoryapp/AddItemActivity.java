package com.example.mattwillhite_inventoryapp;

import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;
import android.widget.Spinner;
import android.widget.ArrayAdapter;

import androidx.appcompat.app.AppCompatActivity;
import com.google.mlkit.vision.codescanner.GmsBarcodeScanner;
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning;

public class AddItemActivity extends AuthenticatedActivity {

    private EditText editItemName;
    private EditText editItemBrand;
    private EditText editItemSupplier;
    private EditText editItemBarcode;
    private EditText editItemQuantity;
    private EditText editItemReorderThreshold;
    private Spinner spinnerItemCategory;
    private Button buttonSaveItem;
    private Button buttonCancelAddItem;
    private Button buttonScanBarcode;

    private DatabaseHelper databaseHelper;
    private GmsBarcodeScanner barcodeScanner;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // Prevent access without an authenticated session.
        if (!SessionManager.isLoggedIn()) {
            returnToLogin();
            return;
        }
        setContentView(R.layout.activity_add_item);

        // Connect the activity to the Add Item screen controls.
        editItemName = findViewById(R.id.editItemName);
        editItemBrand = findViewById(R.id.editItemBrand);
        editItemSupplier = findViewById(R.id.editItemSupplier);
        editItemBarcode = findViewById(R.id.editItemBarcode);
        // Automatically fill the barcode when coming from Batch Update.
        String scannedBarcode = getIntent().getStringExtra("scanned_barcode");

        if (scannedBarcode != null && !scannedBarcode.trim().isEmpty()) {
            editItemBarcode.setText(scannedBarcode);
        }
        spinnerItemCategory = findViewById(R.id.spinnerItemCategory);
        editItemQuantity = findViewById(R.id.editItemQuantity);
        editItemReorderThreshold = findViewById(R.id.editItemReorderThreshold);
        buttonSaveItem = findViewById(R.id.buttonSaveItem);
        buttonCancelAddItem = findViewById(R.id.buttonCancelAddItem);
        buttonScanBarcode = findViewById(R.id.buttonScanBarcode);

        String[] categories = {
                "Select Category",
                "Hair Color",
                "Toner",
                "Supplies",
                "Retail",
                "BackBar"
        };

        ArrayAdapter<String> categoryAdapter =
                new ArrayAdapter<>(
                        this,
                        android.R.layout.simple_spinner_item,
                        categories
                );

        categoryAdapter.setDropDownViewResource(
                android.R.layout.simple_spinner_dropdown_item
        );

        spinnerItemCategory.setAdapter(categoryAdapter);

        databaseHelper = new DatabaseHelper(this);

        barcodeScanner = GmsBarcodeScanning.getClient(this);

        buttonSaveItem.setOnClickListener(view -> saveItem());

        buttonScanBarcode.setOnClickListener(view -> barcodeScanner.startScan()
                .addOnSuccessListener(barcode -> {
                    String barcodeValue = barcode.getRawValue();
                    if (barcodeValue != null) {
                        editItemBarcode.setText(barcodeValue);
                    }
                })
                .addOnCanceledListener(() ->
                        Toast.makeText(this, "Scan canceled", Toast.LENGTH_SHORT).show())
                .addOnFailureListener(e ->
                        Toast.makeText(this, "Unable to scan barcode", Toast.LENGTH_SHORT).show()));

        // Cancel closes this screen without changing the database.
        buttonCancelAddItem.setOnClickListener(view -> finish());
    }

    // Validates the user input and saves a new inventory item to SQLite.
    private void saveItem() {
        String itemName = editItemName.getText().toString().trim();
        String brand = editItemBrand.getText().toString().trim();
        String supplierName = editItemSupplier.getText().toString().trim();
        String quantityText = editItemQuantity.getText().toString().trim();
        String barcode = editItemBarcode.getText().toString().trim();
        String category = spinnerItemCategory.getSelectedItem().toString();
        String thresholdText = editItemReorderThreshold.getText().toString().trim();

        if (!InputValidator.isValidItemName(itemName)) {
            editItemName.setError("Enter an item name");
            editItemName.requestFocus();
            return;
        }

        if (spinnerItemCategory.getSelectedItemPosition() == 0) {
            Toast.makeText(
                    this,
                    "Please select a product category",
                    Toast.LENGTH_SHORT
            ).show();
            return;
        }

        if (quantityText.isEmpty()) {
            editItemQuantity.setError("Enter a quantity");
            editItemQuantity.requestFocus();
            return;
        }

        Integer quantity = InputValidator.parseQuantity(quantityText);

        if (quantity == null) {
            editItemQuantity.setError("Enter a valid non-negative quantity");
            editItemQuantity.requestFocus();
            return;
        }

        Integer reorderThreshold = null;

        if (!thresholdText.isEmpty()) {
            reorderThreshold = InputValidator.parseQuantity(thresholdText);

            if (reorderThreshold == null) {
                editItemReorderThreshold.setError(
                        "Enter a valid non-negative threshold"
                );
                editItemReorderThreshold.requestFocus();
                return;
            }
        }

        boolean itemAdded = databaseHelper.addInventoryItemV2(
                itemName,
                barcode,
                category,
                quantity,
                reorderThreshold,
                brand,
                supplierName
        );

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