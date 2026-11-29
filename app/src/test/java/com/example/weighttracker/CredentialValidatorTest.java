package com.example.weighttracker;

import org.junit.Test;

import static org.junit.Assert.assertTrue;
import static org.junit.Assert.assertFalse;

/**
 * Unit tests for credential validation.
 * Covers valid inputs, invalid inputs, null values,
 * and password length boundary conditions.
 */
public class CredentialValidatorTest {

    // Username validation tests

    @Test
    public void username_valid_returnsTrue() {
        assertTrue(CredentialValidator
                .isUsernameValid("testUser"));
    }

    @Test
    public void username_empty_returnsFalse() {
        assertFalse(CredentialValidator
                .isUsernameValid(""));
    }

    @Test
    public void username_whitespace_returnsFalse() {
        assertFalse(CredentialValidator
                .isUsernameValid("   "));
    }

    @Test
    public void username_null_returnsFalse() {
        assertFalse(CredentialValidator
                .isUsernameValid(null));
    }

    // Password presence tests

    @Test
    public void passwordPresent_valid_returnsTrue() {
        assertTrue(CredentialValidator
                .isPasswordPresent("password123"));
    }

    @Test
    public void passwordPresent_empty_returnsFalse() {
        assertFalse(CredentialValidator
                .isPasswordPresent(""));
    }

    @Test
    public void passwordPresent_null_returnsFalse() {
        assertFalse(CredentialValidator
                .isPasswordPresent(null));
    }

    @Test
    public void password_null_returnsFalse() {
        assertFalse(CredentialValidator
                .isPasswordPresent(null));
    }

    // Password length boundary tests

    @Test
    public void password_severCharacters_returnsFalse() {
        assertFalse(CredentialValidator
                .isPasswordValid("1234567"));
    }

    @Test
    public void password_eightCharacters_returnsTrue() {
        assertTrue(CredentialValidator
                .isPasswordValid("12345678"));
    }

    @Test
    public void password_nineCharacters_returnsTrue() {
        assertTrue(CredentialValidator
                .isPasswordValid("123456789"));
    }

    @Test
    public void password_empty_returnsFalse() {
        assertFalse(CredentialValidator
                .isPasswordValid(""));
    }

    // Combined credential validation tests

    @Test
    public void credentials_bothPresent_returnsTrue() {
        assertTrue(CredentialValidator
                .areCredentialsPresent(
                        "testUser", "password123"));
    }

    @Test
    public void credentials_missingUsername_returnsFalse() {
        assertFalse(CredentialValidator
                .areCredentialsPresent(
                        "", "password123"));
    }

    @Test
    public void credentials_missingPassword_returnsFalse() {
        assertFalse(CredentialValidator
                .areCredentialsPresent(
                        "testUser", ""));
    }

    @Test
    public void credentials_bothNull_returnsFalse() {
        assertFalse(CredentialValidator
                .areCredentialsPresent(null, null));
    }

    @Test
    public void credentials_shortPasswordStillPresent() {
        assertTrue(CredentialValidator
                .areCredentialsPresent(
                        "testUser", "abc"));
    }
}
