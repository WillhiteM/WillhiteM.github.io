
package com.example.mattwillhite_inventoryapp;

import android.os.Bundle;
import android.graphics.Typeface;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import java.util.ArrayList;
import java.util.Locale;

public class RestockRecommendationsActivity extends AuthenticatedActivity {

    private DatabaseHelper databaseHelper;
    private EditText editSupplyRunDays;
    private EditText editSafetyStock;
    private TextView textRecommendationSummary;
    private LinearLayout layoutRecommendations;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // Prevent access without an authenticated session.
        if (!SessionManager.isLoggedIn()) {
            returnToLogin();
            return;
        }
        setContentView(R.layout.activity_restock_recommendations);

        // Return to the existing inventory screen.
        Button buttonBackToInventory =
                findViewById(R.id.buttonBackToInventory);

        buttonBackToInventory.setOnClickListener(v -> finish());

        databaseHelper = new DatabaseHelper(this);

        editSupplyRunDays = findViewById(R.id.editSupplyRunDays);
        editSafetyStock = findViewById(R.id.editSafetyStock);
        textRecommendationSummary =
                findViewById(R.id.textRecommendationSummary);
        layoutRecommendations =
                findViewById(R.id.layoutRecommendations);

        Button buttonGenerate =
                findViewById(R.id.buttonGenerateRecommendations);

        buttonGenerate.setOnClickListener(view ->
                generateRecommendations());
    }

    private void generateRecommendations() {
        Integer supplyRunDays = InputValidator.parseQuantity(
                editSupplyRunDays.getText().toString().trim()
        );

        Integer safetyStock = InputValidator.parseQuantity(
                editSafetyStock.getText().toString().trim()
        );

        if (supplyRunDays == null) {
            editSupplyRunDays.setError("Enter a valid number of days");
            return;
        }

        if (safetyStock == null) {
            editSafetyStock.setError("Enter a valid safety stock quantity");
            return;
        }

        ArrayList<DatabaseHelper.ReorderRecommendation> recommendations =
                databaseHelper.getReorderRecommendations(
                        supplyRunDays,
                        safetyStock
                );

        layoutRecommendations.removeAllViews();

        if (recommendations.isEmpty()) {
            textRecommendationSummary.setText(
                    "No products currently need restocking."
            );
            return;
        }

        textRecommendationSummary.setText(
                recommendations.size() + " products need attention."
        );

        for (DatabaseHelper.ReorderRecommendation item : recommendations) {
            addRecommendationView(item);
        }
    }

    private void addRecommendationView(
            DatabaseHelper.ReorderRecommendation item) {

        TextView recommendationView = new TextView(this);

        String daysRemaining;

        if (Double.isInfinite(item.daysRemaining)) {
            daysRemaining = "Unknown (no recorded usage)";
        } else {
            daysRemaining = String.format(
                    Locale.US,
                    "%.1f days",
                    item.daysRemaining
            );
        }

        String recommendationText =
                item.productName + "\n" +
                        "Current Stock: " + item.currentQuantity + "\n" +
                        "Average Daily Usage: " +
                        String.format(Locale.US, "%.2f", item.averageDailyUsage) +
                        "\n" +
                        "Reorder Point: " +
                        String.format(Locale.US, "%.1f", item.reorderPoint) +
                        "\n" +
                        "Days Remaining: " + daysRemaining + "\n" +
                        "Recommended Purchase: " + item.recommendedQuantity;

        recommendationView.setText(recommendationText);
        recommendationView.setTextSize(15);
        recommendationView.setTextColor(getColor(R.color.black));
        recommendationView.setPadding(24, 20, 24, 20);
        recommendationView.setBackgroundResource(
                R.drawable.table_cell_border
        );

        if (item.currentQuantity == 0) {
            recommendationView.setTypeface(null, Typeface.BOLD);
        }

        LinearLayout.LayoutParams params =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );

        params.setMargins(0, 0, 0, 12);
        layoutRecommendations.addView(recommendationView, params);
    }
}
