
package com.example.weighttracker;

/**
 * Provides reusable validation methods for user credentials.
 * Independent of Android UI and database components.
 */
public final class CredentialValidator {

    public static final int MIN_PASSWORD_LENGTH = 8;

    // Prevent instantiation of this utility class.
    private CredentialValidator() {
    }

    /**
     * Determines whether a username is present.
     */
    public static boolean isUsernameValid(String username) {
        return username != null
                && !username.trim().isEmpty();
    }

    /**
     * Determines whether a password is present.
     */
    public static boolean isPasswordPresent(String password) {
        return password != null
                && !password.isEmpty();
    }

    /**
     * Checks whether a password meets registration requirements.
     */
    public static boolean isPasswordValid(String password) {
        return isPasswordPresent(password)
                && password.length() >= MIN_PASSWORD_LENGTH;
    }

    /**
     * Checks whether both credential fields are populated.
     */
    public static boolean areCredentialsPresent(
            String username, String password) {

        return isUsernameValid(username)
                && isPasswordPresent(password);
    }
}
