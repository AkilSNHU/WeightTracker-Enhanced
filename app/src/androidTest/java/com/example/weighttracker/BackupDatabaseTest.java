package com.example.weighttracker;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteException;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.Assert.*;

/**
 * Integration tests for logical database snapshots
 * and transactional backup restoration.
 */
@RunWith(AndroidJUnit4.class)
public class BackupDatabaseTest {

    private static final String TEST_DATABASE_NAME =
            "WeightTrackerBackupTest.db";

    private Context context;
    private DatabaseHelper databaseHelper;

    private long userId;
    private long otherUserId;

    @Before
    public void setUp() {

        context = InstrumentationRegistry
                .getInstrumentation()
                .getTargetContext();

        context.deleteDatabase(TEST_DATABASE_NAME);

        databaseHelper = new DatabaseHelper(
                context,
                TEST_DATABASE_NAME
        );

        databaseHelper.getWritableDatabase();

        assertTrue(databaseHelper.registerUser(
                "backupUser",
                "password123"
        ));

        assertTrue(databaseHelper.registerUser(
                "otherUser",
                "password456"
        ));

        userId = databaseHelper.getUserId("backupUser");

        otherUserId =
                databaseHelper.getUserId("otherUser");

        assertTrue(userId > 0);
        assertTrue(otherUserId > 0);
        assertNotEquals(userId, otherUserId);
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

    /**
     * Constructs a synthetic backup with weight records,
     * a goal, and both read and unread notifications.
     */
    private BackupData createSampleBackup() {

        return new BackupData(
                1796472000000L,

                Arrays.asList(
                        new BackupData.WeightRecord(
                                "2026-12-01", 185.0
                        ),
                        new BackupData.WeightRecord(
                                "2026-12-02", 182.0
                        ),
                        new BackupData.WeightRecord(
                                "2026-12-03", 179.0
                        )
                ),

                180.0,

                Arrays.asList(
                        new BackupData.NotificationRecord(
                                "Read notification",
                                1796300000000L,
                                true,
                                1796300001000L
                        ),
                        new BackupData.NotificationRecord(
                                "Unread notification",
                                1796300002000L,
                                false,
                                null
                        )
                )
        );
    }

    @Test
    public void snapshot_emptyAccount_returnsEmptyBackup() {

        BackupData snapshot =
                databaseHelper.createBackupSnapshot(userId);

        assertTrue(snapshot.getWeights().isEmpty());
        assertTrue(snapshot.getNotifications().isEmpty());
        assertNull(snapshot.getGoalWeight());
        assertTrue(snapshot.getExportedAt() > 0);
    }

    @Test
    public void snapshot_containsOnlyRequestedUsersRecords() {

        assertTrue(databaseHelper.addWeight(
                userId, "2026-12-01", 185.0
        ) > 0);

        assertTrue(databaseHelper.addWeight(
                otherUserId, "2026-12-01", 220.0
        ) > 0);

        assertTrue(databaseHelper.saveGoal(
                userId, 180.0
        ));

        assertTrue(databaseHelper.saveGoal(
                otherUserId, 200.0
        ));

        assertTrue(databaseHelper.addNotification(
                userId, "First user's notification"
        ) > 0);

        assertTrue(databaseHelper.addNotification(
                otherUserId, "Other user's notification"
        ) > 0);

        BackupData snapshot =
                databaseHelper.createBackupSnapshot(userId);

        assertEquals(1, snapshot.getWeights().size());

        assertEquals(
                185.0,
                snapshot.getWeights().get(0).getWeight(),
                0.0001
        );

        assertEquals(
                180.0,
                snapshot.getGoalWeight(),
                0.0001
        );

        assertEquals(
                1,
                snapshot.getNotifications().size()
        );

        assertEquals(
                "First user's notification",
                snapshot.getNotifications()
                        .get(0).getMessage()
        );
    }

    @Test
    public void restore_replacesExistingRecords() {

        assertTrue(databaseHelper.addWeight(
                userId, "2026-11-01", 250.0
        ) > 0);

        assertTrue(databaseHelper.saveGoal(
                userId, 240.0
        ));

        assertTrue(databaseHelper.addNotification(
                userId, "Old notification"
        ) > 0);

        databaseHelper.restoreBackupSnapshot(
                userId,
                createSampleBackup()
        );

        BackupData restored =
                databaseHelper.createBackupSnapshot(userId);

        assertEquals(3, restored.getWeights().size());

        assertEquals(
                "2026-12-01",
                restored.getWeights().get(0).getDate()
        );

        assertEquals(
                185.0,
                restored.getWeights().get(0).getWeight(),
                0.0001
        );

        assertEquals(
                179.0,
                restored.getWeights().get(2).getWeight(),
                0.0001
        );

        assertEquals(
                180.0,
                restored.getGoalWeight(),
                0.0001
        );

        assertEquals(
                2,
                restored.getNotifications().size()
        );

        assertEquals(
                "Read notification",
                restored.getNotifications()
                        .get(0).getMessage()
        );
    }

    @Test
    public void restore_preservesNotificationReadState() {

        databaseHelper.restoreBackupSnapshot(
                userId,
                createSampleBackup()
        );

        BackupData restored =
                databaseHelper.createBackupSnapshot(userId);

        BackupData.NotificationRecord read =
                restored.getNotifications().get(0);

        BackupData.NotificationRecord unread =
                restored.getNotifications().get(1);

        assertTrue(read.isRead());

        assertEquals(
                1796300000000L,
                read.getCreatedAt()
        );

        assertEquals(
                Long.valueOf(1796300001000L),
                read.getReadAt()
        );

        assertFalse(unread.isRead());

        assertEquals(
                1796300002000L,
                unread.getCreatedAt()
        );

        assertNull(unread.getReadAt());

        assertEquals(
                1,
                databaseHelper.getUnreadNotificationCount(
                        userId
                )
        );
    }

    @Test
    public void restore_preservesOtherUsersRecords() {

        assertTrue(databaseHelper.addWeight(
                otherUserId, "2026-12-01", 220.0
        ) > 0);

        assertTrue(databaseHelper.saveGoal(
                otherUserId, 200.0
        ));

        assertTrue(databaseHelper.addNotification(
                otherUserId, "Other user's notification"
        ) > 0);

        databaseHelper.restoreBackupSnapshot(
                userId,
                createSampleBackup()
        );

        BackupData otherSnapshot =
                databaseHelper.createBackupSnapshot(
                        otherUserId
                );

        assertEquals(
                1,
                otherSnapshot.getWeights().size()
        );

        assertEquals(
                220.0,
                otherSnapshot.getWeights()
                        .get(0).getWeight(),
                0.0001
        );

        assertEquals(
                200.0,
                otherSnapshot.getGoalWeight(),
                0.0001
        );

        assertEquals(
                1,
                otherSnapshot.getNotifications().size()
        );

        assertEquals(
                "Other user's notification",
                otherSnapshot.getNotifications()
                        .get(0).getMessage()
        );
    }

    @Test
    public void restore_preservesAccountCredentialsAndPhone() {

        assertTrue(databaseHelper.savePhoneNumber(
                userId,
                "+15551234567"
        ));

        databaseHelper.restoreBackupSnapshot(
                userId,
                createSampleBackup()
        );

        assertTrue(databaseHelper.validateLogin(
                "backupUser",
                "password123"
        ));

        assertEquals(
                userId,
                databaseHelper.getUserId("backupUser")
        );

        assertEquals(
                "+15551234567",
                databaseHelper.getPhoneNumber(userId)
        );
    }

    @Test
    public void restore_sameBackupTwice_doesNotDuplicateRecords() {

        BackupData backup = createSampleBackup();

        databaseHelper.restoreBackupSnapshot(
                userId, backup
        );

        databaseHelper.restoreBackupSnapshot(
                userId, backup
        );

        BackupData restored =
                databaseHelper.createBackupSnapshot(userId);

        assertEquals(3, restored.getWeights().size());

        assertEquals(
                2,
                restored.getNotifications().size()
        );

        assertEquals(
                180.0,
                restored.getGoalWeight(),
                0.0001
        );
    }

    @Test
    public void restore_emptyBackup_removesExistingData() {

        databaseHelper.restoreBackupSnapshot(
                userId,
                createSampleBackup()
        );

        BackupData emptyBackup = new BackupData(
                System.currentTimeMillis(),
                Collections.emptyList(),
                null,
                Collections.emptyList()
        );

        databaseHelper.restoreBackupSnapshot(
                userId,
                emptyBackup
        );

        BackupData restored =
                databaseHelper.createBackupSnapshot(userId);

        assertTrue(restored.getWeights().isEmpty());
        assertTrue(restored.getNotifications().isEmpty());
        assertNull(restored.getGoalWeight());
    }

    @Test(expected = IllegalArgumentException.class)
    public void snapshot_nonexistentAccount_isRejected() {

        databaseHelper.createBackupSnapshot(
                Long.MAX_VALUE
        );
    }

    @Test(expected = IllegalArgumentException.class)
    public void restore_nonexistentAccount_isRejected() {

        databaseHelper.restoreBackupSnapshot(
                Long.MAX_VALUE,
                createSampleBackup()
        );
    }

    @Test
    public void restore_databaseFailure_rollsBackChanges() {

        assertTrue(databaseHelper.addWeight(
                userId, "2026-11-01", 195.0
        ) > 0);

        assertTrue(databaseHelper.saveGoal(
                userId, 190.0
        ));

        assertTrue(databaseHelper.addNotification(
                userId, "Original notification"
        ) > 0);

        SQLiteDatabase db =
                databaseHelper.getWritableDatabase();

        // Deliberately cause an insertion failure late
        // in the restoration transaction.
        db.execSQL(
                "CREATE TRIGGER force_restore_failure " +
                        "BEFORE INSERT ON notifications " +
                        "WHEN NEW.message = 'Unread notification' " +
                        "BEGIN " +
                        "SELECT RAISE(ABORT, " +
                        "'Simulated restoration failure'); " +
                        "END"
        );

        try {

            databaseHelper.restoreBackupSnapshot(
                    userId,
                    createSampleBackup()
            );

            fail("Expected restoration to fail.");

        } catch (SQLiteException expected) {

            assertTrue(
                    expected.getMessage().contains(
                            "Simulated restoration failure"
                    )
            );

        } finally {

            db.execSQL(
                    "DROP TRIGGER IF EXISTS " +
                            "force_restore_failure"
            );
        }

        // Verify that the original records survived.
        BackupData restored =
                databaseHelper.createBackupSnapshot(userId);

        assertEquals(1, restored.getWeights().size());

        assertEquals(
                "2026-11-01",
                restored.getWeights().get(0).getDate()
        );

        assertEquals(
                195.0,
                restored.getWeights().get(0).getWeight(),
                0.0001
        );

        assertEquals(
                190.0,
                restored.getGoalWeight(),
                0.0001
        );

        assertEquals(
                1,
                restored.getNotifications().size()
        );

        assertEquals(
                "Original notification",
                restored.getNotifications()
                        .get(0).getMessage()
        );
    }
}
