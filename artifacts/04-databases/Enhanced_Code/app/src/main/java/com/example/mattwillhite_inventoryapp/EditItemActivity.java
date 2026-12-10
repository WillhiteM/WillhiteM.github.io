package com.example.mattwillhite_inventoryapp;

import android.database.Cursor;
import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.mlkit.vision.codescanner.GmsBarcodeScanner;
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning;

public class EditItemActivity extends AuthenticatedActivity {

    private EditText editProductName;
    private EditText editProductBrand;
    private EditText editProductSupplier;
    private EditText editProductBarcode;
    private EditText editProductReorderThreshold;
    private TextView textEditItemCategory;

    private DatabaseHelper databaseHelper;
    private GmsBarcodeScanner barcodeScanner;

    private int itemId;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // Prevent access without an authenticated session.
        if (!SessionManager.isLoggedIn()) {
            returnToLogin();
            return;
        }
        setContentView(R.layout.activity_edit_item);

        // Connect the activity to the editing screen controls.
        editProductName = findViewById(R.id.editProductName);
        editProductBrand = findViewById(R.id.editProductBrand);
        editProductSupplier = findViewById(R.id.editProductSupplier);
        editProductBarcode = findViewById(R.id.editProductBarcode);
        editProductReorderThreshold =
                findViewById(R.id.editProductReorderThreshold);

        textEditItemCategory =
                findViewById(R.id.textEditItemCategory);

        Button buttonSaveItemChanges =
                findViewById(R.id.buttonSaveItemChanges);

        Button buttonCancelEditItem =
                findViewById(R.id.buttonCancelEditItem);

        Button buttonScanEditBarcode =
                findViewById(R.id.buttonScanEditBarcode);

        databaseHelper = new DatabaseHelper(this);
        barcodeScanner = GmsBarcodeScanning.getClient(this);

        // Retrieve the selected inventory record ID.
        itemId = getIntent().getIntExtra("inventory_id", -1);

        if (itemId <= 0) {
            Toast.makeText(
                    this,
                    "Invalid inventory item",
                    Toast.LENGTH_SHORT
            ).show();

            finish();
            return;
        }

        // Populate the fields with existing database information.
        if (!loadItemDetails()) {
            Toast.makeText(
                    this,
                    "Inventory item not found",
                    Toast.LENGTH_SHORT
            ).show();

            finish();
            return;
        }

        // Save changes to the selected inventory record.
        buttonSaveItemChanges.setOnClickListener(
                view -> saveChanges()
        );

        // Return without saving any changes.
        buttonCancelEditItem.setOnClickListener(
                view -> finish()
        );

        // Scan a replacement barcode.
        buttonScanEditBarcode.setOnClickListener(view ->
                barcodeScanner.startScan()
                        .addOnSuccessListener(barcode -> {

                            String scannedValue = barcode.getRawValue();

                            if (scannedValue != null) {
                                editProductBarcode.setText(scannedValue);
                            }
                        })
                        .addOnCanceledListener(() ->
                                Toast.makeText(
                                        this,
                                        "Scan canceled",
                                        Toast.LENGTH_SHORT
                                ).show()
                        )
                        .addOnFailureListener(error ->
                                Toast.makeText(
                                        this,
                                        "Unable to scan barcode",
                                        Toast.LENGTH_SHORT
                                ).show()
                        )
        );
    }

    // Retrieves the selected item's current information.
    private boolean loadItemDetails() {

        try (Cursor cursor =
                     databaseHelper.getInventoryItemById(itemId)) {

            // Verify that the requested inventory record exists.
            if (!cursor.moveToFirst()) {
                return false;
            }

            int nameIndex = cursor.getColumnIndexOrThrow("item_name");
            int brandIndex = cursor.getColumnIndexOrThrow("brand");
            int supplierIndex = cursor.getColumnIndexOrThrow("supplier_name");
            int barcodeIndex = cursor.getColumnIndexOrThrow("barcode");
            int categoryIndex = cursor.getColumnIndexOrThrow("category");
            int thresholdIndex = cursor.getColumnIndexOrThrow("reorder_threshold");

            // Populate the existing product information.
            editProductName.setText(
                    cursor.getString(nameIndex)
            );

            editProductBrand.setText(
                    cursor.isNull(brandIndex)
                            ? ""
                            : cursor.getString(brandIndex)
            );

            editProductSupplier.setText(
                    cursor.isNull(supplierIndex)
                            ? ""
                            : cursor.getString(supplierIndex)
            );

            editProductBarcode.setText(
                    cursor.isNull(barcodeIndex)
                            ? ""
                            : cursor.getString(barcodeIndex)
            );

            editProductReorderThreshold.setText(
                    cursor.isNull(thresholdIndex)
                            ? ""
                            : String.valueOf(
                            cursor.getInt(thresholdIndex)
                    )
            );

            textEditItemCategory.setText(
                    "Category: " + cursor.getString(categoryIndex)
            );

            return true;
        }
    }

    // Validates and saves updated product information.
    private void saveChanges() {

        String itemName =
                editProductName.getText().toString().trim();

        String brand =
                editProductBrand.getText().toString().trim();

        String supplierName =
                editProductSupplier.getText().toString().trim();

        String barcode =
                editProductBarcode.getText().toString().trim();

        String thresholdText =
                editProductReorderThreshold
                        .getText()
                        .toString()
                        .trim();

        // Validate the required product name.
        if (!InputValidator.isValidItemName(itemName)) {

            editProductName.setError(
                    "Enter a valid product name"
            );

            editProductName.requestFocus();
            return;
        }

        // Validate the optional reorder threshold.
        Integer reorderThreshold = null;

        if (!thresholdText.isEmpty()) {

            reorderThreshold =
                    InputValidator.parseQuantity(thresholdText);

            if (reorderThreshold == null) {

                editProductReorderThreshold.setError(
                        "Enter a valid non-negative quantity"
                );

                editProductReorderThreshold.requestFocus();
                return;
            }
        }

        // Save product and inventory details in one transaction.
        boolean updated =
                databaseHelper.updateInventoryDetails(
                        itemId,
                        itemName,
                        barcode,
                        brand,
                        supplierName,
                        reorderThreshold
                );

        if (updated) {

            Toast.makeText(
                    this,
                    "Item updated",
                    Toast.LENGTH_SHORT
            ).show();

            finish();

        } else {

            Toast.makeText(
                    this,
                    "Unable to save changes. Check for duplicate product information.",
                    Toast.LENGTH_LONG
            ).show();
        }
    }
}