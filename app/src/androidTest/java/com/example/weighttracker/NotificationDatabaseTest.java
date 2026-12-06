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
public class NotificationDatabaseTest {

    private static final String DATABASE_NAME =
            "WeightTrackerNotificationTest.db";

    private Context context;

    private DatabaseHelper helper;

    private long userId;

    private long otherUserId;

    @Before
    public void setUp() {

        context = InstrumentationRegistry
                .getInstrumentation()
                .getTargetContext();

        context.deleteDatabase(DATABASE_NAME);

        helper = new DatabaseHelper(
                context,
                DATABASE_NAME
        );

        assertTrue(helper.registerUser(
                "NotificationUser",
                "NotificationTest123!"
        ));

        assertTrue(helper.registerUser(
                "OtherNotificationUser",
                "NotificationTest456!"
        ));

        userId = helper.getUserId(
                "NotificationUser"
        );

        otherUserId = helper.getUserId(
                "OtherNotificationUser"
        );

        assertTrue(userId > 0);

        assertTrue(otherUserId > 0);

        assertNotEquals(userId, otherUserId);
    }

    @After
    public void tearDown() {

        if (helper != null) {

            helper.close();
        }

        context.deleteDatabase(DATABASE_NAME);
    }

    /**
     * Verifies that new notifications contain the
     * expected message, timestamp, and unread status.
     */
    @Test
    public void addNotification_createsUnreadRecord() {

        long notificationId = helper.addNotification(
                userId,
                "Goal reached!"
        );

        assertTrue(notificationId > 0);

        assertEquals(
                1,
                helper.getUnreadNotificationCount(userId)
        );

        try (Cursor cursor =
                     helper.getNotifications(userId)) {

            assertEquals(1, cursor.getCount());

            assertTrue(cursor.moveToFirst());

            assertEquals(
                    notificationId,
                    cursor.getLong(
                            cursor.getColumnIndexOrThrow("_id")
                    )
            );

            assertEquals(
                    "Goal reached!",
                    cursor.getString(
                            cursor.getColumnIndexOrThrow("message")
                    )
            );

            assertTrue(
                    cursor.getLong(
                            cursor.getColumnIndexOrThrow("created_at")
                    ) > 0
            );

            assertEquals(
                    0,
                    cursor.getInt(
                            cursor.getColumnIndexOrThrow("is_read")
                    )
            );

            assertTrue(
                    cursor.isNull(
                            cursor.getColumnIndexOrThrow("read_at")
                    )
            );
        }
    }

    /**
     * Verifies rejection of invalid notification input.
     */
    @Test
    public void addNotification_rejectsInvalidInput() {

        assertEquals(
                -1L,
                helper.addNotification(userId, null)
        );

        assertEquals(
                -1L,
                helper.addNotification(userId, "")
        );

        assertEquals(
                -1L,
                helper.addNotification(userId, "   ")
        );

        assertEquals(
                -1L,
                helper.addNotification(0, "Invalid user")
        );

        assertEquals(
                -1L,
                helper.addNotification(-1, "Invalid user")
        );

        try (Cursor cursor =
                     helper.getNotifications(userId)) {

            assertEquals(0, cursor.getCount());
        }
    }

    /**
     * Verifies chronological ordering and deterministic
     * ordering when timestamps are identical.
     */
    @Test
    public void getNotifications_returnsNewestFirst() {

        long firstId = helper.addNotification(
                userId,
                "First notification"
        );

        long secondId = helper.addNotification(
                userId,
                "Second notification"
        );

        long thirdId = helper.addNotification(
                userId,
                "Third notification"
        );

        assertTrue(firstId > 0);

        assertTrue(secondId > firstId);

        assertTrue(thirdId > secondId);

        SQLiteDatabase db =
                helper.getWritableDatabase();

        // Explicit timestamps make the test deterministic.
        db.execSQL(
                "UPDATE notifications " +
                        "SET created_at = ? " +
                        "WHERE notification_id = ?",
                new Object[]{2000L, firstId}
        );

        db.execSQL(
                "UPDATE notifications " +
                        "SET created_at = ? " +
                        "WHERE notification_id = ?",
                new Object[]{1000L, secondId}
        );

        db.execSQL(
                "UPDATE notifications " +
                        "SET created_at = ? " +
                        "WHERE notification_id = ?",
                new Object[]{2000L, thirdId}
        );

        try (Cursor cursor =
                     helper.getNotifications(userId)) {

            assertEquals(3, cursor.getCount());

            int idColumn =
                    cursor.getColumnIndexOrThrow("_id");

            assertTrue(cursor.moveToFirst());

            assertEquals(
                    thirdId,
                    cursor.getLong(idColumn)
            );

            assertTrue(cursor.moveToNext());

            assertEquals(
                    firstId,
                    cursor.getLong(idColumn)
            );

            assertTrue(cursor.moveToNext());

            assertEquals(
                    secondId,
                    cursor.getLong(idColumn)
            );

            assertFalse(cursor.moveToNext());
        }
    }

    /**
     * Verifies read status, timestamp consistency,
     * unread counting, and repeated update behavior.
     */
    @Test
    public void markNotificationAsRead_updatesMetadata() {

        long notificationId = helper.addNotification(
                userId,
                "Read status test"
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

        long originalReadAt;

        try (Cursor cursor =
                     helper.getNotifications(userId)) {

            assertTrue(cursor.moveToFirst());

            assertEquals(
                    1,
                    cursor.getInt(
                            cursor.getColumnIndexOrThrow("is_read")
                    )
            );

            long createdAt = cursor.getLong(
                    cursor.getColumnIndexOrThrow("created_at")
            );

            int readAtColumn =
                    cursor.getColumnIndexOrThrow("read_at");

            assertFalse(cursor.isNull(readAtColumn));

            originalReadAt =
                    cursor.getLong(readAtColumn);

            assertTrue(originalReadAt >= createdAt);
        }

        // Repeated updates must not change read metadata.
        assertFalse(helper.markNotificationAsRead(
                userId,
                notificationId
        ));

        try (Cursor cursor =
                     helper.getNotifications(userId)) {

            assertTrue(cursor.moveToFirst());

            assertEquals(
                    originalReadAt,
                    cursor.getLong(
                            cursor.getColumnIndexOrThrow("read_at")
                    )
            );
        }
    }

    /**
     * Verifies notification deletion and unread counting.
     */
    @Test
    public void deleteNotification_removesCorrectRecord() {

        long firstId = helper.addNotification(
                userId,
                "Notification to delete"
        );

        long secondId = helper.addNotification(
                userId,
                "Notification to preserve"
        );

        assertTrue(firstId > 0);

        assertTrue(secondId > 0);

        assertEquals(
                2,
                helper.getUnreadNotificationCount(userId)
        );

        assertTrue(helper.deleteNotification(
                userId,
                firstId
        ));

        assertFalse(helper.deleteNotification(
                userId,
                firstId
        ));

        assertEquals(
                1,
                helper.getUnreadNotificationCount(userId)
        );

        try (Cursor cursor =
                     helper.getNotifications(userId)) {

            assertEquals(1, cursor.getCount());

            assertTrue(cursor.moveToFirst());

            assertEquals(
                    secondId,
                    cursor.getLong(
                            cursor.getColumnIndexOrThrow("_id")
                    )
            );
        }
    }

    /**
     * Verifies that notification operations cannot
     * modify records belonging to another user.
     */
    @Test
    public void notificationOperations_preserveAccountIsolation() {

        long firstId = helper.addNotification(
                userId,
                "First user's notification"
        );

        long otherId = helper.addNotification(
                otherUserId,
                "Other user's notification"
        );

        assertTrue(firstId > 0);

        assertTrue(otherId > 0);

        assertFalse(helper.markNotificationAsRead(
                userId,
                otherId
        ));

        assertFalse(helper.deleteNotification(
                userId,
                otherId
        ));

        assertFalse(helper.markNotificationAsRead(
                otherUserId,
                firstId
        ));

        assertFalse(helper.deleteNotification(
                otherUserId,
                firstId
        ));

        assertEquals(
                1,
                helper.getUnreadNotificationCount(userId)
        );

        assertEquals(
                1,
                helper.getUnreadNotificationCount(otherUserId)
        );

        try (Cursor cursor =
                     helper.getNotifications(userId)) {

            assertEquals(1, cursor.getCount());

            assertTrue(cursor.moveToFirst());

            assertEquals(
                    firstId,
                    cursor.getLong(
                            cursor.getColumnIndexOrThrow("_id")
                    )
            );
        }

        try (Cursor cursor =
                     helper.getNotifications(otherUserId)) {

            assertEquals(1, cursor.getCount());

            assertTrue(cursor.moveToFirst());

            assertEquals(
                    otherId,
                    cursor.getLong(
                            cursor.getColumnIndexOrThrow("_id")
                    )
            );
        }
    }

    /**
     * Verifies persistence after closing and reopening
     * the database.
     */
    @Test
    public void notifications_persistAfterDatabaseReopen() {

        long notificationId = helper.addNotification(
                userId,
                "Persistent notification"
        );

        assertTrue(notificationId > 0);

        assertTrue(helper.markNotificationAsRead(
                userId,
                notificationId
        ));

        long originalReadAt;

        try (Cursor cursor =
                     helper.getNotifications(userId)) {

            assertTrue(cursor.moveToFirst());

            originalReadAt = cursor.getLong(
                    cursor.getColumnIndexOrThrow("read_at")
            );
        }

        helper.close();

        helper = new DatabaseHelper(
                context,
                DATABASE_NAME
        );

        try (Cursor cursor =
                     helper.getNotifications(userId)) {

            assertEquals(1, cursor.getCount());

            assertTrue(cursor.moveToFirst());

            assertEquals(
                    notificationId,
                    cursor.getLong(
                            cursor.getColumnIndexOrThrow("_id")
                    )
            );

            assertEquals(
                    "Persistent notification",
                    cursor.getString(
                            cursor.getColumnIndexOrThrow("message")
                    )
            );

            assertEquals(
                    1,
                    cursor.getInt(
                            cursor.getColumnIndexOrThrow("is_read")
                    )
            );

            assertEquals(
                    originalReadAt,
                    cursor.getLong(
                            cursor.getColumnIndexOrThrow("read_at")
                    )
            );
        }

        assertEquals(
                0,
                helper.getUnreadNotificationCount(userId)
        );
    }

    /**
     * Verifies foreign key enforcement and cascading
     * deletion of notifications.
     */
    @Test
    public void foreignKeys_enforceNotificationOwnership() {

        SQLiteDatabase db =
                helper.getWritableDatabase();

        // A notification cannot belong to a nonexistent user.
        assertEquals(
                -1L,
                helper.addNotification(
                        Long.MAX_VALUE,
                        "Orphan notification"
                )
        );

        assertTrue(helper.addNotification(
                userId,
                "Notification to cascade"
        ) > 0);

        assertTrue(helper.addNotification(
                otherUserId,
                "Notification to preserve"
        ) > 0);

        int deleted = db.delete(
                "users",
                "id = ?",
                new String[]{String.valueOf(userId)}
        );

        assertEquals(1, deleted);

        try (Cursor cursor =
                     helper.getNotifications(userId)) {

            assertEquals(0, cursor.getCount());
        }

        try (Cursor cursor =
                     helper.getNotifications(otherUserId)) {

            assertEquals(1, cursor.getCount());
        }

        try (Cursor cursor = db.rawQuery(
                "PRAGMA foreign_key_check",
                null
        )) {

            assertEquals(0, cursor.getCount());
        }
    }
}