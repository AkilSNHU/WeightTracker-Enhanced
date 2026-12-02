package com.example.weighttracker;

import java.util.Arrays;
import java.util.Locale;
import java.util.Random;

/**
 * Standalone performance comparison of conventional and
 * sliding window moving average algorithms.
 *
 * Uses reproducible synthetic datasets, JVM warm-ip
 * repeated measurements, and median execution times.
 */
public class WeightTrendBenchmark {

    private static final int WARMUP_TRIALS = 5;
    private static final int MEASURED_TRIALS = 10;

    private static final long RANDOM_SEED = 42L;

    private static final double TOLERANCE = 1e-8;

    // Retains a reference to the calculated output.
    private static volatile double[] resultSink;

    private WeightTrendBenchmark() {
    }

    public static void main(String[] args) {

        printEnvironment();

        System.out.println();
        System.out.println(
                "EXPERIMENT A: DATASET SIZE SCALABILITY");

        printHeader();

        int[] datasetSizes = {
                1000,
                10000,
                50000,
                100000,
                500000
        };

        for (int datasetSize : datasetSizes) {

            runBenchmark(datasetSize, 30);
        }

        System.out.println();
        System.out.println(
                "EXPERIMENT B: WINDOW SIZE SCALABILITY");

        printHeader();

        int[] windowSizes = {
                7,
                30,
                100,
                365,
                1000
        };

        for (int windowSize : windowSizes) {

            runBenchmark(100000, windowSize);
        }

        System.out.println();
        System.out.println("Benchmark completed successfully.");
    }

    /**
     * Executes both algorithms against identical input.
     */
    private static void runBenchmark(
            int datasetSize, int windowSize) {

        double[] weights = generateWeights(datasetSize);

        // Verify correctness before measuring performance.
        double[] naiveResult =
                WeightTrendAnalyzer.movingAverageNaive(
                        weights, windowSize);

        double[] slidingResult =
                WeightTrendAnalyzer.movingAverageSlidingWindow(
                        weights, windowSize);

        double maxDifference =
                verifyEquivalentResults(
                        naiveResult, slidingResult);

        // Warm up both algorithms.
        for (int i = 0; i < WARMUP_TRIALS; i++) {

            if (i % 2 == 0) {
                timeNaive(weights, windowSize);
                timeSlidingWindow(weights, windowSize);
            } else {
                timeSlidingWindow(weights, windowSize);
                timeNaive(weights, windowSize);
            }
        }

        long[] naiveTimes = new long[MEASURED_TRIALS];

        long[] slidingTimes = new long[MEASURED_TRIALS];

        // Alternate execution order to reduce ordering bias.
        for (int i = 0; i < MEASURED_TRIALS; i++) {

            if (i % 2 == 0) {

                naiveTimes[i] =
                        timeNaive(weights, windowSize);

                slidingTimes[i] = timeSlidingWindow(weights, windowSize);

            } else {

                slidingTimes[i] =
                        timeSlidingWindow(weights, windowSize);

                naiveTimes[i] =
                        timeNaive(weights, windowSize);
            }
        }

        double naiveMedian =
                medianMilliseconds(naiveTimes);

        double slidingMedian =
                medianMilliseconds(slidingTimes);

        double speedup =
                naiveMedian / slidingMedian;

        long naiveOperations =
                (long) windowSize
                        * (datasetSize - windowSize + 1);

        long slidingOperations =
                2L * datasetSize - windowSize;

        double operationRatio =
                (double) naiveOperations / slidingOperations;

        System.out.printf(
                Locale.US,
                "%d,%d,%.6f,%.6f,%.3f,%d,%d,%.3f,%.12e%n",
                datasetSize,
                windowSize,
                naiveMedian,
                slidingMedian,
                speedup,
                naiveOperations,
                slidingOperations,
                operationRatio,
                maxDifference);
    }

    /**
     * Measures conventional algorithm execution time.
     */
    private static long timeNaive(
            double[] weights, int windowSize) {

        long start = System.nanoTime();

        double[] result =
                WeightTrendAnalyzer.movingAverageNaive(
                        weights, windowSize);

        long elapsed = System.nanoTime() - start;

        resultSink = result;

        return elapsed;
    }

    /**
     * Measures optimized algorithm execution time.
     */
    private static long timeSlidingWindow(
            double[] weights, int windowSize
    ) {

        long start = System.nanoTime();

        double[] result =
                WeightTrendAnalyzer.movingAverageSlidingWindow(
                        weights, windowSize);

        long elapsed = System.nanoTime() -  start;

        resultSink = result;

        return elapsed;
    }

    /**
     * Calculates the median duration in milliseconds.
     */
    private static double medianMilliseconds(long[] times) {

        long[] sorted = times.clone();

        Arrays.sort(sorted);

        int middle = sorted.length / 2;

        double medianNanoseconds;

        if (sorted.length % 2 == 0) {

            medianNanoseconds =
                    sorted[middle - 1] / 2.0
                            + sorted[middle] / 2.0;

        } else {

            medianNanoseconds = sorted[middle];
        }

        return medianNanoseconds / 1_000_000.0;
    }

    /**
     * Generates reproducible synthetic weight measurements.
     */
    private static double[] generateWeights(int size) {

        Random random = new Random(RANDOM_SEED);

        double[] weights = new double[size];

        for (int i = 0; i < size; i++) {

            weights[i] =
                    150.0 + random.nextDouble() * 100.0;
        }

        return weights;
    }

    /**
     * Verifies equivalent output and returns the maximum
     * absolute difference between corresponding results.
     */
    private static double verifyEquivalentResults(
            double[] first, double[] second) {

        if (first.length != second.length) {

            throw new IllegalStateException(
                    "Algorithm output length differ.");
        }

        double maxDifference = 0.0;

        for (int i = 0; i < first.length; i++) {

            double difference =
                    Math.abs(first[i] - second[i]);

            if (!Double.isFinite(difference)
                    || difference > TOLERANCE) {

                throw new IllegalStateException(
                        "Algorithm results differ at index "
                                + i + ": " + difference);
            }

            maxDifference =
                    Math.max(maxDifference, difference);
        }

        return maxDifference;
    }

    private static void printHeader() {

        System.out.println(
                "DatasetSize,WindowSize,"
                        + "NaiveMedianMs,SlidingMedianMs,"
                        + "MeasuredSpeedup,"
                        + "NaiveOperations,SlidingOperations,"
                        + "OperationRatio,MaxAbsoluteDifference");
    }

    private static void printEnvironment() {

        System.out.println(
                "WeightTracker Moving Average Benchmark");

        System.out.println(
                "Java version: "
                    + System.getProperty("java.version"));

        System.out.println(
                "JVM: "
                    + System.getProperty("java.vm.name"));

        System.out.println(
                "Operating system: "
                        + System.getProperty("os.name"));

        System.out.println(
                "Architecture: "
                        + System.getProperty("os.arch"));

        System.out.println(
                "Available processors: "
                        + Runtime.getRuntime()
                        .availableProcessors());

        System.out.println(
                "Warm-up trials: " + WARMUP_TRIALS);

        System.out.println(
                "Measured trials: " + MEASURED_TRIALS);

        System.out.println(
                "Random seed: " + RANDOM_SEED);

        System.out.println(
                "Numerical tolerance: " + TOLERANCE);
    }
}
