package com.example.mattwillhite_inventoryapp;

import android.app.DatePickerDialog;
import android.content.res.ColorStateList;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.core.content.ContextCompat;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;
import java.util.TreeMap;

public class TransactionHistoryActivity extends AuthenticatedActivity {

    private DatabaseHelper databaseHelper;

    private EditText editSearchTransactions;
    private Spinner spinnerTransactionUser;
    private Spinner spinnerTransactionDate;

    private Button buttonAllTransactions;
    private Button buttonAddedTransactions;
    private Button buttonRemovedTransactions;

    private TextView textTransactionCount;
    private LinearLayout layoutTransactions;

    private String currentType = "ALL";

    private final ArrayList<Long> userFilterIds = new ArrayList<>();

    private long customStartDate = 0;
    private long customEndDate = Long.MAX_VALUE;

    private final SimpleDateFormat dateFormat =
            new SimpleDateFormat(
                    "MMM d, yyyy 'at' h:mm a",
                    Locale.getDefault()
            );

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Prevent access without an authenticated session.
        if (!SessionManager.isLoggedIn()) {
            returnToLogin();
            return;
        }

        setContentView(R.layout.activity_transaction_history);

        databaseHelper = new DatabaseHelper(this);

        // Connect the screen controls.
        editSearchTransactions =
                findViewById(R.id.editSearchTransactions);

        spinnerTransactionUser =
                findViewById(R.id.spinnerTransactionUser);

        spinnerTransactionDate =
                findViewById(R.id.spinnerTransactionDate);

        buttonAllTransactions =
                findViewById(R.id.buttonAllTransactions);

        buttonAddedTransactions =
                findViewById(R.id.buttonAddedTransactions);

        buttonRemovedTransactions =
                findViewById(R.id.buttonRemovedTransactions);

        textTransactionCount =
                findViewById(R.id.textTransactionCount);

        layoutTransactions =
                findViewById(R.id.layoutTransactions);

        Button buttonBackToInventory =
                findViewById(R.id.buttonBackToInventory);

        setupUserFilter();
        setupDateFilter();

        // Configure transaction type filters.
        buttonAllTransactions.setOnClickListener(view -> {
            currentType = "ALL";
            updateFilterButtons();
            loadTransactions();
        });

        buttonAddedTransactions.setOnClickListener(view -> {
            currentType = "ADD";
            updateFilterButtons();
            loadTransactions();
        });

        buttonRemovedTransactions.setOnClickListener(view -> {
            currentType = "REMOVE";
            updateFilterButtons();
            loadTransactions();
        });

        // Refresh results whenever the search text changes.
        editSearchTransactions.addTextChangedListener(
                new TextWatcher() {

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

                        loadTransactions();
                    }

                    @Override
                    public void afterTextChanged(Editable s) {
                    }
                }
        );

        buttonBackToInventory.setOnClickListener(
                view -> finish()
        );

        updateFilterButtons();
        loadTransactions();
    }

    // Builds the user filter from recorded transaction history.
    private void setupUserFilter() {

        TreeMap<String, Long> users =
                new TreeMap<>(String.CASE_INSENSITIVE_ORDER
                        .thenComparing(String::compareTo));

        boolean hasUnknownUsers = false;

        try (Cursor cursor =
                     databaseHelper.getTransactionHistory()) {

            int userIdColumn =
                    cursor.getColumnIndexOrThrow("user_id");

            int usernameColumn =
                    cursor.getColumnIndexOrThrow("performed_by");

            while (cursor.moveToNext()) {

                if (cursor.isNull(userIdColumn)) {
                    hasUnknownUsers = true;
                } else {

                    users.put(
                            cursor.getString(usernameColumn),
                            cursor.getLong(userIdColumn)
                    );
                }
            }
        }

        ArrayList<String> userOptions = new ArrayList<>();

        userOptions.add("All Users");
        userFilterIds.add(-1L);

        for (String username : users.keySet()) {

            userOptions.add(username);
            userFilterIds.add(users.get(username));
        }

        if (hasUnknownUsers) {
            userOptions.add("Unknown (legacy)");
            userFilterIds.add(-2L);
        }

        ArrayAdapter<String> adapter =
                new ArrayAdapter<>(
                        this,
                        android.R.layout.simple_spinner_item,
                        userOptions
                );

        adapter.setDropDownViewResource(
                android.R.layout.simple_spinner_dropdown_item
        );

        spinnerTransactionUser.setAdapter(adapter);

        spinnerTransactionUser.setOnItemSelectedListener(
                new AdapterView.OnItemSelectedListener() {

                    @Override
                    public void onItemSelected(
                            AdapterView<?> parent,
                            View view,
                            int position,
                            long id) {

                        loadTransactions();
                    }

                    @Override
                    public void onNothingSelected(
                            AdapterView<?> parent) {
                    }
                }
        );
    }

    // Configures the available transaction date filters.
    private void setupDateFilter() {

        String[] dateOptions = {
                "All Dates",
                "Today",
                "Last 7 Days",
                "Last 30 Days",
                "Last 90 Days",
                "Custom Range"
        };

        ArrayAdapter<String> adapter =
                new ArrayAdapter<>(
                        this,
                        android.R.layout.simple_spinner_item,
                        dateOptions
                );

        adapter.setDropDownViewResource(
                android.R.layout.simple_spinner_dropdown_item
        );

        spinnerTransactionDate.setAdapter(adapter);

        spinnerTransactionDate.setOnItemSelectedListener(
                new AdapterView.OnItemSelectedListener() {

                    @Override
                    public void onItemSelected(
                            AdapterView<?> parent,
                            View view,
                            int position,
                            long id) {

                        if (position == 5) {
                            selectCustomStartDate();
                        } else {
                            loadTransactions();
                        }
                    }

                    @Override
                    public void onNothingSelected(
                            AdapterView<?> parent) {
                    }
                }
        );
    }

    // Allows the user to select a custom starting date.
    private void selectCustomStartDate() {

        Calendar today = Calendar.getInstance();

        DatePickerDialog dialog = new DatePickerDialog(
                this,
                (view, year, month, day) -> {

                    Calendar start = Calendar.getInstance();

                    start.clear();
                    start.set(year, month, day, 0, 0, 0);

                    customStartDate = start.getTimeInMillis();

                    selectCustomEndDate();
                },
                today.get(Calendar.YEAR),
                today.get(Calendar.MONTH),
                today.get(Calendar.DAY_OF_MONTH)
        );

        dialog.setTitle("Select Start Date");

        dialog.getDatePicker().setMaxDate(
                System.currentTimeMillis()
        );

        dialog.setOnCancelListener(
                view -> spinnerTransactionDate.setSelection(0)
        );

        dialog.show();
    }

    // Allows the user to select a custom ending date.
    private void selectCustomEndDate() {

        Calendar today = Calendar.getInstance();

        DatePickerDialog dialog = new DatePickerDialog(
                this,
                (view, year, month, day) -> {

                    Calendar end = Calendar.getInstance();

                    end.clear();
                    end.set(year, month, day, 23, 59, 59);
                    end.set(Calendar.MILLISECOND, 999);

                    customEndDate = end.getTimeInMillis();

                    if (customEndDate < customStartDate) {

                        Toast.makeText(
                                this,
                                "End date cannot precede start date",
                                Toast.LENGTH_SHORT
                        ).show();

                        spinnerTransactionDate.setSelection(0);
                        return;
                    }

                    loadTransactions();
                },
                today.get(Calendar.YEAR),
                today.get(Calendar.MONTH),
                today.get(Calendar.DAY_OF_MONTH)
        );

        dialog.setTitle("Select End Date");

        dialog.getDatePicker().setMinDate(customStartDate);

        dialog.getDatePicker().setMaxDate(
                System.currentTimeMillis()
        );

        dialog.setOnCancelListener(
                view -> spinnerTransactionDate.setSelection(0)
        );

        dialog.show();
    }

    // Determines whether a transaction matches the selected date filter.
    private boolean matchesDateFilter(long transactionDate) {

        int selectedDate =
                spinnerTransactionDate.getSelectedItemPosition();

        if (selectedDate <= 0) {
            return true;
        }

        if (selectedDate == 5) {

            return transactionDate >= customStartDate &&
                    transactionDate <= customEndDate;
        }

        Calendar cutoff = Calendar.getInstance();

        cutoff.set(Calendar.HOUR_OF_DAY, 0);
        cutoff.set(Calendar.MINUTE, 0);
        cutoff.set(Calendar.SECOND, 0);
        cutoff.set(Calendar.MILLISECOND, 0);

        switch (selectedDate) {

            case 2:
                cutoff.add(Calendar.DAY_OF_YEAR, -6);
                break;

            case 3:
                cutoff.add(Calendar.DAY_OF_YEAR, -29);
                break;

            case 4:
                cutoff.add(Calendar.DAY_OF_YEAR, -89);
                break;
        }

        return transactionDate >= cutoff.getTimeInMillis() &&
                transactionDate <= System.currentTimeMillis();
    }

    // Updates the appearance of the transaction type buttons.
    private void updateFilterButtons() {

        styleFilterButton(
                buttonAllTransactions,
                currentType.equals("ALL")
        );

        styleFilterButton(
                buttonAddedTransactions,
                currentType.equals("ADD")
        );

        styleFilterButton(
                buttonRemovedTransactions,
                currentType.equals("REMOVE")
        );
    }

    private void styleFilterButton(
            Button button,
            boolean selected) {

        int backgroundColor = ContextCompat.getColor(
                this,
                selected
                        ? R.color.inventoryBlue
                        : R.color.inventoryGray
        );

        button.setBackgroundTintList(
                ColorStateList.valueOf(backgroundColor)
        );

        button.setTextColor(
                selected ? Color.WHITE : Color.BLACK
        );
    }

    // Retrieves and filters the transaction history.
    private void loadTransactions() {

        if (!SessionManager.isLoggedIn()) {
            returnToLogin();
            return;
        }

        layoutTransactions.removeAllViews();

        String searchText =
                editSearchTransactions.getText()
                        .toString()
                        .trim()
                        .toLowerCase(Locale.ROOT);

        int selectedUser =
                spinnerTransactionUser.getSelectedItemPosition();

        long selectedUserId = -1;

        if (selectedUser >= 0 &&
                selectedUser < userFilterIds.size()) {

            selectedUserId = userFilterIds.get(selectedUser);
        }

        int transactionCount = 0;

        try (Cursor cursor =
                     databaseHelper.getTransactionHistory()) {

            while (cursor.moveToNext()) {

                String productName = cursor.getString(
                        cursor.getColumnIndexOrThrow("product_name")
                );

                String category = cursor.getString(
                        cursor.getColumnIndexOrThrow("category")
                );

                String barcode = cursor.getString(
                        cursor.getColumnIndexOrThrow("barcode")
                );

                String transactionType = cursor.getString(
                        cursor.getColumnIndexOrThrow("transaction_type")
                );

                int quantity = cursor.getInt(
                        cursor.getColumnIndexOrThrow("quantity")
                );

                long transactionDate = cursor.getLong(
                        cursor.getColumnIndexOrThrow("transaction_date")
                );

                String username = cursor.getString(
                        cursor.getColumnIndexOrThrow("performed_by")
                );

                int userIdColumn =
                        cursor.getColumnIndexOrThrow("user_id");

                boolean unknownUser =
                        cursor.isNull(userIdColumn);

                long transactionUserId = unknownUser
                        ? -2
                        : cursor.getLong(userIdColumn);

                // Apply the transaction type filter.
                if (!currentType.equals("ALL") &&
                        !currentType.equals(transactionType)) {
                    continue;
                }

                // Apply the selected user filter.
                if (selectedUserId != -1 &&
                        selectedUserId != transactionUserId) {
                    continue;
                }

                // Apply the selected date filter.
                if (!matchesDateFilter(transactionDate)) {
                    continue;
                }

                // Search product, category, barcode, and username.
                String searchableText =
                        productName + " " +
                                category + " " +
                                (barcode == null ? "" : barcode) + " " +
                                username;

                if (!searchableText.toLowerCase(Locale.ROOT)
                        .contains(searchText)) {
                    continue;
                }

                addTransactionCard(
                        productName,
                        category,
                        transactionType,
                        quantity,
                        transactionDate,
                        username
                );

                transactionCount++;
            }
        }

        textTransactionCount.setText(
                transactionCount +
                        (transactionCount == 1
                                ? " transaction"
                                : " transactions")
        );

        if (transactionCount == 0) {

            TextView emptyMessage = new TextView(this);

            emptyMessage.setText(
                    "No matching transactions found."
            );

            emptyMessage.setTextSize(16);
            emptyMessage.setGravity(Gravity.CENTER);
            emptyMessage.setPadding(
                    0, dpToPx(24), 0, dpToPx(24)
            );

            layoutTransactions.addView(emptyMessage);
        }
    }

    // Creates a read-only card for an individual stock transaction.
    private void addTransactionCard(
            String productName,
            String category,
            String transactionType,
            int quantity,
            long transactionDate,
            String username) {

        LinearLayout card = new LinearLayout(this);

        card.setOrientation(LinearLayout.VERTICAL);

        card.setPadding(
                dpToPx(12),
                dpToPx(12),
                dpToPx(12),
                dpToPx(12)
        );

        LinearLayout.LayoutParams cardParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );

        cardParams.setMargins(
                0, 0, 0, dpToPx(12)
        );

        card.setLayoutParams(cardParams);

        GradientDrawable background = new GradientDrawable();

        background.setColor(Color.WHITE);
        background.setCornerRadius(dpToPx(8));

        background.setStroke(
                dpToPx(1),
                Color.parseColor("#D0D0D0")
        );

        card.setBackground(background);

        // Display the product name and stock change.
        LinearLayout header = new LinearLayout(this);

        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);

        TextView productView = new TextView(this);

        productView.setText(productName);
        productView.setTextSize(16);
        productView.setTextColor(Color.BLACK);
        productView.setTypeface(null, Typeface.BOLD);

        productView.setLayoutParams(
                new LinearLayout.LayoutParams(
                        0,
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        1
                )
        );

        TextView quantityView = new TextView(this);

        quantityView.setTextSize(22);
        quantityView.setTypeface(null, Typeface.BOLD);
        quantityView.setPadding(dpToPx(8), 0, 0, 0);

        if (transactionType.equals("ADD") ||
                transactionType.equals("TRANSFER_IN")) {

            quantityView.setText("+" + quantity);
            quantityView.setTextColor(
                    Color.parseColor("#2E7D32")
            );

        } else if (transactionType.equals("REMOVE") ||
                transactionType.equals("TRANSFER_OUT")) {

            quantityView.setText("-" + quantity);
            quantityView.setTextColor(
                    Color.parseColor("#B3261E")
            );

        } else {

            quantityView.setText(String.valueOf(quantity));
            quantityView.setTextColor(Color.BLACK);
        }

        header.addView(productView);
        header.addView(quantityView);

        card.addView(header);

        // Display additional transaction information.
        addDetailText(card, "Category: " + category);

        addDetailText(
                card,
                "Type: " + transactionType.replace('_', ' ')
        );

        addDetailText(card, "Performed by: " + username);

        addDetailText(
                card,
                dateFormat.format(new Date(transactionDate))
        );

        layoutTransactions.addView(card);
    }

    // Creates consistently formatted transaction details.
    private void addDetailText(
            LinearLayout parent,
            String text) {

        TextView detail = new TextView(this);

        detail.setText(text);
        detail.setTextSize(14);
        detail.setTextColor(Color.parseColor("#555555"));
        detail.setPadding(0, dpToPx(4), 0, 0);

        parent.addView(detail);
    }

    private int dpToPx(int dp) {

        return Math.round(
                dp * getResources()
                        .getDisplayMetrics().density
        );
    }
}