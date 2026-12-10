package com.example.mattwillhite_inventoryapp;

public final class SessionManager {

    private static long currentUserId = -1;
    private static String currentUsername = null;

    // Prevent instances of the session manager.
    private SessionManager() {
    }

    // Establishes a session after successful authentication.
    public static void startSession(long userId, String username) {

        if (userId <= 0 ||
                username == null ||
                username.trim().isEmpty()) {

            throw new IllegalArgumentException(
                    "Invalid user session information"
            );
        }

        currentUserId = userId;
        currentUsername = username;
    }

    // Determines whether a user is currently authenticated.
    public static boolean isLoggedIn() {
        return currentUserId > 0 &&
                currentUsername != null;
    }

    // Retrieves the authenticated user's database ID.
    public static long getCurrentUserId() {
        return currentUserId;
    }

    // Retrieves the authenticated user's username.
    public static String getCurrentUsername() {
        return currentUsername;
    }

    // Clears the current session during logout.
    public static void clearSession() {
        currentUserId = -1;
        currentUsername = null;
    }
}