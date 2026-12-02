package com.example.weighttracker;

import org.junit.Test;

import java.util.Random;

import static org.junit.Assert.*;

public class WeightTrendAnalyzerTest {

    private static final double DELTA = 0.000000001;

    // Algorithm correctness

    @Test
    public void naive_knownDataset_returnsExpectedAverages() {

        double[] weights = {185, 184, 183, 182, 181, 180};
        double[] expected = {184, 183, 182, 181};

        assertArrayEquals(expected,
                WeightTrendAnalyzer.movingAverageNaive(
                        weights, 3), DELTA);
    }

    @Test
    public void slidingWindow_knownDataset_returnsExpectedAverages() {

        double[] weights = {185, 184, 183, 182, 181, 180};
        double[] expected = {184, 183, 182, 181};

        assertArrayEquals(expected,
                WeightTrendAnalyzer.movingAverageNaive(
                        weights, 3), DELTA);
    }

    @Test
    public void slidingWindow_increasingWeights_returnsIncreasingAverages() {

        double[] weights = {180, 181, 182, 183, 184};
        double[] expected = {181, 182, 183};

        assertArrayEquals(expected,
                WeightTrendAnalyzer.movingAverageSlidingWindow(
                        weights, 3), DELTA);
    }

    @Test
    public void slidingWindow_constantWeights_returnsConstantAverages() {

        double[] weights = {180, 180, 180, 180, 180};
        double[] expected = {180, 180, 180};

        assertArrayEquals(expected,
                WeightTrendAnalyzer.movingAverageSlidingWindow(
                        weights, 3), DELTA);
    }

    @Test
    public void slidingWindow_fluctuatesWeights_returnsExpectedAverages() {

        double[] weights = {180, 186, 183, 177, 189};
        double[] expected = {183, 182, 183};

        assertArrayEquals(expected,
                WeightTrendAnalyzer.movingAverageSlidingWindow(
                        weights, 3), DELTA);
    }

    @Test
    public void slidingWindow_decimalWeights_returnsExpectedAverages() {

        double[] weights = {180.5, 181.5, 182.5, 183.5};
        double[] expected = {181.0, 182.0, 183.0};

        assertArrayEquals(expected,
                WeightTrendAnalyzer.movingAverageSlidingWindow(
                        weights, 2), DELTA);
    }

    @Test
    public void slidingWindow_sevenRecord_returnsExpectedAverages() {

        double[] weights = {185, 184, 183, 182, 181, 180, 179, 178};
        double[] expected = {182, 181};

        assertArrayEquals(expected,
                WeightTrendAnalyzer.movingAverageSlidingWindow(
                        weights, 7), DELTA);
    }

    @Test
    public void bothAlgorithms_preserveOriginalInput() {

        double[] weights = {185, 184, 183, 182, 181};
        double[] original = weights.clone();

        WeightTrendAnalyzer.movingAverageNaive(weights, 3);

        assertArrayEquals(original, weights, 0.0);

        WeightTrendAnalyzer.movingAverageSlidingWindow(
                weights, 3);

        assertArrayEquals(original, weights, 0.0);
    }

    // Boundary conditions

    @Test
    public void bothAlgorithms_emptyArray_returnsEmptyArray() {

        double[] weights = {};

        assertBothAlgorithms(
                new double[0], weights, 3);
    }

    @Test
    public void bothAlgorithms_windowLargerThanDataset_returnsEmpty() {

        double[] weights = {180, 181};

        assertBothAlgorithms(
                new double[0], weights, 3);
    }

    @Test
    public void bothAlgorithms_windowSizeOne_returnsOriginalValues() {

        double[] weights = {180, 181, 182};

        assertBothAlgorithms(
                weights, weights, 1);
    }

    @Test
    public void bothAlgorithms_windowEqualsDataset_returnsSingleAverage() {

        double[] weights = {180, 181, 182};

        assertBothAlgorithms(
                new double[]{181}, weights, 3);
    }

    @Test
    public void bothAlgorithms_singleMeasurement_returnsMeasurement() {

        double[] weights = {180.5};

        assertBothAlgorithms(
                new double[]{180.5}, weights, 1);
    }

    @Test
    public void bothAlgorithms_outputLength_matchesExpectedLength() {

        double[] weights = {
                180, 181, 182, 183, 184, 185
        };

        int windowSize = 4;
        int expectedLength = weights.length - windowSize +1;

        assertEquals(expectedLength,
                WeightTrendAnalyzer.movingAverageNaive(
                        weights, windowSize).length);

        assertEquals(expectedLength,
                WeightTrendAnalyzer.movingAverageSlidingWindow(
                        weights, windowSize).length);
    }

    // Input validation and numerical overflow

    @Test
    public void bothAlgorithms_nullInput_throwsException() {

        assertInvalidInput(null, 3);
    }

    @Test
    public void bothAlgorithms_zeroWindowSize_throwsException() {

        assertInvalidInput(new double[]{180, 181}, 0);
    }

    @Test
    public void bothAlgorithms_negativeWindowSize_throwsException() {

        assertInvalidInput(new double[]{180, 181}, -1);
    }

    @Test
    public void bothAlgorithms_zeroWeight_throwsException() {

        assertInvalidInput(new double[]{180, 0, 182}, 2);
    }

    @Test
    public void bothAlgorithms_negativeWeight_throwsException() {

        assertInvalidInput(new double[]{180, -1, 182}, 2);
    }

    @Test
    public void bothAlgorithms_nanWeight_throwsException() {

        assertInvalidInput(new double[]{180, Double.NaN}, 2);
    }

    @Test
    public void bothAlgorithms_infiniteWeight_throwsException() {

        assertInvalidInput(new double[]{180, Double.POSITIVE_INFINITY}, 2);

        assertInvalidInput(new double[]{180, Double.NEGATIVE_INFINITY}, 2);
    }

    @Test
    public void bothAlgorithms_sumOverflow_throwsException() {

        double[] weights = {
                Double.MAX_VALUE, Double.MAX_VALUE};

        try {
            WeightTrendAnalyzer.movingAverageNaive(
                    weights, 2);

            fail("Expected ArithmeticException.");
        } catch (ArithmeticException expected) {
            // Expected behavior.
        }

        try  {
            WeightTrendAnalyzer.movingAverageSlidingWindow(
                    weights, 2);

            fail("Expected ArithmeticException.");
        } catch (ArithmeticException expected) {
            // Expected behavior.
        }
    }

    // Algorithm equivalence and numerical precision

    @Test
    public void bothAlgorithms_multipleWindowSizes_produceEquivalentResults() {

        double[] weights = {
                180.2, 181.7, 179.4, 182.1,
                178.9, 180.5, 177.8, 179.3
        };

        for (int windowSize = 1;
        windowSize <= weights.length;
        windowSize++) {

            assertEquivalentAlgorithms(
                    weights, windowSize);
        }
    }

    @Test
    public void bothAlgorithms_randomDataset_produceEquivalentResults() {

        double[] weights = generateWeights(1000, 42L);

        assertEquivalentAlgorithms(weights, 7);
        assertEquivalentAlgorithms(weights, 30);
        assertEquivalentAlgorithms(weights, 100);
    }

    @Test
    public void bothAlgorithms_largeDataset_produceEquivalentResults() {

        double[] weights = generateWeights(10000, 123L);

        assertEquivalentAlgorithms(weights, 30);
        assertEquivalentAlgorithms(weights, 365);
    }

    @Test
    public void bothAlgorithms_repeatedDecimalValues_maintainPrecision() {

        double[] weights = new double[1000];

        for (int i = 0; i < weights.length; i++) {
            weights[i] = 180.1;
        }

        double[] naive =
                WeightTrendAnalyzer.movingAverageNaive(
                        weights, 30);

        double[] optimized =
                WeightTrendAnalyzer.movingAverageSlidingWindow(
                        weights, 30);

        assertArrayEquals(naive, optimized, DELTA);

        for (double average : optimized) {
            assertEquals(180.1, average, DELTA);
        }
    }

    // Test Helpers

    private void assertBothAlgorithms(
            double[] expected,
            double[] weights,
            int windowSize) {

        assertArrayEquals(expected,
                WeightTrendAnalyzer.movingAverageNaive(
                        weights, windowSize), DELTA);

        assertArrayEquals(expected,
                WeightTrendAnalyzer.movingAverageSlidingWindow(
                        weights, windowSize), DELTA);
    }

    private void assertInvalidInput(
            double[] weights, int windowSize) {

        try {
            WeightTrendAnalyzer.movingAverageNaive(
                    weights, windowSize);

            fail("Expected IllegalArgumentException.");
        } catch (IllegalArgumentException expected) {
            // Expected behavior.
        }

        try {
            WeightTrendAnalyzer.movingAverageSlidingWindow(
                    weights, windowSize);

            fail("Expected IllegalArgumentException.");
        } catch (IllegalArgumentException expected) {
            // Expected behavior.
        }
    }

    private void assertEquivalentAlgorithms(
            double[] weights, int windowSize) {

        double[] naive =
                WeightTrendAnalyzer.movingAverageNaive(
                        weights, windowSize);

        double[] optimized =
                WeightTrendAnalyzer.movingAverageSlidingWindow(
                        weights, windowSize);

        assertArrayEquals(
                naive, optimized, DELTA);
    }

    private double[] generateWeights(int size, long seed) {

        Random random = new Random(seed);
        double[] weights = new double[size];

        for (int i = 0; i < size; i++) {
            weights[i] = 150.0 + random.nextDouble() * 100.0;
        }

        return weights;
    }

}
