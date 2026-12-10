
package com.example.mattwillhite_inventoryapp;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class ExampleUnitTest {

    // Verify average usage over the 30-day analysis period.
    @Test
    public void averageDailyUsage_calculatesCorrectly() {
        assertEquals(
                1.5,
                DatabaseHelper.calculateAverageDailyUsage(45),
                0.001
        );
    }

    @Test
    public void averageDailyUsage_handlesZeroUsage() {
        assertEquals(
                0.0,
                DatabaseHelper.calculateAverageDailyUsage(0),
                0.001
        );
    }

    // Verify the reorder point formula.
    @Test
    public void reorderPoint_calculatesCorrectly() {
        assertEquals(
                19.0,
                DatabaseHelper.calculateReorderPoint(2.0, 7, 5),
                0.001
        );
    }

    @Test
    public void reorderPoint_handlesZeroSafetyStock() {
        assertEquals(
                14.0,
                DatabaseHelper.calculateReorderPoint(2.0, 7, 0),
                0.001
        );
    }

    // Verify estimated days remaining.
    @Test
    public void daysRemaining_calculatesCorrectly() {
        assertEquals(
                6.0,
                DatabaseHelper.calculateDaysRemaining(12, 2.0),
                0.001
        );
    }

    @Test
    public void daysRemaining_handlesZeroUsage() {
        assertTrue(
                Double.isInfinite(
                        DatabaseHelper.calculateDaysRemaining(12, 0.0)
                )
        );
    }

    // Verify recommended purchase quantities.
    @Test
    public void recommendedQuantity_calculatesShortage() {
        assertEquals(
                11,
                DatabaseHelper.calculateRecommendedQuantity(8, 19.0)
        );
    }

    @Test
    public void recommendedQuantity_roundsUp() {
        assertEquals(
                3,
                DatabaseHelper.calculateRecommendedQuantity(2, 4.9)
        );
    }

    @Test
    public void recommendedQuantity_handlesSufficientStock() {
        assertEquals(
                0,
                DatabaseHelper.calculateRecommendedQuantity(20, 19.0)
        );
    }

    @Test
    public void recommendedQuantity_handlesOutOfStock() {
        assertEquals(
                1,
                DatabaseHelper.calculateRecommendedQuantity(0, 0.0)
        );
    }
}
