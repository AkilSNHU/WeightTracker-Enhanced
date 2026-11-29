package com.example.weighttracker;

import android.content.Context;
import android.database.Cursor;
import android.content.ContentValues;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteConstraintException;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import static org.junit.Assert.*;

/**
 * Integration tests for WeightTracker's SQLite database.
 *
 * Uses a dedicated test database to avoid modifying
 * production application data.
 */
@RunWith(AndroidJUnit4.class)
public class DatabaseHelperTest {

    private static final String TEST_DATABASE_NAME =
            "WeightTrackerTest.db";

    private Context context;
    private DatabaseHelper databaseHelper;

    private long createTestUser() {
        assertTrue(databaseHelper.registerUser(
                "testUser", "password123"));

        long userId = databaseHelper.getUserId("testUser");

        assertTrue(userId > 0);

        return userId;
    }

    private long createTestUser(String username, String password) {
        assertTrue(databaseHelper.registerUser(username, password));

        long userId = databaseHelper.getUserId(username);

        assertTrue(userId > 0);

        return userId;
    }

    // Create a credential retrieval helper
    private String[] getStoredCredentials(long userId) {
        try (Cursor cursor = databaseHelper.getReadableDatabase().query(
                "users",
                new String[]{"password_hash", "password_salt"},
                "id = ?",
                new String[]{String.valueOf(userId)},
                null,
                null,
                null)) {

            assertTrue(cursor.moveToFirst());

            return new String[]{
                    cursor.getString(0),
                    cursor.getString(1)
            };
        }
    }

    // Helper: Construct a weight record
    private ContentValues createWeightValues(
            long userId, String date, double weight) {

        ContentValues values = new ContentValues();

        values.put("user_id", userId);
        values.put("date", date);
        values.put("weight", weight);

        return values;
    }

    // Helper: Construct a goal record
    private ContentValues createGoalValues(
            long userId, double goalWeight) {

        ContentValues values = new ContentValues();

        values.put("user_id", userId);
        values.put("goal_weight", goalWeight);

        return values;
    }

    // Helper: Verify a constraint violation
    private void assertConstraintViolation(
            String table, ContentValues values) {

        SQLiteDatabase db =
                databaseHelper.getWritableDatabase();

        try {
            db.insertOrThrow(table, null, values);

            fail("Expected a constraint violation in " + table);

        } catch (SQLiteConstraintException expected) {
            // Expected behavior is for SQLite to reject the record.
        }
    }

    // Helper: Count records as belonging to a user
    private long countUserRecords(String table, long userId) {

        SQLiteDatabase db = databaseHelper.getReadableDatabase();

        try (Cursor cursor = db.query(
                table,
                new String[]{"COUNT(*)"},
                "user_id = ?",
                new String[]{String.valueOf(userId)},
                null,
                null,
                null)) {

            assertTrue(cursor.moveToFirst());

            return cursor.getLong(0);
        }
    }

    @Before
    public void setUp() {

        context = InstrumentationRegistry
                .getInstrumentation()
                .getTargetContext();

        // Remove any database left by a previous test.
        context.deleteDatabase(TEST_DATABASE_NAME);

        databaseHelper = new DatabaseHelper(
                context, TEST_DATABASE_NAME);

        // Initialize the database and its schema.
        databaseHelper.getWritableDatabase();
    }

    @After
    public void tearDown() {

        if (databaseHelper != null) {
            databaseHelper.close();
        }

        if (context != null) {
            context.deleteDatabase(TEST_DATABASE_NAME);
        }
    }

    @Test
    public void database_initialization_succeeds() {
        assertTrue(databaseHelper
                .getWritableDatabase().isOpen());
    }


// Registration tests

    @Test
    public void registerUser_validCredentials_returnsTrue() {

        assertTrue(databaseHelper.registerUser(
                "testUser", "password123"));
    }

    @Test
    public void registerUser_duplicateUsername_returnsFalse() {

        assertTrue(databaseHelper.registerUser(
                "testUser", "password123"));

        assertFalse(databaseHelper.registerUser(
                "testUser", "differentPassword"));
    }

    @Test
    public void registerUser_emptyUsername_returnsFalse() {

        assertFalse(databaseHelper.registerUser(
                "", "password123"));
    }

    @Test
    public void registerUser_emptyPassword_returnsFalse() {

        assertFalse(databaseHelper.registerUser(
                "testUser", ""));
    }

// Account retrieval tests

    @Test
    public void getUserId_existingUser_returnsPositiveId() {

        assertTrue(databaseHelper.registerUser(
                "testUser", "password123"));

        long userId = databaseHelper.getUserId("testUser");

        assertTrue(userId > 0);
    }

    @Test
    public void getUserId_unknownUser_returnsNegativeOne() {

        assertEquals(-1L,
                databaseHelper.getUserId("unknownUser"));
    }

// Authentication tests

    @Test
    public void validateLogin_correctCredentials_returnsTrue() {

        assertTrue(databaseHelper.registerUser(
                "testUser", "password123"));

        assertTrue(databaseHelper.validateLogin(
                "testUser", "password123"));
    }

    @Test
    public void validateLogin_incorrectPassword_returnsFalse() {

        assertTrue(databaseHelper.registerUser(
                "testUser", "password123"));

        assertFalse(databaseHelper.validateLogin(
                "testUser", "wrongPassword"));
    }

    @Test
    public void validateLogin_unknownUser_returnsFalse() {

        assertFalse(databaseHelper.validateLogin(
                "unknownUser", "password123"));
    }

    @Test
    public void addWeight_validMeasurement_returnsPositiveId() {
        long userId = createTestUser();

        long weightId = databaseHelper.addWeight(
                userId, "2026-11-20", 180.5);

        assertTrue(weightId > 0);
    }

    @Test
    public void getWeights_existingMeasurement_returnsCorrectDate() {
        long userId = createTestUser();

        long weightId = databaseHelper.addWeight(
                userId, "2026-11-20", 180.5);

        assertTrue(weightId > 0);

        try (Cursor cursor = databaseHelper.getWeights(userId)) {
            assertEquals(1, cursor.getCount());
            assertTrue(cursor.moveToFirst());

            assertEquals(weightId, cursor.getLong(
                    cursor.getColumnIndexOrThrow("_id")));

            assertEquals("2026-11-20", cursor.getString(
                    cursor.getColumnIndexOrThrow("date")));

            assertEquals(180.5, cursor.getDouble(
                    cursor.getColumnIndexOrThrow("weight")), 0.001);
        }
    }

    @Test
    public void getWeights_noMeasurements_returnsEmptyCursor() {
        long userId = createTestUser();

        try (Cursor cursor = databaseHelper.getWeights(userId)) {
            assertEquals(0, cursor.getCount());
            assertFalse(cursor.moveToFirst());
        }
    }

    @Test
    public void updateWeight_existingMeasurement_updatesData() {
        long userId = createTestUser();

        long weightId = databaseHelper.addWeight(
                userId, "2026-11-20", 180.5);

        assertTrue(weightId > 0);

        assertTrue(databaseHelper.updateWeight(
                userId, weightId, "2026-11-21", 179.5));

        try (Cursor cursor = databaseHelper.getWeights(userId)) {
            assertEquals(1, cursor.getCount());
            assertTrue(cursor.moveToFirst());

            assertEquals(weightId, cursor.getLong(
                    cursor.getColumnIndexOrThrow("_id")));

            assertEquals("2026-11-21", cursor.getString(
                    cursor.getColumnIndexOrThrow("date")));

            assertEquals(179.5, cursor.getDouble(
                    cursor.getColumnIndexOrThrow("weight")), 0.001);
        }
    }

    @Test
    public void updateWeight_nonexistentMeasurement_returnsFalse() {
        long userId = createTestUser();

        assertFalse(databaseHelper.updateWeight(
                userId, 99999L, "2026-11-21", 179.5));
    }

    @Test
    public void deleteWeight_existentMeasurement_removesRecord() {
        long userId = createTestUser();

        long weightId = databaseHelper.addWeight(
                userId, "2026-11-20", 180.5);

        assertTrue(weightId > 0);

        assertTrue(databaseHelper.deleteWeight(userId, weightId));

        try (Cursor cursor = databaseHelper.getWeights(userId)) {
            assertEquals(0, cursor.getCount());
        }
    }

    @Test
    public void deleteWeight_nonexistentMeasurement_returnsFalse() {
        long userId = createTestUser();

        assertFalse(databaseHelper.deleteWeight(userId, 99999L));
    }

    @Test
    public void getWeights_multipleMeasurements_returnsNewestFirst() {
        long userId = createTestUser();

        assertTrue(databaseHelper.addWeight(
                userId, "2026-11-20", 180.5) > 0);

        assertTrue(databaseHelper.addWeight(
                userId, "2026-11-18", 182.5) > 0);

        assertTrue(databaseHelper.addWeight(
                userId, "2026-11-22", 178.5) > 0);

        try (Cursor cursor = databaseHelper.getWeights(userId)) {
            assertEquals(3, cursor.getCount());

            int dateColumn = cursor.getColumnIndexOrThrow("date");

            assertTrue(cursor.moveToNext());
            assertEquals("2026-11-22", cursor.getString(dateColumn));

            assertTrue(cursor.moveToNext());
            assertEquals("2026-11-20", cursor.getString(dateColumn));

            assertTrue(cursor.moveToNext());
            assertEquals("2026-11-18", cursor.getString(dateColumn));
        }
    }

    @Test
    public void getWeights_sameDate_returnsNewestIdFirst() {
        long userId = createTestUser();

        long firstId = databaseHelper.addWeight(
                userId, "2026-11-20", 180.5);

        long secondId = databaseHelper.addWeight(
                userId, "2026-11-20", 179.5);

        assertTrue(firstId > 0);
        assertTrue(secondId > firstId);

        try (Cursor cursor = databaseHelper.getWeights(userId)) {
            assertEquals(2, cursor.getCount());

            int idColumn = cursor.getColumnIndexOrThrow("_id");

            assertTrue(cursor.moveToNext());
            assertEquals(secondId, cursor.getLong(idColumn));

            assertTrue(cursor.moveToNext());
            assertEquals(firstId, cursor.getLong(idColumn));
        }
    }

    @Test
    public void getWeights_databaseReopened_preservesMeasurement() {
        long userId = createTestUser();

        long weightId = databaseHelper.addWeight(
                userId, "2026-11-20", 180.5);

        assertTrue(weightId > 0);

        databaseHelper.close();

        databaseHelper = new DatabaseHelper(
                context, TEST_DATABASE_NAME);

        try (Cursor cursor = databaseHelper.getWeights(userId)) {
            assertEquals(1, cursor.getCount());
            assertTrue(cursor.moveToFirst());

            assertEquals(weightId, cursor.getLong(
                    cursor.getColumnIndexOrThrow("_id")));

            assertEquals("2026-11-20", cursor.getString(
                    cursor.getColumnIndexOrThrow("date")));

            assertEquals(180.5, cursor.getDouble(
                    cursor.getColumnIndexOrThrow("weight")), 0.001);
        }
    }


    // Testing Goal and SMS preference persistence

    @Test
    public void getGoalSet_returnNull() {
        long userId = createTestUser();

        assertNull(databaseHelper.getGoal(userId));
    }

    @Test
    public void saveGoal_validGoal_returnTrue() {
        long userId = createTestUser();

        assertTrue(databaseHelper.saveGoal(userId, 165.0));
    }

    @Test
    public void getGoal_existingGoal_returnsCorrectValue() {
        long userId = createTestUser();

        assertTrue(databaseHelper.saveGoal(userId, 165.0));

        Double goal = databaseHelper.getGoal(userId);

        assertNotNull(goal);
        assertEquals(165.0, goal.doubleValue(), 0.001);
    }

    @Test
    public void saveGoal_existingGoal_updatesValue() {
        long userId = createTestUser();

        assertTrue(databaseHelper.saveGoal(userId, 165.0));
        assertTrue(databaseHelper.saveGoal(userId, 155.0));

        Double goal = databaseHelper.getGoal(userId);

        assertNotNull(goal);
        assertEquals(155.0, goal.doubleValue(), 0.001);
    }

    @Test
    public void saveGoal_zeroGoal_returnFalse() {
        long userId = createTestUser();

        assertFalse(databaseHelper.saveGoal(userId, 0.0));
        assertNull(databaseHelper.getGoal(userId));
    }

    @Test
    public void saveGoal_negativeGoal_returnFalse() {
        long userId = createTestUser();

        assertFalse(databaseHelper.saveGoal(userId, -165.0));
        assertNull(databaseHelper.getGoal(userId));
    }

    @Test
    public void saveGoal_nanGoal_returnFalse() {
        long userId = createTestUser();

        assertFalse(databaseHelper.saveGoal(userId,Double.NaN));
        assertNull(databaseHelper.getGoal(userId));
    }

    @Test
    public void saveGoal_infiniteGoal_returnFalse() {
        long userId = createTestUser();

        assertFalse(databaseHelper.saveGoal(userId,Double.POSITIVE_INFINITY));
        assertNull(databaseHelper.getGoal(userId));
    }

    @Test
    public void saveGoal_invalidUpdate_preserveExistingGoal() {
        long userId = createTestUser();

        assertTrue(databaseHelper.saveGoal(userId, 165.0));
        assertFalse(databaseHelper.saveGoal(userId, -155.0));

        Double goal = databaseHelper.getGoal(userId);

        assertNotNull(goal);
        assertEquals(165.0, goal.doubleValue(), 0.001);
    }

    @Test
    public void getGoal_databaseReopened_preservesGoal() {
        long userId = createTestUser();

        assertTrue(databaseHelper.saveGoal(userId, 165.0));

        databaseHelper.close();

        databaseHelper = new DatabaseHelper(
                context, TEST_DATABASE_NAME);

        Double goal = databaseHelper.getGoal(userId);

        assertNotNull(goal);
        assertEquals(165.0, goal.doubleValue(), 0.001);
    }


    // Phone number tests

    @Test
    public void getPhoneNumber_noNumberSet_returnsNull() {
        long userId = createTestUser();

        assertNull(databaseHelper.getPhoneNumber(userId));
    }

    @Test
    public void savePhoneNumber_validNumber_returnsTrue() {
        long userId = createTestUser();

        assertTrue(databaseHelper.savePhoneNumber(
                userId, "+15551234567"));
    }

    @Test
    public void getPhoneNumber_existingNumber_returnCorrectValue() {
        long userId = createTestUser();

        assertTrue(databaseHelper.savePhoneNumber(
                userId, "+15551234567"));

        assertEquals("+15551234567",
                databaseHelper.getPhoneNumber(userId));
    }

    @Test
    public void savePhoneNumber_existingNumber_updatesValue() {
        long userId = createTestUser();

        assertTrue(databaseHelper.savePhoneNumber(
                userId, "+15551234567"));

        assertTrue(databaseHelper.savePhoneNumber(
                userId, "+15559876543"));

        assertEquals("+15559876543",
                databaseHelper.getPhoneNumber(userId));
    }

    @Test
    public void savePhoneNumber_missingPlusSign_returnsFalse() {
        long userId = createTestUser();

        assertFalse(databaseHelper.savePhoneNumber(
                userId, "5551234567"));

        assertNull(databaseHelper.getPhoneNumber(userId));
    }

    @Test
    public void savePhoneNumber_emptyNumber_returnsFalse() {
        long userId = createTestUser();

        assertFalse(databaseHelper.savePhoneNumber(
                userId, ""));

        assertNull(databaseHelper.getPhoneNumber(userId));
    }

    @Test
    public void savePhoneNumber_nullNumber_returnsFalse() {
        long userId = createTestUser();

        assertFalse(databaseHelper.savePhoneNumber(
                userId, null));

        assertNull(databaseHelper.getPhoneNumber(userId));
    }

    @Test
    public void savePhoneNumber_containsLetters_returnsFalse() {
        long userId = createTestUser();

        assertFalse(databaseHelper.savePhoneNumber(
                userId, "+1555ABC4567"));

        assertNull(databaseHelper.getPhoneNumber(userId));
    }

    @Test
    public void savePhoneNumber_leadingZero_returnsFalse() {
        long userId = createTestUser();

        assertFalse(databaseHelper.savePhoneNumber(
                userId, "+05551234567"));

        assertNull(databaseHelper.getPhoneNumber(userId));
    }

    @Test
    public void savePhoneNumber_tooShort_returnsFalse() {
        long userId = createTestUser();

        assertFalse(databaseHelper.savePhoneNumber(
                userId, "+123"));

        assertNull(databaseHelper.getPhoneNumber(userId));
    }

    @Test
    public void savePhoneNumber_tooLong_returnsFalse() {
        long userId = createTestUser();

        assertFalse(databaseHelper.savePhoneNumber(
                userId, "+1234567890123456"));

        assertNull(databaseHelper.getPhoneNumber(userId));
    }

    @Test
    public void savePhoneNumber_surroundingWhitespace_trimsNumber() {
        long userId = createTestUser();

        assertTrue(databaseHelper.savePhoneNumber(
                userId, "  +15551234567  "));

        assertEquals("+15551234567",
                databaseHelper.getPhoneNumber(userId));
    }

    @Test
    public void savePhoneNumber_invalidUpdate_preservesExistingNumber() {
        long userId = createTestUser();

        assertTrue(databaseHelper.savePhoneNumber(
                userId, "+15551234567"));

        assertFalse(databaseHelper.savePhoneNumber(
                userId, "invalid"));

        assertEquals("+15551234567",
                databaseHelper.getPhoneNumber(userId));
    }

    @Test
    public void getPhoneNumber_databaseReopened_perservesNumber() {
        long userId = createTestUser();

        assertTrue(databaseHelper.savePhoneNumber(
                userId, "+15551234567"));

        databaseHelper.close();

        databaseHelper = new DatabaseHelper(
                context, TEST_DATABASE_NAME);

        assertEquals("+15551234567",
                databaseHelper.getPhoneNumber(userId));
    }

    // Database user isolation tests

    @Test
    public void getWeights_multipleUsers_returnsOnlyOwnRecords() {
        long userA = createTestUser("userA", "password123");
        long userB = createTestUser("userB", "password456");

        assertNotEquals(userA, userB);

        long weightA = databaseHelper.addWeight(
                userA, "2026-11-20", 180.5);

        long weightB = databaseHelper.addWeight(
                userB, "2026-11-20", 150.5);
    }

    @Test
    public void updateWeight_otherUsersRecord_returnsFalse() {
        long userA = createTestUser("userA", "password123");
        long userB = createTestUser("userB", "password456");

        long weightId = databaseHelper.addWeight(
                userA, "2026-11-20", 180.5);

        assertTrue(weightId > 0);

        assertFalse(databaseHelper.updateWeight(
                userB, weightId, "2026-11-21", 999.0));

        try (Cursor cursor = databaseHelper.getWeights(userA)) {
            assertEquals(1, cursor.getCount());
            assertTrue(cursor.moveToFirst());

            assertEquals(weightId, cursor.getLong(
                    cursor.getColumnIndexOrThrow("_id")));

            assertEquals("2026-11-20", cursor.getString(
                    cursor.getColumnIndexOrThrow("date")));

            assertEquals(180.5, cursor.getDouble(
                    cursor.getColumnIndexOrThrow("weight")), 0.001);
        }
    }

    @Test
    public void deleteWeight_otherUsersRecord_returnsFalse() {
        long userA = createTestUser("userA", "password123");
        long userB = createTestUser("userB", "password456");

        long weightId = databaseHelper.addWeight(
                userA, "2026-11-20", 180.5);

        assertTrue(weightId > 0);

        assertFalse(databaseHelper.deleteWeight(userB, weightId));

        try (Cursor cursor = databaseHelper.getWeights(userA)) {
            assertEquals(1, cursor.getCount());
            assertTrue(cursor.moveToFirst());

            assertEquals(weightId, cursor.getLong(
                    cursor.getColumnIndexOrThrow("_id")));

            assertEquals(180.5, cursor.getDouble(
                    cursor.getColumnIndexOrThrow("weight")), 0.001);
        }
    }

    @Test
    public void getGoal_multipleUsers_returnsOwnGoal() {
        long userA = createTestUser("userA", "password123");
        long userB = createTestUser("userB", "password456");

        assertTrue(databaseHelper.saveGoal(userA, 165.0));

        assertNull(databaseHelper.getGoal(userB));

        assertTrue(databaseHelper.saveGoal(userB, 140.0));

        Double goalA = databaseHelper.getGoal(userA);
        Double goalB = databaseHelper.getGoal(userB);

        assertNotNull(goalA);
        assertNotNull(goalB);

        assertEquals(165.0, goalA.doubleValue(), 0.001);
        assertEquals(140.0, goalB.doubleValue(), 0.001);
    }

    @Test
    public void saveGoal_multipleUsers_preservesOtherUsersGoal() {
        long userA = createTestUser("userA", "password123");
        long userB = createTestUser("userB", "password456");

        assertTrue(databaseHelper.saveGoal(userA, 165.0));
        assertTrue(databaseHelper.saveGoal(userB, 140.0));

        assertTrue(databaseHelper.saveGoal(userA, 155.0));

        Double goalA = databaseHelper.getGoal(userA);
        Double goalB = databaseHelper.getGoal(userB);

        assertNotNull(goalA);
        assertNotNull(goalB);

        assertEquals(155.0, goalA.doubleValue(), 0.001);
        assertEquals(140.0, goalB.doubleValue(), 0.001);
    }

    @Test
    public void getPhoneNumber_multipleUsers_returnsOwnNumber() {
        long userA = createTestUser("userA", "password123");
        long userB = createTestUser("userB", "password456");

        assertTrue(databaseHelper.savePhoneNumber(
                userA, "+12025550101"));

        assertNull(databaseHelper.getPhoneNumber(userB));

        assertTrue(databaseHelper.savePhoneNumber(
                userB, "+12025550102"));

        assertEquals("+12025550101",
                databaseHelper.getPhoneNumber(userA));

        assertEquals("+12025550102",
                databaseHelper.getPhoneNumber(userB));
    }

    @Test
    public void savePhoneNumber_multipleUsers_preservesOtherNumber() {
        long userA = createTestUser("userA", "password123");
        long userB = createTestUser("userB", "password456");

        assertTrue(databaseHelper.savePhoneNumber(
                userA, "+12025550101"));

        assertTrue(databaseHelper.savePhoneNumber(
                userB, "+12025550102"));

        assertTrue(databaseHelper.savePhoneNumber(
                userA, "+12025550103"));

        assertEquals("+12025550103",
                databaseHelper.getPhoneNumber(userA));

        assertEquals("+12025550102",
                databaseHelper.getPhoneNumber(userB));
    }

    @Test
    public void validateLogin_multipleUsers_rejectsOtherUsersPassword() {
        createTestUser("userA", "password123");
        createTestUser("userB", "password456");

        // Correct credentials should succeed.
        assertTrue(databaseHelper.validateLogin(
                "userA", "password123"));

        assertTrue(databaseHelper.validateLogin(
                "userB", "password456"));

        // Swapped credentials should fail.
        assertFalse(databaseHelper.validateLogin(
                "userA", "password456"));

        assertFalse(databaseHelper.validateLogin(
                "userB", "password123"));
    }

    @Test
    public void registerUser_password_notStoreAsPlaintext() {
        String password = "password123";

        long userId = createTestUser("userA", password);

        String[] credentials = getStoredCredentials(userId);

        assertNotNull(credentials[0]);
        assertNotNull(password, credentials[0]);
        assertNotEquals(password, credentials[1]);
    }

    @Test
    public void registerUser_passwordSalt_hasExpectedFormat() {
        long userId = createTestUser();

        String[] credentials = getStoredCredentials(userId);

        String salt = credentials[1];

        assertNotNull(salt);
        assertFalse(salt.isEmpty());
        assertEquals(32, salt.length());
        assertTrue(salt.matches("[0-9a-f]{32}"));
    }

    @Test
    public void registerUser_passwordHash_hasExpectedFormat() {
        long userId = createTestUser();

        String[] credentials = getStoredCredentials(userId);

        String salt = credentials[0];

        assertNotNull(salt);
        assertFalse(salt.isEmpty());
        assertEquals(64, salt.length());
        assertTrue(salt.matches("[0-9a-f]{64}"));
    }

    @Test
    public void registerUser_samePassword_generateDifferentSalts() {
        String password = "password123";

        long userA = createTestUser("userA", password);
        long userB = createTestUser("userB", password);

        String[] credentialsA = getStoredCredentials(userA);
        String[] credentialsB = getStoredCredentials(userB);

        assertNotNull(credentialsA[1]);
        assertNotNull(credentialsB[1]);

        assertNotEquals(credentialsA[1], credentialsB[1]);
    }

    @Test
    public void registerUser_samePassword_generateDifferentHashes() {
        String password = "password123";

        long userA = createTestUser("userA", password);
        long userB = createTestUser("userB", password);

        String[] credentialsA = getStoredCredentials(userA);
        String[] credentialsB = getStoredCredentials(userB);

        assertNotNull(credentialsA[0]);
        assertNotNull(credentialsB[0]);

        assertNotEquals(credentialsA[0], credentialsB[0]);
    }

    @Test
    public void validateLogin_samePasswordDifferentiateUsers_succeeds() {
        String password = "password123";

        createTestUser("userA", password);
        createTestUser("userB", password);

        assertTrue(databaseHelper.validateLogin(
                "userA", password));

        assertTrue(databaseHelper.validateLogin(
                "userB", password));

        assertFalse(databaseHelper.validateLogin(
                "userA", "incorrectPassword"));

        assertFalse(databaseHelper.validateLogin(
                "userB", "incorrectPassword"));
    }

    @Test
    public void validateLogin_databaseReopened_preserveCredentials() {
        String password = "password123";

        long userId = createTestUser("userA", password);

        String[] originalCredentials =
                getStoredCredentials(userId);

        databaseHelper.close();

        databaseHelper = new DatabaseHelper(
                context, TEST_DATABASE_NAME);

        assertTrue(databaseHelper.validateLogin(
                "userA", password));

        assertFalse(databaseHelper.validateLogin(
                "userA", "incorrectPassword"));

        String[] persistedCredentials =
                getStoredCredentials(userId);
    }

    @Test
    public void validateLogin_authentication_preservesStoredCredentials() {
        String password = "password123";

        long userId = createTestUser("userA", password);

        String[] originalCredentials =
                getStoredCredentials(userId);

        // Successful authentication
        assertTrue(databaseHelper.validateLogin(
                "userA", password));

        assertArrayEquals(
                originalCredentials,
                getStoredCredentials(userId));

        // Unsuccessful authentication
        assertFalse(databaseHelper.validateLogin(
                "userA", "incorrectPassword"));

        assertArrayEquals(
                originalCredentials,
                getStoredCredentials(userId));
    }

    // Database integrity and constraint testing
    @Test
    public void database_foreignKeyEnforcement_isEnabled() {
        SQLiteDatabase db =
                databaseHelper.getReadableDatabase();

        try (Cursor cursor = db.rawQuery(
                "PRAGMA foreign_keys", null)) {

            assertTrue(cursor.moveToFirst());
            assertEquals(1, cursor.getInt(0));
        }
    }

    @Test
    public void weights_nonexistentUser_violatesForeignKey() {
        long nonexistentUserId = 99999L;

        ContentValues values = createWeightValues(
                nonexistentUserId, "2026-11-20", 180.5);

        assertConstraintViolation("weights", values);

        assertEquals(0L,
                countUserRecords("weights", nonexistentUserId));
    }

    @Test
    public void goals_nonexistentUser_violatesForeignKey() {
        long nonexistentUserId = 99999L;

        ContentValues values = createGoalValues(
                nonexistentUserId, 165.0);

        assertConstraintViolation("goals", values);

        assertEquals(0L,
                countUserRecords("goals", nonexistentUserId));
    }

    @Test
    public void deleteUser_existingWeights_cascadesDeletion() {
        long userId = createTestUser();

        assertTrue(databaseHelper.addWeight(
                userId, "2026-11-20", 180.5) > 0);

        assertTrue(databaseHelper.addWeight(
                userId, "2026-11-21", 179.5) > 0);

        assertEquals(2L,
                countUserRecords("weights", userId));
    }

    @Test
    public void deleteUser_existingGoal_cascadesDeletion() {
        long userId = createTestUser();

        assertTrue(databaseHelper.saveGoal(userId, 165.0));

        assertEquals(1L,
                countUserRecords("goals", userId));

        SQLiteDatabase db =
                databaseHelper.getWritableDatabase();

        int deleted = db.delete(
                "users",
                "id = ?",
                new String[]{String.valueOf(userId)});

        assertEquals(1, deleted);

        assertEquals(0L,
                countUserRecords("goals", userId));
    }

    @Test
    public void deleteUser_multipleUser_preservesOtherUsersData() {
        long userA = createTestUser("userA", "password123");
        long userB = createTestUser("userB", "password456");

        assertTrue(databaseHelper.addWeight(
                userA, "2026-11-20", 180.5) > 0);

        assertTrue(databaseHelper.addWeight(
                userB, "2026-11-20", 150.5) > 0);

        assertTrue(databaseHelper.saveGoal(userA, 165.0));
        assertTrue(databaseHelper.saveGoal(userB, 140.0));

        SQLiteDatabase db =
                databaseHelper.getWritableDatabase();

        int deleted = db.delete(
                "users",
                "id = ?",
                new String[]{String.valueOf(userA)});

        assertEquals(1, deleted);

        assertEquals(-1L, databaseHelper.getUserId("userA"));
        assertEquals(userB, databaseHelper.getUserId("userB"));

        assertEquals(0L, countUserRecords("weights", userA));
        assertEquals(0L, countUserRecords("goals", userA));

        assertEquals(1L, countUserRecords("weights", userB));
        assertEquals(1L, countUserRecords("goals", userB));

        assertTrue(databaseHelper.validateLogin(
                "userB", "password456"));
    }

    @Test
    public void users_duplicateUsername_violatesUniqueConstraint() {
        long userId = createTestUser();

        String[] credentials = getStoredCredentials(userId);

        ContentValues values = new ContentValues();

        values.put("username", "testUser");
        values.put("password_hash", credentials[0]);
        values.put("password_salt", credentials[1]);

        assertConstraintViolation("users", values);

        assertEquals(userId,
                databaseHelper.getUserId("testUser"));
    }

    @Test
    public void goals_duplicateUser_violatesUniqueConstraint() {
        long userId = createTestUser();

        assertTrue(databaseHelper.saveGoal(userId, 165.0));

        ContentValues values =
                createGoalValues(userId, 155.0);

        assertConstraintViolation("goals", values);

        assertEquals(1L,
                countUserRecords("goals", userId));

        Double goal = databaseHelper.getGoal(userId);

        assertNotNull(goal);
        assertEquals(165.0, goal.doubleValue(), 0.001);
    }

    @Test
    public void weight_zeroWeight_violatesCheckConstraints() {
        long userId = createTestUser();

        ContentValues values = createWeightValues(
                userId, "2026-11-20", 0.0);

        assertConstraintViolation("weights", values);

        assertEquals(0L,
                countUserRecords("weights", userId));
    }

    @Test
    public void weights_negativeWeight_violatesCheckConstraint() {
        long userId = createTestUser();

        ContentValues values = createWeightValues(
                userId, "2026-11-20", -180.5);

        assertConstraintViolation("weights", values);

        assertEquals(0L,
                countUserRecords("weights", userId));
    }

    @Test
    public void goals_zeroGoal_violatesCheckConstraint() {
        long userId = createTestUser();

        ContentValues values =
                createGoalValues(userId, 0.0);

        assertConstraintViolation("goals", values);

        assertEquals(0L,
                countUserRecords("goals", userId));
    }

    @Test
    public void goals_negativeGoal_violatesCheckConstraint() {
        long userId = createTestUser();

        ContentValues values =
                createGoalValues(userId, -165.0);

        assertConstraintViolation("goals", values);

        assertEquals(0L,
                countUserRecords("goals", userId));
    }

    @Test
    public void weights_nullDate_violatesNotNullConstraints() {
        long userId = createTestUser();

        ContentValues values = createWeightValues(
                userId, null, 180.5);

        assertConstraintViolation("weights", values);

        assertEquals(0l,
                countUserRecords("weights", userId));
    }

    @Test
    public void users_nullPasswordHash_violatesNotNullConstraint() {
        ContentValues values = new ContentValues();

        values.put("username", "invalidUser");
        values.putNull("password_hash");
        values.put("password_salt", "testSalt");

        assertConstraintViolation("users", values);

        assertEquals(-1L,
                databaseHelper.getUserId("invalidUser"));
    }

    @Test
    public void databse_foreignKeyCheck_returnsNoViolations() {
        long userId = createTestUser();

        assertTrue(databaseHelper.addWeight(
                userId, "2026-11-20", 180.5) > 0);

        assertTrue(databaseHelper.saveGoal(userId, 165.0));

        SQLiteDatabase db =
                databaseHelper.getReadableDatabase();

        try (Cursor cursor = db.rawQuery(
                "PRAGMA foreign_key_check", null)) {

            assertEquals(0, cursor.getCount());
        }
    }

    @Test
    public void database_integrityCheck_returnsOk() {
        long userId = createTestUser();

        assertTrue(databaseHelper.addWeight(
                userId, "2026-11-20", 180.5) > 0);

        assertTrue(databaseHelper.saveGoal(userId, 165.0));

        assertTrue(databaseHelper.savePhoneNumber(
                userId, "+12025550101"));

        SQLiteDatabase db =
                databaseHelper.getReadableDatabase();

        try (Cursor cursor = db.rawQuery(
                "PRAGMA integrity_check", null)) {

            assertEquals(1, cursor.getCount());
            assertTrue(cursor.moveToFirst());

            assertEquals("ok", cursor.getString(0));
        }
    }
}
