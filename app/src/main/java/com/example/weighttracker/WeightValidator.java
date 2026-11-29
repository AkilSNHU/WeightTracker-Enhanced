package com.example.weighttracker;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;

/**
 * Provides reusable validation methods for weight
 * measurements and their associated dates.
 *
 * Independent of Android UI and database components
 */
public class WeightValidator {

    private WeightValidator() {
    }

    /**
     * Checks whether a required input is populated.
     */
    public static boolean isInputPresent(String input) {
        return input != null
                && !input.trim().isEmpty();
    }

    /**
     * Checks whether both weight and date are present.
     */
    public static boolean areInputsPresent(
            String weightInput, String dateInput) {

        return isInputPresent(weightInput)
                && isInputPresent(dateInput);
    }

    /**
     * Converts a weight input into a double.
     * throws Number Format Exception if the input cannot be parsed
     */
    public static double parseWeight(String input) {

        if (!isInputPresent(input)) {
            throw new NumberFormatException(
                    "Weight input is required.");
        }

        return Double.parseDouble(input.trim());
    }

    /**
     * Determine whether a numerical weight is valid.
     * Rejects zero, negative values, NaN, and infinity.
     */
    public static boolean isWeightValid(double weight) {
        return Double.isFinite(weight)
                && weight > 0;
    }

    /**
     * Determines whether a date can be parsed
     * as an ISO Local date.
     */
    public static boolean isDateValid(String dateInput) {

        if (!isInputPresent(dateInput)) {
            return false;
        }

        try {
            LocalDate.parse(dateInput.trim());
            return true;
        } catch (DateTimeParseException e) {
            return false;
        }
    }
}
