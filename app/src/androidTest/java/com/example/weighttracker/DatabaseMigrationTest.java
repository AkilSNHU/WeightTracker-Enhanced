package com.example.weighttracker;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class DatabaseMigrationTest {

    private static final String DATABASE_NAME =
            "WeightTrackerMigrationTest.db";

    private static final String USERNAME =
            "MigrationTestUser";

    private static final String PASSWORD =
            "MigrationTest123!";

    private static final String PHONE_NUMBER =
            "+15551234567";

    private Context context;

    @Before
    public void setUp() {

        context = InstrumentationRegistry
                .getInstrumentation()
                .getTargetContext();

        context.deleteDatabase(DATABASE_NAME);
    }

    @After
    public void tearDown() {

        context.deleteDatabase(DATABASE_NAME);
    }

    /**
     * Creates a legacy database fixture containing
     * an account, weight records, and a goal.
     */
    private long createLegacyDatabase(int version) {

        long userId;

        // Generate valid account credentials and
        // representative records using production methods.
        try (DatabaseHelper helper =
                     new DatabaseHelper(context, DATABASE_NAME)) {

            assertTrue(helper.registerUser(
                    USERNAME,
                    PASSWORD
            ));

            userId = helper.getUserId(USERNAME);

            assertTrue(userId > 0);

            assertTrue(helper.addWeight(
                    userId,
                    "2026-12-01",
                    185.0
            ) > 0);

            assertTrue(helper.addWeight(
                    userId,
                    "2026-12-02",
                    182.0
            ) > 0);

            helper.saveGoal(userId, 180.0);

            if (version == 2) {

                helper.savePhoneNumber(
                        userId,
                        PHONE_NUMBER
                );
            }
        }

        // Reconstruct the earlier schema in the
        // isolated test database.
        try (SQLiteDatabase db =
                     context.openOrCreateDatabase(
                             DATABASE_NAME,
                             Context.MODE_PRIVATE,
                             null
                     )) {

            db.beginTransaction();

            try {

                db.execSQL(
                        "DROP TABLE notifications"
                );

                db.execSQL(
                        "DROP INDEX idx_weights_user_date"
                );

                if (version == 1) {

                    db.execSQL(
                            "ALTER TABLE users " +
                                    "DROP COLUMN phone_number"
                    );
                }

                db.setVersion(version);

                db.setTransactionSuccessful();

            } finally {

                db.endTransaction();
            }
        }

        return userId;
    }

    /**
     * Verifies that a table exists.
     */
    private void assertTableExists(
            SQLiteDatabase db,
            String tableName) {

        try (Cursor cursor = db.rawQuery(
                "SELECT name FROM sqlite_master " +
                        "WHERE type = 'table' AND name = ?",
                new String[]{tableName}
        )) {

            assertTrue(
                    "Missing table: " + tableName,
                    cursor.moveToFirst()
            );
        }
    }

    /**
     * Verifies that an index exists.
     */
    private void assertIndexExists(
            SQLiteDatabase db,
            String indexName) {

        try (Cursor cursor = db.rawQuery(
                "SELECT name FROM sqlite_master " +
                        "WHERE type = 'index' AND name = ?",
                new String[]{indexName}
        )) {

            assertTrue(
                    "Missing index: " + indexName,
                    cursor.moveToFirst()
            );
        }
    }

    /**
     * Verifies the complete version 3 schema.
     */
    private void assertVersionThreeSchema(
            SQLiteDatabase db) {

        assertEquals(3, db.getVersion());

        assertTableExists(db, "users");

        assertTableExists(db, "weights");

        assertTableExists(db, "goals");

        assertTableExists(db, "notifications");

        assertIndexExists(
                db,
                "idx_weights_user_date"
        );

        assertIndexExists(
                db,
                "idx_notifications_user_created"
        );
    }

    /**
     * Verifies that existing account data survived
     * the database upgrade.
     */
    private void assertPreservedData(
            DatabaseHelper helper,
            long userId) {

        assertEquals(
                userId,
                helper.getUserId(USERNAME)
        );

        assertTrue(helper.validateLogin(
                USERNAME,
                PASSWORD
        ));

        assertEquals(
                180.0,
                helper.getGoal(userId),
                0.000001
        );

        try (Cursor cursor =
                     helper.getWeights(userId)) {

            assertEquals(2, cursor.getCount());

            assertTrue(cursor.moveToFirst());

            assertEquals(
                    "2026-12-02",
                    cursor.getString(
                            cursor.getColumnIndexOrThrow("date")
                    )
            );

            assertEquals(
                    182.0,
                    cursor.getDouble(
                            cursor.getColumnIndexOrThrow("weight")
                    ),
                    0.000001
            );

            assertTrue(cursor.moveToNext());

            assertEquals(
                    "2026-12-01",
                    cursor.getString(
                            cursor.getColumnIndexOrThrow("date")
                    )
            );

            assertEquals(
                    185.0,
                    cursor.getDouble(
                            cursor.getColumnIndexOrThrow("weight")
                    ),
                    0.000001
            );
        }
    }

    /**
     * Verifies SQLite structural and referential integrity.
     */
    private void assertDatabaseIntegrity(
            SQLiteDatabase db) {

        try (Cursor cursor =
                     db.rawQuery(
                             "PRAGMA integrity_check",
                             null
                     )) {

            assertTrue(cursor.moveToFirst());

            assertEquals("ok", cursor.getString(0));

            assertFalse(cursor.moveToNext());
        }

        try (Cursor cursor =
                     db.rawQuery(
                             "PRAGMA foreign_key_check",
                             null
                     )) {

            assertEquals(0, cursor.getCount());
        }
    }

    @Test
    public void freshDatabase_createsVersionThreeSchema() {

        try (DatabaseHelper helper =
                     new DatabaseHelper(context, DATABASE_NAME)) {

            SQLiteDatabase db =
                    helper.getWritableDatabase();

            assertVersionThreeSchema(db);

            assertDatabaseIntegrity(db);
        }
    }

    @Test
    public void upgradeFromVersionOne_preservesExistingData() {

        long userId = createLegacyDatabase(1);

        try (DatabaseHelper helper =
                     new DatabaseHelper(context, DATABASE_NAME)) {

            SQLiteDatabase db =
                    helper.getWritableDatabase();

            assertVersionThreeSchema(db);

            assertPreservedData(helper, userId);

            assertNull(helper.getPhoneNumber(userId));

            assertEquals(
                    0,
                    helper.getUnreadNotificationCount(userId)
            );

            assertDatabaseIntegrity(db);
        }
    }

    @Test
    public void upgradeFromVersionTwo_preservesExistingData() {

        long userId = createLegacyDatabase(2);

        try (DatabaseHelper helper =
                     new DatabaseHelper(context, DATABASE_NAME)) {

            SQLiteDatabase db =
                    helper.getWritableDatabase();

            assertVersionThreeSchema(db);

            assertPreservedData(helper, userId);

            assertEquals(
                    PHONE_NUMBER,
                    helper.getPhoneNumber(userId)
            );

            assertEquals(
                    0,
                    helper.getUnreadNotificationCount(userId)
            );

            assertDatabaseIntegrity(db);
        }
    }

    @Test
    public void upgradedDatabase_supportsNotificationOperations() {

        long userId = createLegacyDatabase(2);

        try (DatabaseHelper helper =
                     new DatabaseHelper(context, DATABASE_NAME)) {

            long notificationId =
                    helper.addNotification(
                            userId,
                            "Migration verification notification"
                    );

            assertTrue(notificationId > 0);

            assertEquals(
                    1,
                    helper.getUnreadNotificationCount(userId)
            );

            assertTrue(helper.markNotificationAsRead(
                    userId,
                    notificationId
            ));

            assertEquals(
                    0,
                    helper.getUnreadNotificationCount(userId)
            );

            assertTrue(helper.deleteNotification(
                    userId,
                    notificationId
            ));

            try (Cursor cursor =
                         helper.getNotifications(userId)) {

                assertEquals(0, cursor.getCount());
            }

            assertDatabaseIntegrity(
                    helper.getWritableDatabase()
            );
        }
    }

    @Test
    public void upgradedDatabase_reopensWithoutDataLoss() {

        long userId = createLegacyDatabase(2);

        try (DatabaseHelper helper =
                     new DatabaseHelper(context, DATABASE_NAME)) {

            helper.getWritableDatabase();

            assertTrue(helper.addNotification(
                    userId,
                    "Persistent migration notification"
            ) > 0);
        }

        try (DatabaseHelper helper =
                     new DatabaseHelper(context, DATABASE_NAME)) {

            assertVersionThreeSchema(
                    helper.getWritableDatabase()
            );

            assertPreservedData(helper, userId);

            assertEquals(
                    PHONE_NUMBER,
                    helper.getPhoneNumber(userId)
            );

            assertEquals(
                    1,
                    helper.getUnreadNotificationCount(userId)
            );

            assertDatabaseIntegrity(
                    helper.getWritableDatabase()
            );
        }
    }
}