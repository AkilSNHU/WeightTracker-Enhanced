package com.example.weighttracker;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteStatement;
import android.util.Log;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.filters.LargeTest;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.Locale;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

@RunWith(AndroidJUnit4.class)
@LargeTest
public class DatabaseIndexBenchmarkTest {

    private static final String TAG = "DatabaseBenchmark";

    private static final String DATABASE_NAME =
            "WeightTrackerIndexBenchmark.db";

    private static final int USER_COUNT = 100;
    private static final int TARGET_USER = 50;

    private static final int WARMUP_RUNS = 5;
    private static final int MEASURED_RUNS = 10;

    private static final int[] DATASET_SIZES = {
            1000,
            10000,
            100000
    };

    private static final String WEIGHT_INDEXED =
            "SELECT id AS _id, date, weight " +
                    "FROM weights " +
                    "WHERE user_id = ? " +
                    "ORDER BY date DESC, id DESC";

    private static final String WEIGHT_UNINDEXED =
            "SELECT id AS _id, date, weight " +
                    "FROM weights NOT INDEXED " +
                    "WHERE user_id = ? " +
                    "ORDER BY date DESC, id DESC";

    private static final String NOTIFICATION_INDEXED =
            "SELECT notification_id AS _id, " +
                    "message, created_at, is_read, read_at " +
                    "FROM notifications " +
                    "WHERE user_id = ? " +
                    "ORDER BY created_at DESC, notification_id DESC";

    private static final String NOTIFICATION_UNINDEXED =
            "SELECT notification_id AS _id, " +
                    "message, created_at, is_read, read_at " +
                    "FROM notifications NOT INDEXED " +
                    "WHERE user_id = ? " +
                    "ORDER BY created_at DESC, notification_id DESC";

    private static final String[] QUERY_ARGUMENTS = {
            String.valueOf(TARGET_USER)
    };

    @Test
    public void benchmarkCompositeIndexes() {

        // Only execute when explicitly requested.
        String enabled = InstrumentationRegistry
                .getArguments()
                .getString("runDatabaseBenchmark");

        org.junit.Assume.assumeTrue(
                "Database benchmark not explicitly enabled.",
                "true".equals(enabled)
        );

        Context context = InstrumentationRegistry
                .getInstrumentation()
                .getTargetContext();

        Log.i(TAG, "BEGIN DATABASE INDEX BENCHMARK");

        for (int datasetSize : DATASET_SIZES) {

            context.deleteDatabase(DATABASE_NAME);

            try (DatabaseHelper helper =
                         new DatabaseHelper(
                                 context,
                                 DATABASE_NAME
                         )) {

                SQLiteDatabase db =
                        helper.getWritableDatabase();

                populateDatabase(db, datasetSize);

                db.execSQL("ANALYZE");

                Log.i(TAG, "--------------------------------");

                Log.i(TAG, "Records per table: " + datasetSize);

                Log.i(TAG, "Synthetic users: " + USER_COUNT);

                Log.i(TAG, "Matching records: " +
                        datasetSize / USER_COUNT);

                benchmarkQuery(
                        db,
                        "Weight retrieval",
                        WEIGHT_INDEXED,
                        WEIGHT_UNINDEXED,
                        datasetSize / USER_COUNT
                );

                benchmarkQuery(
                        db,
                        "Notification retrieval",
                        NOTIFICATION_INDEXED,
                        NOTIFICATION_UNINDEXED,
                        datasetSize / USER_COUNT
                );

            } finally {

                context.deleteDatabase(DATABASE_NAME);
            }
        }

        Log.i(TAG, "END DATABASE INDEX BENCHMARK");
    }

    /**
     * Populates the production database schema with
     * deterministic synthetic records.
     */
    private void populateDatabase(
            SQLiteDatabase db,
            int recordCount) {

        db.beginTransaction();

        try {

            // These are synthetic accounts, not usable
            // authentication credentials.
            try (SQLiteStatement insertUser =
                         db.compileStatement(
                                 "INSERT INTO users " +
                                         "(id, username, " +
                                         "password_hash, password_salt) " +
                                         "VALUES (?, ?, ?, ?)"
                         )) {

                for (int user = 1;
                     user <= USER_COUNT;
                     user++) {

                    insertUser.bindLong(1, user);

                    insertUser.bindString(
                            2,
                            "BenchmarkUser" + user
                    );

                    insertUser.bindString(3, "synthetic_hash");
                    insertUser.bindString(4, "synthetic_salt");

                    insertUser.executeInsert();
                }
            }

            LocalDate baseDate = LocalDate.of(2020, 1, 1);

            long baseTimestamp = 1577836800000L;

            try (SQLiteStatement insertWeight =
                         db.compileStatement(
                                 "INSERT INTO weights " +
                                         "(user_id, date, weight) " +
                                         "VALUES (?, ?, ?)"
                         );

                 SQLiteStatement insertNotification =
                         db.compileStatement(
                                 "INSERT INTO notifications " +
                                         "(user_id, message, " +
                                         "created_at, is_read, read_at) " +
                                         "VALUES (?, ?, ?, ?, ?)"
                         )) {

                for (int i = 0; i < recordCount; i++) {

                    int userId = (i % USER_COUNT) + 1;

                    // Repeated dates deliberately exercise
                    // the index's secondary ordering column.
                    String date = baseDate
                            .plusDays((i / USER_COUNT) / 2)
                            .toString();

                    double weight = 150.0 + (i % 1000) / 10.0;

                    insertWeight.bindLong(1, userId);
                    insertWeight.bindString(2, date);
                    insertWeight.bindDouble(3, weight);

                    insertWeight.executeInsert();

                    long timestamp = baseTimestamp +
                            ((i / USER_COUNT) / 2) * 60000L;

                    boolean read =
                            (i / USER_COUNT) % 2 == 0;

                    insertNotification.bindLong(1, userId);

                    insertNotification.bindString(
                            2,
                            "Synthetic notification " + i
                    );

                    insertNotification.bindLong(3, timestamp);

                    insertNotification.bindLong(
                            4,
                            read ? 1 : 0
                    );

                    if (read) {

                        insertNotification.bindLong(
                                5,
                                timestamp + 1000L
                        );

                    } else {

                        insertNotification.bindNull(5);
                    }

                    insertNotification.executeInsert();
                }
            }

            db.setTransactionSuccessful();

        } finally {

            db.endTransaction();
        }
    }

    /**
     * Verifies correctness and measures both query variants.
     */
    private void benchmarkQuery(
            SQLiteDatabase db,
            String label,
            String indexedQuery,
            String unindexedQuery,
            int expectedRows) {

        Log.i(TAG, label);

        logQueryPlan(db, "Indexed", indexedQuery);

        logQueryPlan(db, "Unindexed", unindexedQuery);

        verifyEquivalentResults(
                db,
                indexedQuery,
                unindexedQuery,
                expectedRows
        );

        // Warm up both execution paths.
        for (int i = 0; i < WARMUP_RUNS; i++) {

            executeQuery(db, indexedQuery, expectedRows);

            executeQuery(db, unindexedQuery, expectedRows);
        }

        long[] indexedTimes = new long[MEASURED_RUNS];

        long[] unindexedTimes = new long[MEASURED_RUNS];

        // Alternate execution order to reduce ordering bias.
        for (int i = 0; i < MEASURED_RUNS; i++) {

            if (i % 2 == 0) {

                indexedTimes[i] = executeQuery(
                        db, indexedQuery, expectedRows
                );

                unindexedTimes[i] = executeQuery(
                        db, unindexedQuery, expectedRows
                );

            } else {

                unindexedTimes[i] = executeQuery(
                        db, unindexedQuery, expectedRows
                );

                indexedTimes[i] = executeQuery(
                        db, indexedQuery, expectedRows
                );
            }
        }

        double indexedMedian = medianMilliseconds(indexedTimes);

        double unindexedMedian =
                medianMilliseconds(unindexedTimes);

        double speedup = unindexedMedian / indexedMedian;

        double reduction =
                (1.0 - indexedMedian / unindexedMedian) * 100.0;

        Log.i(TAG, String.format(
                Locale.US,
                "Indexed median: %.6f ms",
                indexedMedian
        ));

        Log.i(TAG, String.format(
                Locale.US,
                "Unindexed median: %.6f ms",
                unindexedMedian
        ));

        Log.i(TAG, String.format(
                Locale.US,
                "Speedup: %.2fx",
                speedup
        ));

        Log.i(TAG, String.format(
                Locale.US,
                "Execution time reduction: %.2f%%",
                reduction
        ));

        Log.i(TAG, "Result equivalence: PASS");
    }

    /**
     * Confirms that indexing does not alter returned values
     * or record ordering.
     */
    private void verifyEquivalentResults(
            SQLiteDatabase db,
            String indexedQuery,
            String unindexedQuery,
            int expectedRows) {

        try (Cursor indexed = db.rawQuery(
                indexedQuery,
                QUERY_ARGUMENTS
        );

             Cursor unindexed = db.rawQuery(
                     unindexedQuery,
                     QUERY_ARGUMENTS
             )) {

            assertEquals(
                    indexed.getColumnCount(),
                    unindexed.getColumnCount()
            );

            int rows = 0;

            while (indexed.moveToNext()) {

                assertTrue(unindexed.moveToNext());

                for (int column = 0;
                     column < indexed.getColumnCount();
                     column++) {

                    assertEquals(
                            indexed.getType(column),
                            unindexed.getType(column)
                    );

                    assertEquals(
                            indexed.getString(column),
                            unindexed.getString(column)
                    );
                }

                rows++;
            }

            assertTrue(!unindexed.moveToNext());

            assertEquals(expectedRows, rows);
        }
    }

    /**
     * Executes the query and consumes its complete result set.
     */
    private long executeQuery(
            SQLiteDatabase db,
            String query,
            int expectedRows) {

        int rows = 0;

        long start = System.nanoTime();

        try (Cursor cursor =
                     db.rawQuery(query, QUERY_ARGUMENTS)) {

            int columns = cursor.getColumnCount();

            while (cursor.moveToNext()) {

                for (int column = 0;
                     column < columns;
                     column++) {

                    cursor.getString(column);
                }

                rows++;
            }
        }

        long elapsed = System.nanoTime() - start;

        assertEquals(expectedRows, rows);

        return elapsed;
    }

    /**
     * Reports SQLite's chosen execution strategy.
     */
    private void logQueryPlan(
            SQLiteDatabase db,
            String label,
            String query) {

        try (Cursor cursor = db.rawQuery(
                "EXPLAIN QUERY PLAN " + query,
                QUERY_ARGUMENTS
        )) {

            int detailColumn =
                    cursor.getColumnIndexOrThrow("detail");

            while (cursor.moveToNext()) {

                Log.i(
                        TAG,
                        label + " plan: " +
                                cursor.getString(detailColumn)
                );
            }
        }
    }

    /**
     * Calculates the median duration in milliseconds.
     */
    private double medianMilliseconds(long[] durations) {

        long[] sorted = durations.clone();

        Arrays.sort(sorted);

        int middle = sorted.length / 2;

        double median;

        if (sorted.length % 2 == 0) {

            median = (
                    (double) sorted[middle - 1] +
                            sorted[middle]
            ) / 2.0;

        } else {

            median = sorted[middle];
        }

        return median / 1000000.0;
    }
}
