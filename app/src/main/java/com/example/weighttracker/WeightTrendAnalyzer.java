
package com.example.weighttracker;

/**
 * Provides algorithms for analyzing historical weight measurements.
 *
 * Compares a conventional nested-loop moving average algorithm
 * with an optimized sliding window implementation.
 *
 * Measurements must be ordered from oldest to newest.
 * Independent of Android UI and database components.
 */
public final class WeightTrendAnalyzer {

    private WeightTrendAnalyzer() {
    }

    /**
     * Calculates moving averages using repeated summation.
     *
     * Time complexity: O(n * k)
     * Auxiliary space complexity: O(1), excluding output.
     */
    public static double[] movingAverageNaive(
            double[] weights, int windowSize) {

        validateInputs(weights, windowSize);

        int n = weights.length;

        if (n < windowSize) {
            return new double[0];
        }

        double[] averages = new double[n - windowSize + 1];

        for (int i = 0; i <= n - windowSize; i++) {

            double sum = 0.0;

            for (int j = i; j < i + windowSize; j++) {
                sum += weights[j];
            }

            averages[i] = calculateAverage(sum, windowSize);
        }

        return averages;
    }

    /**
     * Calculates moving averages using a running window sum.
     *
     * Time complexity: O(n)
     * Auxiliary space complexity: O(1), excluding output.
     */
    public static double[] movingAverageSlidingWindow(
            double[] weights, int windowSize) {

        validateInputs(weights, windowSize);

        int n = weights.length;

        if (n < windowSize) {
            return new double[0];
        }

        double[] averages = new double[n - windowSize + 1];

        double sum = 0.0;

        // Calculate the initial window sum.
        for (int i = 0; i < windowSize; i++) {
            sum += weights[i];
        }

        averages[0] = calculateAverage(sum, windowSize);

        // Reuse the previous sum as the window advances.
        for (int i = windowSize; i < n; i++) {

            sum -= weights[i - windowSize];
            sum += weights[i];

            averages[i - windowSize + 1] =
                    calculateAverage(sum, windowSize);
        }

        return averages;
    }

    /**
     * Validates the measurements and requested window size.
     */
    private static void validateInputs(
            double[] weights, int windowSize) {

        if (weights == null) {
            throw new IllegalArgumentException(
                    "Weight measurements cannot be null.");
        }

        if (windowSize <= 0) {
            throw new IllegalArgumentException(
                    "Window size must be greater than zero.");
        }

        for (double weight : weights) {

            if (!WeightValidator.isWeightValid(weight)) {
                throw new IllegalArgumentException(
                        "All weight measurements must be finite "
                                + "and greater than zero.");
            }
        }
    }

    /**
     * Calculates an average while detecting numerical overflow.
     */
    private static double calculateAverage(
            double sum, int windowSize) {

        if (!Double.isFinite(sum)) {
            throw new ArithmeticException(
                    "Moving average calculation overflowed.");
        }

        return sum / windowSize;
    }
}
