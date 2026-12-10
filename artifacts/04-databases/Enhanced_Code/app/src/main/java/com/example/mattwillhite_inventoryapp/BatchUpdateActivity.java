
package com.example.mattwillhite_inventoryapp;

import android.app.AlertDialog;
import android.database.Cursor;
import android.os.Bundle;
import android.text.InputType;
import android.content.Intent;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;
import com.google.mlkit.vision.codescanner.GmsBarcodeScanner;
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning;

import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;

public class BatchUpdateActivity extends AuthenticatedActivity {

    private Spinner spinnerBatchProduct;
    private Spinner spinnerBatchAction;
    private EditText editBatchQuantity;
    private Button buttonAddToBatch;
    private LinearLayout layoutPendingChanges;
    private Button buttonApplyBatch;

    private DatabaseHelper databaseHelper;
    private GmsBarcodeScanner barcodeScanner;
    private final ArrayList<Integer> inventoryIds = new ArrayList<>();
    private final ArrayList<String> productNames = new ArrayList<>();
    private final ArrayList<String> productBarcodes = new ArrayList<>();

    private final ArrayList<DatabaseHelper.BatchStockChange> pendingChanges =
            new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // Prevent access without an authenticated session.
        if (!SessionManager.isLoggedIn()) {
            returnToLogin();
            return;
        }
        setContentView(R.layout.activity_batch_update);

        spinnerBatchProduct = findViewById(R.id.spinnerBatchProduct);
        spinnerBatchAction = findViewById(R.id.spinnerBatchAction);
        editBatchQuantity = findViewById(R.id.editBatchQuantity);
        buttonAddToBatch = findViewById(R.id.buttonAddToBatch);
        layoutPendingChanges = findViewById(R.id.layoutPendingChanges);
        buttonApplyBatch = findViewById(R.id.buttonApplyBatch);

        databaseHelper = new DatabaseHelper(this);

        // Initialize the barcode scanner.
        barcodeScanner = GmsBarcodeScanning.getClient(this);

        Button buttonScanBatchBarcode =
                findViewById(R.id.buttonScanBatchBarcode);

        buttonScanBatchBarcode.setOnClickListener(view ->
                barcodeScanner.startScan()
                        .addOnSuccessListener(barcode -> {
                            String barcodeValue = barcode.getRawValue();

                            if (barcodeValue != null && !barcodeValue.trim().isEmpty()) {

                                boolean productFound = false;

                                for (int i = 0; i < productBarcodes.size(); i++) {

                                    String storedBarcode = productBarcodes.get(i);

                                    if (storedBarcode != null
                                            && storedBarcode.equals(barcodeValue.trim())) {

                                        // Select the matching inventory product.
                                        spinnerBatchProduct.setSelection(i);

                                        Toast.makeText(
                                                this,
                                                "Product found: " + productNames.get(i),
                                                Toast.LENGTH_LONG
                                        ).show();

                                        productFound = true;
                                        break;
                                    }
                                }

                                if (!productFound) {
                                    new AlertDialog.Builder(this)
                                            .setTitle("Product Not Found")
                                            .setMessage(
                                                    "No inventory product matches barcode:\n"
                                                            + barcodeValue
                                                            + "\n\nWould you like to add this product?"
                                            )
                                            .setNegativeButton("Cancel", null)
                                            .setPositiveButton("Add Product", (dialog, which) -> {
                                                Intent intent = new Intent(
                                                        BatchUpdateActivity.this,
                                                        AddItemActivity.class
                                                );

                                                intent.putExtra("scanned_barcode", barcodeValue);
                                                startActivity(intent);
                                            })
                                            .show();
                                }
                            }
                        })
                        .addOnCanceledListener(() ->
                                Toast.makeText(
                                        this,
                                        "Scan canceled",
                                        Toast.LENGTH_SHORT
                                ).show())
                        .addOnFailureListener(e ->
                                Toast.makeText(
                                        this,
                                        "Unable to scan barcode",
                                        Toast.LENGTH_SHORT
                                ).show())
        );

        loadBatchProducts();

        ArrayAdapter<String> actionAdapter = new ArrayAdapter<>(
                this,
                android.R.layout.simple_spinner_item,
                new String[]{"Add Stock", "Remove Stock"}
        );

        actionAdapter.setDropDownViewResource(
                android.R.layout.simple_spinner_dropdown_item
        );

        spinnerBatchAction.setAdapter(actionAdapter);

        buttonAddToBatch.setOnClickListener(view -> addPendingChange());

        buttonApplyBatch.setOnClickListener(view -> reviewBatch());

        Button cancelButton = new Button(this);
        cancelButton.setText("Cancel Batch");
        cancelButton.setAllCaps(false);
        cancelButton.setOnClickListener(view -> confirmExit());

        // Place the Cancel button below the Apply button.
        if (buttonApplyBatch.getParent() instanceof LinearLayout) {
            LinearLayout parent = (LinearLayout) buttonApplyBatch.getParent();
            int index = parent.indexOfChild(buttonApplyBatch);
            parent.addView(cancelButton, index + 1);
        }

        getOnBackPressedDispatcher().addCallback(
                new OnBackPressedCallback(true) {
                    @Override
                    public void handleOnBackPressed() {
                        confirmExit();
                    }
                }
        );

        refreshPendingChanges();
    }

    private void loadBatchProducts() {
        inventoryIds.clear();
        productNames.clear();
        productBarcodes.clear();

        try (Cursor cursor = databaseHelper.getAllInventoryItems()) {
            int idIndex = cursor.getColumnIndexOrThrow("id");
            int nameIndex = cursor.getColumnIndexOrThrow("item_name");
            int categoryIndex = cursor.getColumnIndexOrThrow("category");
            int quantityIndex = cursor.getColumnIndexOrThrow("quantity");
            int barcodeIndex = cursor.getColumnIndexOrThrow("barcode");

            while (cursor.moveToNext()) {
                inventoryIds.add(cursor.getInt(idIndex));
                productBarcodes.add(cursor.getString(barcodeIndex));

                productNames.add(
                        cursor.getString(nameIndex)
                                + " ("
                                + cursor.getString(categoryIndex)
                                + ") - Qty: "
                                + cursor.getInt(quantityIndex)
                );
            }
        }

        ArrayAdapter<String> adapter = new ArrayAdapter<>(
                this,
                android.R.layout.simple_spinner_item,
                productNames
        );

        adapter.setDropDownViewResource(
                android.R.layout.simple_spinner_dropdown_item
        );

        spinnerBatchProduct.setAdapter(adapter);
    }

    private void addPendingChange() {
        int position = spinnerBatchProduct.getSelectedItemPosition();

        if (position < 0 || position >= inventoryIds.size()) {
            Toast.makeText(this, "Select a product", Toast.LENGTH_SHORT).show();
            return;
        }

        Integer quantity = parseQuantity(editBatchQuantity);

        if (quantity == null) {
            return;
        }

        int change = spinnerBatchAction.getSelectedItemPosition() == 1
                ? -quantity
                : quantity;

        pendingChanges.add(
                new DatabaseHelper.BatchStockChange(
                        inventoryIds.get(position),
                        change
                )
        );

        editBatchQuantity.setText("");
        refreshPendingChanges();
    }

    private Integer parseQuantity(EditText field) {
        String value = field.getText().toString().trim();

        try {
            int quantity = Integer.parseInt(value);

            if (quantity <= 0) {
                field.setError("Quantity must be greater than zero");
                return null;
            }

            return quantity;

        } catch (NumberFormatException e) {
            field.setError("Enter a valid quantity");
            return null;
        }
    }

    private void refreshPendingChanges() {
        layoutPendingChanges.removeAllViews();

        if (pendingChanges.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText("No pending changes");
            empty.setPadding(12, 20, 12, 20);
            layoutPendingChanges.addView(empty);
            return;
        }

        int padding = (int) (12 * getResources().getDisplayMetrics().density);
        int spacing = (int) (8 * getResources().getDisplayMetrics().density);

        for (int i = 0; i < pendingChanges.size(); i++) {
            final int index = i;
            DatabaseHelper.BatchStockChange change = pendingChanges.get(i);

            // Container for each pending change.
            LinearLayout itemLayout = new LinearLayout(this);
            itemLayout.setOrientation(LinearLayout.VERTICAL);
            itemLayout.setPadding(padding, padding, padding, padding);
            itemLayout.setBackgroundColor(0xFFF1F3F5);

            LinearLayout.LayoutParams itemParams =
                    new LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT
                    );
            itemParams.bottomMargin = spacing;

            // Product name.
            TextView productText = new TextView(this);
            productText.setText(getProductName(change.inventoryId));
            productText.setTextSize(16);
            productText.setTextColor(0xFF222222);
            productText.setTypeface(null, android.graphics.Typeface.BOLD);
            itemLayout.addView(productText);

            // Quantity and action buttons on one row.
            LinearLayout actionRow = new LinearLayout(this);
            actionRow.setOrientation(LinearLayout.HORIZONTAL);
            actionRow.setGravity(android.view.Gravity.CENTER_VERTICAL);

            TextView quantityText = new TextView(this);
            quantityText.setText(
                    (change.quantityChange > 0 ? "+" : "")
                            + change.quantityChange + " units"
            );
            quantityText.setTextSize(15);
            quantityText.setTextColor(
                    change.quantityChange > 0
                            ? 0xFF237A45
                            : 0xFFB3261E
            );

            actionRow.addView(
                    quantityText,
                    new LinearLayout.LayoutParams(
                            0,
                            LinearLayout.LayoutParams.WRAP_CONTENT,
                            1
                    )
            );

            Button editButton = new Button(this);
            editButton.setText("Edit");
            editButton.setTextSize(12);
            editButton.setAllCaps(false);
            editButton.setMinWidth(0);
            editButton.setMinimumWidth(0);
            editButton.setOnClickListener(view -> editPendingChange(index));

            Button removeButton = new Button(this);
            removeButton.setText("Remove");
            removeButton.setTextSize(12);
            removeButton.setAllCaps(false);
            removeButton.setMinWidth(0);
            removeButton.setMinimumWidth(0);
            removeButton.setOnClickListener(view -> {
                pendingChanges.remove(index);
                refreshPendingChanges();
            });

            actionRow.addView(editButton);
            actionRow.addView(removeButton);

            itemLayout.addView(actionRow);
            layoutPendingChanges.addView(itemLayout, itemParams);
        }
    }

    private String getProductName(int inventoryId) {
        int position = inventoryIds.indexOf(inventoryId);

        if (position >= 0) {
            return productNames.get(position);
        }

        return "Inventory ID: " + inventoryId;
    }

    private void editPendingChange(int index) {
        DatabaseHelper.BatchStockChange original = pendingChanges.get(index);

        LinearLayout dialogLayout = new LinearLayout(this);
        dialogLayout.setOrientation(LinearLayout.VERTICAL);
        dialogLayout.setPadding(40, 20, 40, 10);

        Spinner actionSpinner = new Spinner(this);

        ArrayAdapter<String> adapter = new ArrayAdapter<>(
                this,
                android.R.layout.simple_spinner_item,
                new String[]{"Add Stock", "Remove Stock"}
        );

        adapter.setDropDownViewResource(
                android.R.layout.simple_spinner_dropdown_item
        );

        actionSpinner.setAdapter(adapter);
        actionSpinner.setSelection(original.quantityChange < 0 ? 1 : 0);

        EditText quantityField = new EditText(this);
        quantityField.setInputType(InputType.TYPE_CLASS_NUMBER);
        quantityField.setHint("Quantity");
        quantityField.setText(
                String.valueOf(Math.abs((long) original.quantityChange))
        );

        dialogLayout.addView(actionSpinner);
        dialogLayout.addView(quantityField);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Edit Pending Change")
                .setMessage(getProductName(original.inventoryId))
                .setView(dialogLayout)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Save", null)
                .create();

        dialog.setOnShowListener(ignored ->
                dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                        .setOnClickListener(view -> {
                            Integer quantity = parseQuantity(quantityField);

                            if (quantity == null) {
                                return;
                            }

                            int newChange = actionSpinner.getSelectedItemPosition() == 1
                                    ? -quantity
                                    : quantity;

                            pendingChanges.set(
                                    index,
                                    new DatabaseHelper.BatchStockChange(
                                            original.inventoryId,
                                            newChange
                                    )
                            );

                            refreshPendingChanges();
                            dialog.dismiss();
                        })
        );

        dialog.show();
    }

    private ArrayList<DatabaseHelper.BatchStockChange> consolidateChanges() {
        Map<Integer, Long> totals = new LinkedHashMap<>();

        for (DatabaseHelper.BatchStockChange change : pendingChanges) {
            long current = totals.containsKey(change.inventoryId)
                    ? totals.get(change.inventoryId)
                    : 0L;

            totals.put(
                    change.inventoryId,
                    current + change.quantityChange
            );
        }

        ArrayList<DatabaseHelper.BatchStockChange> consolidated =
                new ArrayList<>();

        for (Map.Entry<Integer, Long> entry : totals.entrySet()) {
            long total = entry.getValue();

            if (total == 0) {
                continue;
            }

            if (total > Integer.MAX_VALUE || total < Integer.MIN_VALUE) {
                throw new IllegalArgumentException(
                        "Batch quantity exceeds the supported range"
                );
            }

            consolidated.add(
                    new DatabaseHelper.BatchStockChange(
                            entry.getKey(),
                            (int) total
                    )
            );
        }

        return consolidated;
    }

    private void reviewBatch() {
        if (pendingChanges.isEmpty()) {
            Toast.makeText(this, "No pending changes", Toast.LENGTH_SHORT).show();
            return;
        }

        ArrayList<DatabaseHelper.BatchStockChange> consolidated;

        try {
            consolidated = consolidateChanges();
        } catch (IllegalArgumentException e) {
            new AlertDialog.Builder(this)
                    .setTitle("Invalid Batch")
                    .setMessage(e.getMessage())
                    .setPositiveButton("OK", null)
                    .show();
            return;
        }

        if (consolidated.isEmpty()) {
            new AlertDialog.Builder(this)
                    .setTitle("No Net Changes")
                    .setMessage("Your changes cancel each other out. Nothing will be updated.")
                    .setPositiveButton("OK", null)
                    .show();
            return;
        }

        // Check available stock before confirming the batch.
        try (Cursor cursor = databaseHelper.getAllInventoryItems()) {

            int idIndex = cursor.getColumnIndexOrThrow("id");
            int quantityIndex = cursor.getColumnIndexOrThrow("quantity");

            while (cursor.moveToNext()) {
                int inventoryId = cursor.getInt(idIndex);
                int availableQuantity = cursor.getInt(quantityIndex);

                for (DatabaseHelper.BatchStockChange change : consolidated) {

                    if (change.inventoryId == inventoryId) {

                        long newQuantity =
                                (long) availableQuantity + change.quantityChange;

                        if (newQuantity < 0) {
                            new AlertDialog.Builder(this)
                                    .setTitle("Insufficient Stock")
                                    .setMessage(
                                            getProductName(inventoryId)
                                                    + "\n\nAvailable: "
                                                    + availableQuantity
                                                    + "\nRequested removal: "
                                                    + Math.abs((long) change.quantityChange)
                                                    + "\n\nEdit the pending change before applying."
                                    )
                                    .setPositiveButton("OK", null)
                                    .show();

                            return;
                        }
                    }
                }
            }
        }

        StringBuilder summary = new StringBuilder();

        for (DatabaseHelper.BatchStockChange change : consolidated) {
            summary.append(getProductName(change.inventoryId))
                    .append("\n")
                    .append(change.quantityChange > 0 ? "ADD " : "REMOVE ")
                    .append(Math.abs((long) change.quantityChange))
                    .append(" units\n\n");
        }

        new AlertDialog.Builder(this)
                .setTitle("Confirm Batch Update")
                .setMessage(summary.toString())
                .setNegativeButton("Keep Editing", null)
                .setPositiveButton("Apply Batch", (dialog, which) ->
                        applyBatch(consolidated))
                .show();
    }

    private void applyBatch(
            ArrayList<DatabaseHelper.BatchStockChange> consolidated
    ) {
        boolean success;

        try {
            success = databaseHelper.applyBatchStockChanges(consolidated);
        } catch (Exception e) {
            android.util.Log.e(
                    "BatchUpdateActivity",
                    "Batch update failed",
                    e
            );
            success = false;
        }

        if (success) {
            pendingChanges.clear();

            Toast.makeText(
                    this,
                    "Batch inventory update successful!",
                    Toast.LENGTH_LONG
            ).show();

            // Return to Inventory, which refreshes when resumed.
            finish();

        } else {
            new AlertDialog.Builder(this)
                    .setTitle("Batch Update Failed")
                    .setMessage(
                            "The batch could not be applied. No inventory changes were saved.\n\n" +
                                    "Review the pending changes and try again."
                    )
                    .setPositiveButton("OK", null)
                    .show();
        }
    }

    private void confirmExit() {
        if (pendingChanges.isEmpty()) {
            finish();
            return;
        }

        new AlertDialog.Builder(this)
                .setTitle("Discard Pending Changes?")
                .setMessage("You have " + pendingChanges.size()
                        + " pending changes that have not been applied.")
                .setNegativeButton("Keep Editing", null)
                .setPositiveButton("Discard & Exit", (dialog, which) -> finish())
                .show();
    }

    @Override
    protected void onResume() {
        super.onResume();

        // Prevent inventory access after the session has ended.
        if (isFinishing() || !SessionManager.isLoggedIn()) {
            return;
        }

        if (databaseHelper != null && spinnerBatchProduct != null) {

            // Remember the currently selected inventory item.
            int selectedPosition = spinnerBatchProduct.getSelectedItemPosition();
            int selectedInventoryId = -1;

            if (selectedPosition >= 0
                    && selectedPosition < inventoryIds.size()) {
                selectedInventoryId = inventoryIds.get(selectedPosition);
            }

            // Refresh the product list.
            loadBatchProducts();

            // Restore the selection after refreshing.
            for (int i = 0; i < inventoryIds.size(); i++) {
                if (inventoryIds.get(i) == selectedInventoryId) {
                    spinnerBatchProduct.setSelection(i);
                    break;
                }
            }
        }
    }
}
