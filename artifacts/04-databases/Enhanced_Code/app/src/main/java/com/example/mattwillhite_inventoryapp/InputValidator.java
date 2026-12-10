
package com.example.mattwillhite_inventoryapp;

public final class InputValidator {

    private InputValidator() {
        // Utility class; no instances needed.
    }

    public static boolean isValidUsername(String username) {
        return username != null && !username.trim().isEmpty();
    }

    public static boolean isValidPassword(String password) {
        return password != null && !password.isEmpty();
    }

    public static boolean isValidItemName(String itemName) {
        return itemName != null && !itemName.trim().isEmpty();
    }

    public static Integer parseQuantity(String quantity) {
        if (quantity == null || quantity.trim().isEmpty()) {
            return null;
        }

        try {
            int parsedQuantity = Integer.parseInt(quantity.trim());
            return parsedQuantity >= 0 ? parsedQuantity : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
