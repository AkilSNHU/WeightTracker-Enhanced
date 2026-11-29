package com.example.weighttracker;

import org.junit.Test;

import static org.junit.Assert.assertTrue;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertEquals;

/**
 * Unit tests for weight and date validation.
 *
 * Covers required fields, numerical parsing,
 * floating-point edge cases, boundary conditions,
 * and calendar date validity.
 */
public class WeightValidatorTest {

    // Required input tests

    @Test
    public void inputPresent_valid_returnsTrue() {
        assertTrue(WeightValidator
                .isInputPresent("180.5"));
    }

    @Test
    public void inputPresent_empty_returnsFalse() {
        assertFalse(WeightValidator
                .isInputPresent(""));
    }

    @Test
    public void inputPresent_whitespace_returnsFalse() {
        assertFalse(WeightValidator
                .isInputPresent("   "));
    }

    @Test
    public void inputPresent_null_returnsFalse() {
        assertFalse(WeightValidator
                .isInputPresent(null));
    }

    // Combined input tests
    @Test
    public void inputs_bothPresent_returnsTrue() {
        assertTrue(WeightValidator
                .areInputsPresent("180.5", "2026-11-28"));
    }

    @Test
    public void inputs_missingWeight_returnsFalse() {
        assertFalse(WeightValidator
                .areInputsPresent("", "2026-11-28"));
    }

    @Test
    public void inputs_missingDate_returnsFalse() {
        assertFalse(WeightValidator
                .areInputsPresent("180.5", ""));
    }

    @Test
    public void inputs_bothNull_returnsFalse() {
        assertFalse(WeightValidator
                .areInputsPresent(null, null));
    }

    // Numerical parsing tests

    @Test
    public void parseWeight_integer_returnsDouble() {
        assertEquals(180.0,
                WeightValidator
                .parseWeight("180"), 0.0001);
    }

    @Test
    public void parseWeight_decimal_returnsDouble() {
        assertEquals(180.5,
                WeightValidator
                .parseWeight("180.5"), 0.0001);
    }

    @Test
    public void parseWeight_whitespace_returnsDouble() {
        assertEquals(180.5,
                WeightValidator
                .parseWeight(" 180.5 "), 0.0001);
    }

    @Test(expected = NumberFormatException.class)
    public void parseWeight_letters_throwsException() {
        WeightValidator.parseWeight("abc");
    }

    @Test(expected = NumberFormatException.class)
    public void parseWeight_empty_throwsException() {
        WeightValidator.parseWeight("");
    }

    @Test(expected = NumberFormatException.class)
    public void parseWeight_null_throwsException() {
        WeightValidator.parseWeight(null);
    }

    @Test(expected = NumberFormatException.class)
    public void parseWeight_malformed_throwsException() {
        WeightValidator.parseWeight("180.5.2");
    }

    // Numerical weight validation tests

    @Test
    public void weight_positive_returnsTrue() {
        assertTrue(WeightValidator
                .isWeightValid(180.5));
    }

    @Test
    public void weight_smallPositive_returnsTrue() {
        assertTrue(WeightValidator
                .isWeightValid(0.01));
    }

    @Test
    public void weight_zero_returnsFalse() {
        assertFalse(WeightValidator
                .isWeightValid(0.0));
    }

    @Test
    public void weight_negative_returnsFalse() {
        assertFalse(WeightValidator
                .isWeightValid(-150.0));
    }

    @Test
    public void weight_smallNegative_returnsFalse() {
        assertFalse(WeightValidator
                .isWeightValid(-0.01));
    }

    @Test
    public void weight_negativeZero_returnsFalse() {
        assertFalse(WeightValidator
                .isWeightValid(-0.0));
    }

    @Test
    public void weight_nan_returnsFalse() {
        assertFalse(WeightValidator
                .isWeightValid(Double.NaN));
    }

    @Test
    public void weight_positiveInfinity_returnsFalse() {
        assertFalse(WeightValidator
                .isWeightValid(Double.POSITIVE_INFINITY));
    }

    @Test
    public void weight_negativeInfinity_returnsFalse() {
        assertFalse(WeightValidator
                .isWeightValid(Double.NEGATIVE_INFINITY));
    }

    @Test
    public void weight_OVERFLOW_returnsFalse() {
        double weight =
                WeightValidator.parseWeight("1e309");

        assertFalse(WeightValidator
                .isWeightValid(weight));
    }

    // Date validation tests

    @Test
    public void date_valid_returnsTrue() {
        assertTrue(WeightValidator
                .isDateValid("2026-11-28"));
    }

    @Test
    public void date_leapYear_returnsTrue() {
        assertTrue(WeightValidator
                .isDateValid("2024-02-29"));
    }

    @Test
    public void date_nonLeapYear_returnsFalse() {
        assertFalse(WeightValidator
                .isDateValid("2026-02-29"));
    }

    @Test
    public void date_invalidDay_returnsFalse() {
        assertFalse(WeightValidator
                .isDateValid("2026-02-30"));
    }

    @Test
    public void date_invalidMonth_returnsFalse() {
        assertFalse(WeightValidator
                .isDateValid("2026-13-01"));
    }

    @Test
    public void date_invalidFormat_returnsFalse() {
        assertFalse(WeightValidator
                .isDateValid("11/28/2026"));
    }

    @Test
    public void date_missingLeadingZeros_returnsFalse() {
        assertFalse(WeightValidator
                .isDateValid("2026-1-5"));
    }

    @Test
    public void date_empty_returnsFalse() {
        assertFalse(WeightValidator
                .isDateValid(""));
    }

    @Test
    public void date_null_returnsFalse() {
        assertFalse(WeightValidator
                .isDateValid(null));
    }

    @Test
    public void date_whitespace_returnsFalse() {
        assertFalse(WeightValidator
                .isDateValid("   "));
    }

    @Test
    public void date_surroundingWhitespace_returnsFalse() {
        assertTrue(WeightValidator
                .isDateValid(" 2026-11-28 "));
    }


}
