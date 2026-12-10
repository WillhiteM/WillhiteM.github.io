package com.example.mattwillhite_inventoryapp;

import java.security.SecureRandom;
import java.security.MessageDigest;
import java.security.GeneralSecurityException;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import android.util.Base64;

public final class PasswordUtils {

    private static final String ALGORITHM = "PBKDF2WithHmacSHA256";
    private static final int ITERATIONS = 600000;
    private static final int SALT_LENGTH = 16;
    private static final int KEY_LENGTH = 256;

    // Prevent unnecessary instances of this utility class.
    private PasswordUtils() {
    }

    // Generates a unique random salt for each password.
    private static byte[] generateSalt() {
        SecureRandom random = new SecureRandom();
        byte[] salt = new byte[SALT_LENGTH];
        random.nextBytes(salt);
        return salt;
    }

    // Derives a secure hash from the password and salt.
    private static byte[] deriveHash(
            String password,
            byte[] salt,
            int iterations) {

        PBEKeySpec spec = new PBEKeySpec(
                password.toCharArray(),
                salt,
                iterations,
                KEY_LENGTH
        );

        try {
            SecretKeyFactory factory =
                    SecretKeyFactory.getInstance(ALGORITHM);

            return factory.generateSecret(spec).getEncoded();

        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(
                    "Password hashing failed", e
            );

        } finally {
            spec.clearPassword();
        }
    }

    // Creates a salted password hash for database storage.
    public static String hashPassword(String password) {

        if (password == null || password.isEmpty()) {
            throw new IllegalArgumentException(
                    "Password cannot be empty"
            );
        }

        byte[] salt = generateSalt();

        byte[] hash = deriveHash(
                password,
                salt,
                ITERATIONS
        );

        return "PBKDF2_SHA256" + "$" +
                ITERATIONS + "$" +
                Base64.encodeToString(salt, Base64.NO_WRAP) + "$" +
                Base64.encodeToString(hash, Base64.NO_WRAP);
    }

    // Verifies a supplied password against its stored hash.
    public static boolean verifyPassword(
            String password,
            String storedPassword) {

        if (password == null || storedPassword == null) {
            return false;
        }

        try {
            String[] parts = storedPassword.split("\\$", -1);

            if (parts.length != 4 ||
                    !parts[0].equals("PBKDF2_SHA256")) {
                return false;
            }

            int iterations = Integer.parseInt(parts[1]);

            if (iterations < ITERATIONS ||
                    iterations > 2000000) {
                return false;
            }

            byte[] salt = Base64.decode(
                    parts[2],
                    Base64.NO_WRAP
            );

            byte[] storedHash = Base64.decode(
                    parts[3],
                    Base64.NO_WRAP
            );

            if (salt.length != SALT_LENGTH ||
                    storedHash.length != KEY_LENGTH / 8) {
                return false;
            }

            byte[] calculatedHash = deriveHash(
                    password,
                    salt,
                    iterations
            );

            return MessageDigest.isEqual(
                    storedHash,
                    calculatedHash
            );

        } catch (IllegalArgumentException e) {
            return false;
        }
    }
}