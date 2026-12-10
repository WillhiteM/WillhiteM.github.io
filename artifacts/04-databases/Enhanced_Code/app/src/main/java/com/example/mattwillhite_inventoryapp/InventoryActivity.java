package com.example.mattwillhite_inventoryapp;

import android.Manifest;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.os.Bundle;
import android.telephony.SmsManager;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.TableLayout;
import android.widget.TableRow;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

public class InventoryActivity extends AuthenticatedActivity {

    private static final String PREFS_NAME = "inventory_preferences";
    private static final String KEY_PHONE_NUMBER = "phone_number";

    private Button buttonAddItem;
    private Button buttonAll;
    private Button buttonLowStock;
    private Button buttonOutOfStock;
    private EditText editSearchInventory;
    private FrameLayout settingsContainer;
    private TableLayout tableInventory;

    private DatabaseHelper databaseHelper;

    private String currentSearchText = "";
    private String currentFilter = "ALL";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // Prevent access without an authenticated session.
        if (!SessionManager.isLoggedIn()) {
            returnToLogin();
            return;
        }
        setContentView(R.layout.activity_inventory);

        // Connect the activity to the Inventory screen controls.
        buttonAddItem = findViewById(R.id.buttonAddItem);
        Button buttonBatchUpdate = findViewById(R.id.buttonBatchUpdate);

        buttonBatchUpdate.setOnClickListener(view -> {
            Intent intent = new Intent(
                    InventoryActivity.this,
                    BatchUpdateActivity.class
            );
            startActivity(intent);
        });
        // Opens the restock recommendations screen.
        Button buttonRestockRecommendations =
                findViewById(R.id.buttonRestockRecommendations);

        // Opens the transaction history screen.
        Button buttonTransactionHistory =
                findViewById(R.id.buttonTransactionHistory);

        buttonTransactionHistory.setOnClickListener(v -> {
            Intent intent = new Intent(
                    InventoryActivity.this,
                    TransactionHistoryActivity.class
            );

            startActivity(intent);
        });

        buttonRestockRecommendations.setOnClickListener(view -> {
            Intent intent = new Intent(
                    InventoryActivity.this,
                    RestockRecommendationsActivity.class
            );
            startActivity(intent);
        });
        buttonAll = findViewById(R.id.buttonAll);
        buttonLowStock = findViewById(R.id.buttonLowStock);
        buttonOutOfStock = findViewById(R.id.buttonOutOfStock);
        editSearchInventory = findViewById(R.id.editSearchInventory);
        settingsContainer = findViewById(R.id.settingsContainer);
        tableInventory = findViewById(R.id.tableInventory);

        databaseHelper = new DatabaseHelper(this);

        // Opens the Add Item screen.
        buttonAddItem.setOnClickListener(view -> {
            Intent intent = new Intent(
                    InventoryActivity.this,
                    AddItemActivity.class
            );
            startActivity(intent);
        });

        // Opens the SMS notification settings screen.
        settingsContainer.setOnClickListener(view -> {
            Intent intent = new Intent(
                    InventoryActivity.this,
                    SettingsActivity.class
            );
            startActivity(intent);
        });

        // Displays all inventory items.
        buttonAll.setOnClickListener(view -> {
            currentFilter = "ALL";
            updateFilterButtons();
            loadInventoryItems();
        });

        // Displays items with quantities between 1 and the low-stock threshold.
        buttonLowStock.setOnClickListener(view -> {
            currentFilter = "LOW";
            updateFilterButtons();
            loadInventoryItems();
        });

        // Displays only items with a quantity of zero.
        buttonOutOfStock.setOnClickListener(view -> {
            currentFilter = "OUT";
            updateFilterButtons();
            loadInventoryItems();
        });

        // Filters inventory items as the user types in the search field.
        editSearchInventory.addTextChangedListener(new TextWatcher() {

            @Override
            public void beforeTextChanged(
                    CharSequence s,
                    int start,
                    int count,
                    int after) {
            }

            @Override
            public void onTextChanged(
                    CharSequence s,
                    int start,
                    int before,
                    int count) {

                currentSearchText =
                        s.toString().trim().toLowerCase();

                loadInventoryItems();
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        updateFilterButtons();
        loadInventoryItems();
    }

    // Refreshes inventory whenever the user returns to this screen.
    @Override
    protected void onResume() {
        super.onResume();

        if (isFinishing() || !SessionManager.isLoggedIn()) {
            return;
        }
        loadInventoryItems();
    }

    // Loads inventory items from SQLite and applies the active search and filter.
    private void loadInventoryItems() {

        // Remove generated rows while keeping the table header.
        while (tableInventory.getChildCount() > 1) {
            tableInventory.removeViewAt(1);
        }

        try (Cursor cursor = databaseHelper.getAllInventoryItems()) {

            int idIndex = cursor.getColumnIndexOrThrow("id");
            int nameIndex = cursor.getColumnIndexOrThrow("item_name");
            int quantityIndex = cursor.getColumnIndexOrThrow("quantity");
            int categoryIndex = cursor.getColumnIndexOrThrow("category");
            int thresholdIndex = cursor.getColumnIndexOrThrow("reorder_threshold");
            int brandIndex = cursor.getColumnIndexOrThrow("brand");
            int supplierIndex = cursor.getColumnIndexOrThrow("supplier_name");
            int barcodeIndex = cursor.getColumnIndexOrThrow("barcode");

            while (cursor.moveToNext()) {

                int itemId = cursor.getInt(idIndex);
                String itemName = cursor.getString(nameIndex);
                int quantity = cursor.getInt(quantityIndex);
                String category = cursor.getString(categoryIndex);

                String brand = cursor.isNull(brandIndex)
                        ? "" : cursor.getString(brandIndex);

                String supplier = cursor.isNull(supplierIndex)
                        ? "" : cursor.getString(supplierIndex);

                String barcode = cursor.isNull(barcodeIndex)
                        ? "" : cursor.getString(barcodeIndex);

                Integer reorderThreshold = cursor.isNull(thresholdIndex)
                        ? null : cursor.getInt(thresholdIndex);

                // Search across product and supplier information.
                boolean matchesSearch =
                        itemName.toLowerCase().contains(currentSearchText) ||
                                category.toLowerCase().contains(currentSearchText) ||
                                brand.toLowerCase().contains(currentSearchText) ||
                                supplier.toLowerCase().contains(currentSearchText) ||
                                barcode.toLowerCase().contains(currentSearchText);

                boolean matchesFilter;

                switch (currentFilter) {
                    case "LOW":
                        matchesFilter =
                                reorderThreshold != null &&
                                        quantity > 0 &&
                                        quantity <= reorderThreshold;
                        break;

                    case "OUT":
                        matchesFilter = quantity == 0;
                        break;

                    case "ALL":
                    default:
                        matchesFilter = true;
                        break;
                }

                if (matchesSearch && matchesFilter) {
                    addInventoryRow(
                            itemId,
                            itemName,
                            category,
                            quantity,
                            reorderThreshold,
                            brand,
                            supplier
                    );
                }
            }
        }
    }

    // Updates the visual state of the inventory filter buttons.
    private void updateFilterButtons() {

        buttonAll.setBackgroundTintList(
                getColorStateList(
                        currentFilter.equals("ALL")
                                ? R.color.inventoryBlue
                                : R.color.inventoryGray
                )
        );

        buttonLowStock.setBackgroundTintList(
                getColorStateList(
                        currentFilter.equals("LOW")
                                ? R.color.inventoryBlue
                                : R.color.inventoryGray
                )
        );

        buttonOutOfStock.setBackgroundTintList(
                getColorStateList(
                        currentFilter.equals("OUT")
                                ? R.color.inventoryBlue
                                : R.color.inventoryGray
                )
        );

        buttonAll.setTextColor(
                getColor(
                        currentFilter.equals("ALL")
                                ? R.color.white
                                : R.color.black
                )
        );

        buttonLowStock.setTextColor(
                getColor(
                        currentFilter.equals("LOW")
                                ? R.color.white
                                : R.color.black
                )
        );

        buttonOutOfStock.setTextColor(
                getColor(
                        currentFilter.equals("OUT")
                                ? R.color.white
                                : R.color.black
                )
        );
    }

    // Creates one dynamic inventory row using data retrieved from SQLite.
    private void addInventoryRow(
            int itemId,
            String itemName,
            String category,
            int quantity,
            Integer reorderThreshold,
            String brand,
            String supplier) {

        TableRow row = new TableRow(this);
        row.setMinimumHeight(dpToPx(64));
        row.setGravity(Gravity.CENTER_VERTICAL);

        // Item name cell
        TextView itemView = new TextView(this);

        TableRow.LayoutParams itemParams =
                new TableRow.LayoutParams(
                        0,
                        TableRow.LayoutParams.WRAP_CONTENT,
                        1f
                );

        itemView.setLayoutParams(itemParams);
        itemView.setMinimumHeight(dpToPx(64));
        itemView.setGravity(Gravity.CENTER_VERTICAL);

        itemView.setPadding(
                dpToPx(12),
                dpToPx(8),
                dpToPx(8),
                dpToPx(8)
        );

// Build the product details using available information.
        StringBuilder itemDetails = new StringBuilder(category);

        if (brand != null && !brand.trim().isEmpty()) {
            itemDetails.append("\nBrand: ").append(brand);
        }

        if (supplier != null && !supplier.trim().isEmpty()) {
            itemDetails.append("\nSupplier: ").append(supplier);
        }

        android.text.SpannableString itemText =
                new android.text.SpannableString(
                        itemName + "\n" + itemDetails
                );

        itemText.setSpan(
                new android.text.style.RelativeSizeSpan(0.8f),
                itemName.length() + 1,
                itemText.length(),
                android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
        );

        itemText.setSpan(
                new android.text.style.ForegroundColorSpan(
                        getColor(android.R.color.darker_gray)
                ),
                itemName.length() + 1,
                itemText.length(),
                android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
        );

        itemView.setText(itemText);
        itemView.setTextSize(16);
        itemView.setTextColor(getColor(R.color.black));
        itemView.setBackgroundResource(R.drawable.table_cell_border);

        // Opens the editing screen for the selected inventory item.
        itemView.setOnClickListener(view -> {

            Intent intent = new Intent(
                    InventoryActivity.this,
                    EditItemActivity.class
            );

            intent.putExtra("inventory_id", itemId);

            startActivity(intent);
        });

        // Quantity cell
        TextView quantityView = new TextView(this);

        quantityView.setLayoutParams(
                new TableRow.LayoutParams(
                        dpToPx(60),
                        TableRow.LayoutParams.MATCH_PARENT
                )
        );

        quantityView.setGravity(Gravity.CENTER);
        quantityView.setText(String.valueOf(quantity));
        quantityView.setTextSize(16);
        quantityView.setBackgroundResource(R.drawable.table_cell_border);

        quantityView.setOnClickListener(view ->
                showUpdateQuantityDialog(
                        itemId,
                        itemName,
                        quantity,
                        reorderThreshold
                )
        );

        if (quantity == 0) {
            quantityView.setTextColor(
                    getColor(R.color.outOfStock)
            );
        } else if (reorderThreshold != null &&
                quantity <= reorderThreshold) {
            quantityView.setTextColor(
                    getColor(R.color.lowStock)
            );
        } else {
            quantityView.setTextColor(
                    getColor(R.color.black)
            );
        }

        // Delete action
        ImageButton deleteButton = new ImageButton(this);

        deleteButton.setLayoutParams(
                new TableRow.LayoutParams(
                        dpToPx(70),
                        TableRow.LayoutParams.MATCH_PARENT
                )
        );

        deleteButton.setBackgroundResource(
                R.drawable.table_cell_border
        );
        deleteButton.setImageResource(R.drawable.ic_delete);
        deleteButton.setColorFilter(
                getColor(R.color.outOfStock)
        );
        deleteButton.setPadding(
                dpToPx(8),
                dpToPx(8),
                dpToPx(8),
                dpToPx(8)
        );
        deleteButton.setScaleType(
                ImageButton.ScaleType.CENTER_INSIDE
        );
        deleteButton.setContentDescription(
                "Delete " + itemName
        );

        deleteButton.setOnClickListener(view -> {

            new AlertDialog.Builder(InventoryActivity.this)
                    .setTitle("Delete Inventory Item")
                    .setMessage("Are you sure you want to delete " + itemName + "?")
                    .setPositiveButton("Delete", (dialog, which) -> {

                        boolean deleted =
                                databaseHelper.deleteInventoryItem(itemId);

                        if (deleted) {
                            Toast.makeText(
                                    InventoryActivity.this,
                                    "Item deleted",
                                    Toast.LENGTH_SHORT
                            ).show();

                            loadInventoryItems();

                        } else {
                            Toast.makeText(
                                    InventoryActivity.this,
                                    "Unable to delete item. It may have inventory transaction history.",
                                    Toast.LENGTH_LONG
                            ).show();
                        }
                    })
                    .setNegativeButton("Cancel", null)
                    .show();
        });

        row.addView(itemView);
        row.addView(quantityView);
        row.addView(deleteButton);

        tableInventory.addView(row);
    }

    // Prompts the user to enter and save a new quantity for an item.
    private void showUpdateQuantityDialog(
            int itemId,
            String itemName,
            int currentQuantity,
            Integer reorderThreshold) {

        EditText quantityInput = new EditText(this);

        quantityInput.setInputType(
                InputType.TYPE_CLASS_NUMBER
        );
        quantityInput.setText(
                String.valueOf(currentQuantity)
        );
        quantityInput.setSelectAllOnFocus(true);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Update " + itemName)
                .setMessage("Enter the new quantity:")
                .setView(quantityInput)
                .setPositiveButton("Update", null)
                .setNegativeButton("Cancel", null)
                .create();

        dialog.setOnShowListener(dialogInterface ->
                dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                        .setOnClickListener(view -> {

                            String quantityText =
                                    quantityInput
                                            .getText()
                                            .toString()
                                            .trim();

                            if (quantityText.isEmpty()) {
                                quantityInput.setError(
                                        "Enter a quantity"
                                );
                                return;
                            }

                            Integer newQuantity = InputValidator.parseQuantity(quantityText);

                            if (newQuantity == null) {
                                quantityInput.setError(
                                        "Enter a valid non-negative quantity"
                                );
                                return;
                            }

                            boolean updated =
                                    databaseHelper
                                            .updateInventoryQuantity(
                                                    itemId,
                                                    newQuantity
                                            );

                            if (updated) {
                                Toast.makeText(
                                        InventoryActivity.this,
                                        "Quantity updated",
                                        Toast.LENGTH_SHORT
                                ).show();

                                if (reorderThreshold != null &&
                                        currentQuantity > reorderThreshold &&
                                        newQuantity <= reorderThreshold) {
                                    sendLowStockAlert(
                                            itemName,
                                            newQuantity,
                                            reorderThreshold
                                    );
                                }

                                loadInventoryItems();
                                dialog.dismiss();

                            } else {
                                Toast.makeText(
                                        InventoryActivity.this,
                                        "Unable to update quantity",
                                        Toast.LENGTH_SHORT
                                ).show();
                            }
                        })
        );

        dialog.show();
    }

    // Sends an SMS alert when an item reaches the low-stock threshold.
    private void sendLowStockAlert(
            String itemName,
            int quantity,
            Integer reorderThreshold) {

        if (reorderThreshold == null || quantity > reorderThreshold) {
            return;
        }

        if (ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.SEND_SMS
        ) != PackageManager.PERMISSION_GRANTED) {
            return;
        }

        SharedPreferences sharedPreferences =
                getSharedPreferences(
                        PREFS_NAME,
                        MODE_PRIVATE
                );

        String phoneNumber =
                sharedPreferences.getString(
                        KEY_PHONE_NUMBER,
                        ""
                );

        if (phoneNumber.isEmpty()) {
            return;
        }

        String message =
                "Inventory Alert: " +
                        itemName +
                        " is low on stock. Current quantity: " +
                        quantity +
                        ".";

        try {
            SmsManager smsManager =
                    SmsManager.getDefault();

            smsManager.sendTextMessage(
                    phoneNumber,
                    null,
                    message,
                    null,
                    null
            );

            Toast.makeText(
                    this,
                    "Low-stock SMS alert sent",
                    Toast.LENGTH_SHORT
            ).show();

        } catch (Exception e) {
            Toast.makeText(
                    this,
                    "Unable to send SMS alert",
                    Toast.LENGTH_SHORT
            ).show();
        }
    }

    // Converts density-independent pixels to screen pixels.
    private int dpToPx(int dp) {
        float density =
                getResources()
                        .getDisplayMetrics()
                        .density;

        return Math.round(dp * density);
    }
}