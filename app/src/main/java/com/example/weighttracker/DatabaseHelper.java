package com.example.weighttracker;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.ArrayList;
import java.util.List;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

public class DatabaseHelper extends SQLiteOpenHelper {

    private static final String DATABASE_NAME = "WeightTracker.db";
    private static final int DATABASE_VERSION = 3;

    private static final String TABLE_USERS = "users";
    private static final String TABLE_WEIGHTS = "weights";
    private static final String TABLE_GOALS = "goals";
    private static final String TABLE_NOTIFICATIONS = "notifications";

    private static final int HASH_ITERATIONS = 120000;
    private static final int HASH_BITS = 256;

    public DatabaseHelper(Context context) {
        this(context, DATABASE_NAME);
    }

    /**
     * Allows a separate database to be supplied for integration testing
     */
    DatabaseHelper(Context context, String databaseName) {
        super(context, databaseName, null, DATABASE_VERSION);
    }

    @Override
    public void onConfigure(SQLiteDatabase db) {
        super.onConfigure(db);
        db.setForeignKeyConstraintsEnabled(true);
    }

    /**
     * Creates the notifications table with referential integrity
     * and constraints governing notification read status.
     */
    private void createNotificationsTable(SQLiteDatabase db) {
        db.execSQL(
                "CREATE TABLE notifications (" +
                        "notification_id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                        "user_id INTEGER NOT NULL, " +
                        "message TEXT NOT NULL " +
                        "CHECK(length(trim(message)) > 0), " +
                        "created_at INTEGER NOT NULL " +
                        "CHECK(created_at > 0), " +
                        "is_read INTEGER NOT NULL DEFAULT 0 " +
                        "CHECK(is_read IN (0, 1)), " +
                        "read_at INTEGER, " +

                        "CHECK(" +
                        "(is_read = 0 AND read_at IS NULL) OR " +
                        "(is_read = 1 AND read_at IS NOT NULL " +
                        "AND read_at >= created_at)" +
                        "), " +

                        "FOREIGN KEY(user_id) REFERENCES users(id) " +
                        "ON DELETE CASCADE)"
        );
    }

    /**
     * Creates composite indexes supporting user-scoped
     * chronological queries
     */
    private void createIndexes(SQLiteDatabase db) {
        db.execSQL(
                "CREATE INDEX IF NOT EXISTS idx_weights_user_date " +
                        "ON weights(user_id, date DESC, id DESC)"
        );

        db.execSQL(
                "CREATE INDEX IF NOT EXISTS idx_notifications_user_created " +
                        "ON notifications(" +
                        "user_id, created_at DESC, notification_id DESC)"
        );
    }

    @Override
    public void onCreate(SQLiteDatabase db) {

        // Store user accounts and password verification data.
        db.execSQL(
                "CREATE TABLE users (" +
                        "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                        "username TEXT NOT NULL UNIQUE, " +
                        "password_hash TEXT NOT NULL, " +
                        "password_salt TEXT NOT NULL, " +
                        "phone_number TEXT)"
        );

        // Store daily weight measurements for each user.
        db.execSQL(
                "CREATE TABLE weights (" +
                        "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                        "user_id INTEGER NOT NULL, " +
                        "date TEXT NOT NULL, " +
                        "weight REAL NOT NULL CHECK(weight > 0), " +
                        "FOREIGN KEY(user_id) REFERENCES users(id) " +
                        "ON DELETE CASCADE)"
        );

        // Each user has at most one current goal weight.
        db.execSQL(
                "CREATE TABLE goals (" +
                        "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                        "user_id INTEGER NOT NULL UNIQUE, " +
                        "goal_weight REAL NOT NULL " +
                        "CHECK(goal_weight > 0), " +
                        "FOREIGN KEY(user_id) REFERENCES users(id) " +
                        "ON DELETE CASCADE)"
        );

        // Create persistent notification storage.
        createNotificationsTable(db);

        // Optimizes frequently executed historical queries.
        createIndexes(db);
    }

    @Override
    public void onUpgrade(SQLiteDatabase db,
                          int oldVersion,
                          int newVersion) {

        // Version 1 to version 2:
        // Preserve existing accounts and records.
        if (oldVersion < 2) {
            db.execSQL(
                    "ALTER TABLE users ADD COLUMN phone_number TEXT"
            );
        }

        // Version 2 to 3
        // Introduce notification storage and query indexes.
        if (oldVersion < 3) {
            createNotificationsTable(db);
            createIndexes(db);
        }
    }

    // Generate random salt bytes for a new account.
    private byte[] generateSalt() {
        byte[] salt = new byte[16];
        new SecureRandom().nextBytes(salt);
        return salt;
    }

    private String toHex(byte[] bytes) {
        StringBuilder result = new StringBuilder();

        for (byte value : bytes) {
            result.append(String.format("%02x", value & 0xff));
        }

        return result.toString();
    }

    private byte[] fromHex(String hex) {
        if (hex.length() % 2 != 0) {
            throw new IllegalArgumentException("Invalid hex");
        }

        byte[] result = new byte[hex.length() / 2];

        for (int i = 0; i < result.length; i++) {
            int index = i * 2;
            int value = Character.digit(hex.charAt(index), 16) * 16
                    + Character.digit(hex.charAt(index + 1), 16);

            if (value < 0) {
                throw new IllegalArgumentException("Invalid hex");
            }

            result[i] = (byte) value;
        }

        return result;
    }

    // Derive a password hash using PBKDF2.
    private byte[] hashPassword(char[] password, byte[] salt) {
        PBEKeySpec spec = new PBEKeySpec(
                password, salt, HASH_ITERATIONS, HASH_BITS);

        try {
            SecretKeyFactory factory =
                    SecretKeyFactory.getInstance(
                            "PBKDF2WithHmacSHA256");

            return factory.generateSecret(spec).getEncoded();

        } catch (Exception e) {
            throw new IllegalStateException(
                    "Password hashing failed", e);
        } finally {
            spec.clearPassword();
        }
    }

    // Register a new user. Returns false for duplicate usernames.
    public boolean registerUser(String username, String password) {
        username = username.trim();

        if (username.isEmpty() || password.isEmpty()) {
            return false;
        }

        if (getUserId(username) != -1) {
            return false;
        }

        byte[] salt = generateSalt();
        char[] passwordChars = password.toCharArray();

        byte[] hash;

        try {
            hash = hashPassword(passwordChars, salt);
        } finally {
            Arrays.fill(passwordChars, '\0');
        }

        ContentValues values = new ContentValues();
        values.put("username", username);
        values.put("password_hash", toHex(hash));
        values.put("password_salt", toHex(salt));

        long result = getWritableDatabase().insert(
                TABLE_USERS, null, values);

        return result != -1;
    }

    // Return the account ID or -1 if the username is unknown.
    public long getUserId(String username) {
        try (Cursor cursor = getReadableDatabase().query(
                TABLE_USERS,
                new String[]{"id"},
                "username = ?",
                new String[]{username.trim()},
                null, null, null)) {

            if (cursor.moveToFirst()) {
                return cursor.getLong(0);
            }
        }

        return -1;
    }

    // Verify a username/password pair.
    public boolean validateLogin(String username, String password) {
        try (Cursor cursor = getReadableDatabase().query(
                TABLE_USERS,
                new String[]{"password_hash", "password_salt"},
                "username = ?",
                new String[]{username.trim()},
                null, null, null)) {

            if (!cursor.moveToFirst()) {
                return false;
            }

            byte[] expected = fromHex(cursor.getString(0));
            byte[] salt = fromHex(cursor.getString(1));

            char[] passwordChars = password.toCharArray();
            byte[] actual;

            try {
                actual = hashPassword(passwordChars, salt);
            } finally {
                Arrays.fill(passwordChars, '\0');
            }

            return MessageDigest.isEqual(expected, actual);
        }
    }

    // CREATE: Add a daily weight record.
    public long addWeight(long userId, String date, double weight) {
        if (userId <= 0 || date == null ||
                date.trim().isEmpty() ||
                !Double.isFinite(weight) || weight <= 0) {
            return -1;
        }

        ContentValues values = new ContentValues();
        values.put("user_id", userId);
        values.put("date", date.trim());
        values.put("weight", weight);

        return getWritableDatabase().insert(
                TABLE_WEIGHTS, null, values);
    }

    // READ: Return a user's records, newest first.
    // The caller must close the returned Cursor.
    public Cursor getWeights(long userId) {
        return getReadableDatabase().query(
                TABLE_WEIGHTS,
                new String[]{"id AS _id", "date", "weight"},
                "user_id = ?",
                new String[]{String.valueOf(userId)},
                null, null,
                "date DESC, id DESC");
    }

    // UPDATE: Change an existing weight record.
    public boolean updateWeight(long userId, long weightId,
                                String date, double weight) {
        if (userId <= 0 || weightId <= 0 ||
                date == null || date.trim().isEmpty() ||
                !Double.isFinite(weight) || weight <= 0) {
            return false;
        }

        ContentValues values = new ContentValues();
        values.put("date", date.trim());
        values.put("weight", weight);

        int rows = getWritableDatabase().update(
                TABLE_WEIGHTS,
                values,
                "id = ? AND user_id = ?",
                new String[]{
                        String.valueOf(weightId),
                        String.valueOf(userId)
                });

        return rows > 0;
    }

    // DELETE: Remove a weight record belonging to the user.
    public boolean deleteWeight(long userId, long weightId) {
        int rows = getWritableDatabase().delete(
                TABLE_WEIGHTS,
                "id = ? AND user_id = ?",
                new String[]{
                        String.valueOf(weightId),
                        String.valueOf(userId)
                });

        return rows > 0;
    }

    // CREATE/UPDATE: Store the user's current goal weight.
    public boolean saveGoal(long userId, double goalWeight) {
        if (userId <= 0 || !Double.isFinite(goalWeight)
                || goalWeight <= 0) {
            return false;
        }

        ContentValues values = new ContentValues();
        values.put("user_id", userId);
        values.put("goal_weight", goalWeight);

        long result = getWritableDatabase().insertWithOnConflict(
                TABLE_GOALS,
                null,
                values,
                SQLiteDatabase.CONFLICT_REPLACE);

        return result != -1;
    }

    // READ: Return the goal, or null if none has been set.
    public Double getGoal(long userId) {
        try (Cursor cursor = getReadableDatabase().query(
                TABLE_GOALS,
                new String[]{"goal_weight"},
                "user_id = ?",
                new String[]{String.valueOf(userId)},
                null, null, null)) {

            if (cursor.moveToFirst()) {
                return cursor.getDouble(0);
            }
        }

        return null;
    }


    // Save the SMS destination for a specific user.
    public boolean savePhoneNumber(long userId, String phoneNumber) {

        if (userId <= 0 || phoneNumber == null) {
            return false;
        }

        String number = phoneNumber.trim();

        // Require international format, such as +15551234567.
        if (!number.matches("\\+[1-9][0-9]{7,14}")) {
            return false;
        }

        ContentValues values = new ContentValues();
        values.put("phone_number", number);

        int rows = getWritableDatabase().update(
                TABLE_USERS,
                values,
                "id = ?",
                new String[]{String.valueOf(userId)}
        );

        return rows > 0;
    }

    // Retrieve the user's saved SMS destination.
    public String getPhoneNumber(long userId) {

        try (Cursor cursor = getReadableDatabase().query(
                TABLE_USERS,
                new String[]{"phone_number"},
                "id = ?",
                new String[]{String.valueOf(userId)},
                null, null, null)) {

            if (cursor.moveToFirst()) {
                return cursor.getString(0);
            }
        }

        return null;
    }

    /**
     * Creates an unread notification for a user.
     *
     * Returns the generated notifcations ID, or -1 on failure.
     */
    public long addNotification(long userId, String message) {

        if (userId <= 0 ||
                message == null ||
                message.trim().isEmpty()) {
            return -1;
        }

        ContentValues values = new ContentValues();

        values.put("user_id", userId);
        values.put("message", message.trim());
        values.put("created_at", System.currentTimeMillis());
        values.put("is_read", 0);
        values.putNull("read_at");

        return getWritableDatabase().insert(
                TABLE_NOTIFICATIONS,
                null,
                values
        );
    }

    /**
     * Returns a user's notifications, newest first.
     *
     * The caller must close the returned Cursor.
     */
    public Cursor getNotifications(long userId) {

        return getReadableDatabase().query(
                TABLE_NOTIFICATIONS,
                new String[]{
                        "notification_id AS _id",
                        "message",
                        "created_at",
                        "is_read",
                        "read_at"
                },
                "user_id = ?",
                new String[]{String.valueOf(userId)},
                null,
                null,
                "created_at DESC, notification_id DESC"
        );
    }

    /**
     * Marks an unread notification as read.
     *
     * Returns true only if an unread notification belonging
     * to the specified user was successfully updated.
     */
    public boolean markNotificationAsRead(
            long userId, long notificationId) {

        if (userId <= 0 || notificationId <= 0) {
            return false;
        }

        SQLiteDatabase db = getWritableDatabase();

        try (android.database.sqlite.SQLiteStatement statement =
                     db.compileStatement(
                             "UPDATE notifications " +
                                     "SET is_read = 1, " +
                                     "read_at = MAX(created_at, ?) " +
                                     "WHERE notification_id = ? " +
                                     "AND user_id = ? " +
                                     "AND is_read = 0")) {

            statement.bindLong(1, System.currentTimeMillis());
            statement.bindLong(2, notificationId);
            statement.bindLong(3, userId);

            return statement.executeUpdateDelete() == 1;
        }
    }

    /**
     * Deletes a notification belonging to the specified user.
     */
    public boolean deleteNotification(
            long userId, long notificationId) {

        if (userId <= 0 || notificationId <= 0) {
            return false;
        }

        int rowsDeleted = getWritableDatabase().delete(
                TABLE_NOTIFICATIONS,
                "notification_id = ? AND user_id = ?",
                new String[]{
                        String.valueOf(notificationId),
                        String.valueOf(userId)
                }
        );

        return rowsDeleted == 1;
    }

    /**
     * Returns the number of unread notifications for a user.
     */
    public int getUnreadNotificationCount(long userId) {

        if (userId <= 0) {
            return 0;
        }

        try (Cursor cursor = getReadableDatabase().rawQuery(
                "SELECT COUNT(*) FROM notifications " +
                        "WHERE user_id = ? AND is_read = 0",
                new String[]{String.valueOf(userId)})) {

            if (cursor.moveToFirst()) {
                return cursor.getInt(0);
            }
        }

        return 0;
    }

    /**
     * Creates a consistent, user-scoped Logical database snapshot.
     *
     * All records are extracted within a single transactions.
     * Account credentials, phone numbers, and database primary
     * keys are deliberately excluded from the resulting backup.
     *
     * The caller must supply the authenticated user's ID.
     */
    public BackupData createBackupSnapshot(long userId) {

        if (userId <= 0) {
            throw new IllegalArgumentException(
                    "Invalid user ID."
            );
        }

        SQLiteDatabase db = getWritableDatabase();

        String[] selectionArgs = {
                String.valueOf(userId)
        };

        db.beginTransactionNonExclusive();

        try {

            // Verify that the requested account exists.
            requireExistingUser(db, userId);

            long exportedAt = System.currentTimeMillis();

            List<BackupData.WeightRecord> weights =
                    new ArrayList<>();

            List<BackupData.NotificationRecord> notifications =
                    new ArrayList<>();

            Double goalWeight = null;

            // Extract weight records in chronological order.
            try (Cursor cursor = db.query(
                    TABLE_WEIGHTS,
                    new String[]{"date", "weight"},
                    "user_id = ?",
                    selectionArgs,
                    null,
                    null,
                    "date ASC, id ASC",
                    String.valueOf(
                            BackupData.MAX_WEIGHT_RECORDS + 1
                    ))) {

                while (cursor.moveToNext()) {

                    if (weights.size() >=
                            BackupData.MAX_WEIGHT_RECORDS) {

                        throw new IllegalStateException(
                                "Too many weight records to export."
                        );
                    }

                    weights.add(
                            new BackupData.WeightRecord(
                                    cursor.getString(0),
                                    cursor.getDouble(1)
                            )
                    );
                }
            }

            // Extract the optional goal weight.
            try (Cursor cursor = db.query(
                    TABLE_GOALS,
                    new String[]{"goal_weight"},
                    "user_id = ?",
                    selectionArgs,
                    null,
                    null,
                    null)) {

                if (cursor.moveToFirst()) {
                    goalWeight = cursor.getDouble(0);
                }
            }

            // Extract notifications in chronological order.
            try (Cursor cursor = db.query(
                    TABLE_NOTIFICATIONS,
                    new String[]{
                            "message",
                            "created_at",
                            "is_read",
                            "read_at"
                    },
                    "user_id = ?",
                    selectionArgs,
                    null,
                    null,
                    "created_at ASC, notification_id ASC",
                    String.valueOf(
                            BackupData.MAX_NOTIFICATIONS + 1
                    ))) {

                while (cursor.moveToNext()) {

                    if (notifications.size() >=
                            BackupData.MAX_NOTIFICATIONS) {

                        throw new IllegalStateException(
                                "Too many notifications to export."
                        );
                    }

                    int readStatus = cursor.getInt(2);

                    if (readStatus != 0 && readStatus != 1) {

                        throw new IllegalStateException(
                                "Invalid notification read status."
                        );
                    }

                    Long readAt = cursor.isNull(3)
                            ? null
                            : cursor.getLong(3);

                    notifications.add(
                            new BackupData.NotificationRecord(
                                    cursor.getString(0),
                                    cursor.getLong(1),
                                    readStatus == 1,
                                    readAt
                            )
                    );
                }
            }

            // Construct and validate the complete snapshot.
            BackupData snapshot = new BackupData(
                    exportedAt,
                    weights,
                    goalWeight,
                    notifications
            );

            db.setTransactionSuccessful();

            return snapshot;

        } finally {

            db.endTransaction();
        }
    }

    /**
     * Verifies that an account exists within the supplied
     * database transaction.
     *
     * Shared by backup extraction and restoration operations.
     */
    private void requireExistingUser(
            SQLiteDatabase db,
            long userId) {

        try (Cursor cursor = db.query(
                TABLE_USERS,
                new String[]{"id"},
                "id = ?",
                new String[]{String.valueOf(userId)},
                null,
                null,
                null,
                "1")) {

            if (!cursor.moveToFirst()) {

                throw new IllegalArgumentException(
                        "User account does not exist."
                );
            }
        }
    }

    /**
     * Atomically replaces a user's weight records, goal,
     * and notification history with a validated backup.
     *
     * Account credentials and phone numbers are preserved.
     * Other users' records are not modified.
     *
     * If any database operation fails, the entire
     * restoration transaction is rolled back.
     *
     * The caller must supply the authenticated user's ID
     * and obtain confirmation before invoking this method.
     */
    public void restoreBackupSnapshot(
            long userId,
            BackupData backup) {

        if (userId <= 0) {
            throw new IllegalArgumentException(
                    "Invalid user ID."
            );
        }

        if (backup == null) {
            throw new IllegalArgumentException(
                    "Backup data is required."
            );
        }

        SQLiteDatabase db = getWritableDatabase();

        String[] selectionArgs = {
                String.valueOf(userId)
        };

        db.beginTransactionNonExclusive();

        try {

            // Verify the destination account exists.
            requireExistingUser(db, userId);

            // Remove only the destination user's existing data.
            db.delete(
                    TABLE_WEIGHTS,
                    "user_id = ?",
                    selectionArgs
            );

            db.delete(
                    TABLE_GOALS,
                    "user_id = ?",
                    selectionArgs
            );

            db.delete(
                    TABLE_NOTIFICATIONS,
                    "user_id = ?",
                    selectionArgs
            );

            // Restore weight measurements.
            for (BackupData.WeightRecord record :
                    backup.getWeights()) {

                ContentValues values = new ContentValues();

                values.put("user_id", userId);
                values.put("date", record.getDate());
                values.put("weight", record.getWeight());

                db.insertOrThrow(
                        TABLE_WEIGHTS,
                        null,
                        values
                );
            }

            // Restore the optional goal weight.
            if (backup.getGoalWeight() != null) {

                ContentValues values = new ContentValues();

                values.put("user_id", userId);

                values.put(
                        "goal_weight",
                        backup.getGoalWeight()
                );

                db.insertOrThrow(
                        TABLE_GOALS,
                        null,
                        values
                );
            }

            // Restore notification history and read states.
            for (BackupData.NotificationRecord record :
                    backup.getNotifications()) {

                ContentValues values = new ContentValues();

                values.put("user_id", userId);
                values.put("message", record.getMessage());
                values.put("created_at", record.getCreatedAt());

                values.put(
                        "is_read",
                        record.isRead() ? 1 : 0
                );

                if (record.getReadAt() == null) {

                    values.putNull("read_at");

                } else {

                    values.put(
                            "read_at",
                            record.getReadAt()
                    );
                }

                db.insertOrThrow(
                        TABLE_NOTIFICATIONS,
                        null,
                        values
                );
            }

            // Commit only after every operation succeeds.
            db.setTransactionSuccessful();

        } finally {

            // Rolls back if the transaction was not
            // marked as successful.
            db.endTransaction();
        }
    }
}
