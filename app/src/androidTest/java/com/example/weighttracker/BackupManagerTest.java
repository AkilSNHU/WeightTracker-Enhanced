package com.example.weighttracker;

import android.content.Context;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.Arrays;

import static org.junit.Assert.*;

/**
 * End-to-end integration tests for encrypted database
 * backup preparation and transational restoration.
 */
@RunWith(AndroidJUnit4.class)
public class BackupManagerTest {

    private static final String TEST_DATABASE_NAME =
            "WeightTrackerBackupManagerTest.db";

    private static final String TEST_PASSWORD =
            "TestBackupPassword123!";

    private Context context;
    private DatabaseHelper databaseHelper;
    private BackupManager backupManager;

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

        backupManager = new BackupManager(databaseHelper);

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
     * Populates an account with synthetic backup data.
     */
    private void populateAccount(long accountId) {

        assertTrue(databaseHelper.addWeight(
                accountId,
                "2026-12-01",
                185.0
        ) > 0);

        assertTrue(databaseHelper.addWeight(
                accountId,
                "2026-12-02",
                179.0
        ) > 0);

        assertTrue(databaseHelper.saveGoal(
                accountId,
                180.0
        ));

        long notificationId =
                databaseHelper.addNotification(
                        accountId,
                        "Goal reached!"
                );

        assertTrue(notificationId > 0);

        assertTrue(databaseHelper.markNotificationAsRead(
                accountId,
                notificationId
        ));
    }

    @Test
    public void backupRestore_roundTrip_preservesRecords()
            throws Exception {

        populateAccount(userId);

        BackupData original =
                databaseHelper.createBackupSnapshot(userId);

        char[] password = TEST_PASSWORD.toCharArray();

        try {

            byte[] encrypted =
                    backupManager.createEncryptedBackup(
                            userId,
                            password
                    );

            // Modify the database after creating the backup.
            assertTrue(databaseHelper.addWeight(
                    userId,
                    "2026-12-03",
                    210.0
            ) > 0);

            assertTrue(databaseHelper.saveGoal(
                    userId,
                    200.0
            ));

            BackupData prepared =
                    backupManager.prepareRestore(
                            encrypted,
                            password
                    );

            backupManager.restoreBackup(
                    userId,
                    prepared
            );

            BackupData restored =
                    databaseHelper.createBackupSnapshot(
                            userId
                    );

            assertEquals(
                    original.getWeights().size(),
                    restored.getWeights().size()
            );

            for (int i = 0;
                 i < original.getWeights().size();
                 i++) {

                assertEquals(
                        original.getWeights()
                                .get(i).getDate(),
                        restored.getWeights()
                                .get(i).getDate()
                );

                assertEquals(
                        original.getWeights()
                                .get(i).getWeight(),
                        restored.getWeights()
                                .get(i).getWeight(),
                        0.0001
                );
            }

            assertEquals(
                    original.getGoalWeight(),
                    restored.getGoalWeight()
            );

            assertEquals(
                    original.getNotifications().size(),
                    restored.getNotifications().size()
            );

            BackupData.NotificationRecord before =
                    original.getNotifications().get(0);

            BackupData.NotificationRecord after =
                    restored.getNotifications().get(0);

            assertEquals(
                    before.getMessage(),
                    after.getMessage()
            );

            assertEquals(
                    before.getCreatedAt(),
                    after.getCreatedAt()
            );

            assertEquals(
                    before.isRead(),
                    after.isRead()
            );

            assertEquals(
                    before.getReadAt(),
                    after.getReadAt()
            );

        } finally {

            Arrays.fill(password, '\0');
        }
    }

    @Test
    public void prepareRestore_doesNotModifyDatabase()
            throws Exception {

        populateAccount(userId);

        char[] password = TEST_PASSWORD.toCharArray();

        try {

            byte[] encrypted =
                    backupManager.createEncryptedBackup(
                            userId,
                            password
                    );

            assertTrue(databaseHelper.addWeight(
                    userId,
                    "2026-12-03",
                    200.0
            ) > 0);

            BackupData prepared =
                    backupManager.prepareRestore(
                            encrypted,
                            password
                    );

            assertEquals(
                    2,
                    prepared.getWeights().size()
            );

            BackupData current =
                    databaseHelper.createBackupSnapshot(
                            userId
                    );

            // The third measurement must still exist.
            assertEquals(
                    3,
                    current.getWeights().size()
            );

            assertEquals(
                    200.0,
                    current.getWeights().get(2).getWeight(),
                    0.0001
            );

        } finally {

            Arrays.fill(password, '\0');
        }
    }

    @Test
    public void prepareRestore_wrongPassword_preservesData()
            throws Exception {

        populateAccount(userId);

        byte[] encrypted =
                backupManager.createEncryptedBackup(
                        userId,
                        TEST_PASSWORD.toCharArray()
                );

        try {

            backupManager.prepareRestore(
                    encrypted,
                    "IncorrectPassword123!".toCharArray()
            );

            fail("Expected authentication failure.");

        } catch (GeneralSecurityException expected) {

            // Incorrect password must prevent decryption.
        }

        BackupData current =
                databaseHelper.createBackupSnapshot(userId);

        assertEquals(2, current.getWeights().size());

        assertEquals(
                180.0,
                current.getGoalWeight(),
                0.0001
        );

        assertEquals(
                1,
                current.getNotifications().size()
        );
    }

    @Test
    public void prepareRestore_tamperedBackup_preservesData()
            throws Exception {

        populateAccount(userId);

        byte[] encrypted =
                backupManager.createEncryptedBackup(
                        userId,
                        TEST_PASSWORD.toCharArray()
                );

        // Modify the final byte of the authentication tag.
        encrypted[encrypted.length - 1] ^= 0x01;

        try {

            backupManager.prepareRestore(
                    encrypted,
                    TEST_PASSWORD.toCharArray()
            );

            fail("Expected authentication failure.");

        } catch (GeneralSecurityException expected) {

            // Modified backups must be rejected.
        }

        BackupData current =
                databaseHelper.createBackupSnapshot(userId);

        assertEquals(2, current.getWeights().size());

        assertEquals(
                180.0,
                current.getGoalWeight(),
                0.0001
        );

        assertEquals(
                1,
                current.getNotifications().size()
        );
    }

    @Test
    public void prepareRestore_invalidRecords_rejectsBackup()
            throws Exception {

        populateAccount(userId);

        // Valid JSON structure containing an invalid weight.
        String invalidJson =
                "{\"format_version\":1," +
                        "\"exported_at\":1796472000000," +
                        "\"weights\":[" +
                        "{\"date\":\"2026-12-01\",\"weight\":-50.0}" +
                        "]," +
                        "\"goal_weight\":null," +
                        "\"notifications\":[]}";

        byte[] encrypted = BackupCrypto.encrypt(
                invalidJson.getBytes(StandardCharsets.UTF_8),
                TEST_PASSWORD.toCharArray()
        );

        try {

            backupManager.prepareRestore(
                    encrypted,
                    TEST_PASSWORD.toCharArray()
            );

            fail("Expected backup validation failure.");

        } catch (IllegalArgumentException expected) {

            // Authentication succeeded, but the data
            // failed semantic validation.
        }

        BackupData current =
                databaseHelper.createBackupSnapshot(userId);

        assertEquals(2, current.getWeights().size());

        assertEquals(
                180.0,
                current.getGoalWeight(),
                0.0001
        );

        assertEquals(
                1,
                current.getNotifications().size()
        );
    }

    @Test
    public void backupRestore_differentAccount_preservesSource()
            throws Exception {

        populateAccount(userId);

        assertTrue(databaseHelper.addWeight(
                otherUserId,
                "2026-11-01",
                250.0
        ) > 0);

        byte[] encrypted =
                backupManager.createEncryptedBackup(
                        userId,
                        TEST_PASSWORD.toCharArray()
                );

        BackupData prepared =
                backupManager.prepareRestore(
                        encrypted,
                        TEST_PASSWORD.toCharArray()
                );

        // Restore into a different destination account.
        backupManager.restoreBackup(
                otherUserId,
                prepared
        );

        BackupData source =
                databaseHelper.createBackupSnapshot(userId);

        BackupData destination =
                databaseHelper.createBackupSnapshot(
                        otherUserId
                );

        assertEquals(2, source.getWeights().size());
        assertEquals(2, destination.getWeights().size());

        assertEquals(
                185.0,
                destination.getWeights().get(0).getWeight(),
                0.0001
        );

        assertEquals(
                179.0,
                destination.getWeights().get(1).getWeight(),
                0.0001
        );

        assertEquals(
                180.0,
                destination.getGoalWeight(),
                0.0001
        );

        assertEquals(
                1,
                destination.getNotifications().size()
        );

        assertEquals(
                1,
                source.getNotifications().size()
        );

        assertTrue(databaseHelper.validateLogin(
                "otherUser",
                "password456"
        ));

        // Confirm that subsequent destination changes
        // do not affect the original account.
        assertTrue(databaseHelper.addWeight(
                otherUserId,
                "2026-12-04",
                175.0
        ) > 0);

        assertEquals(
                2,
                databaseHelper.createBackupSnapshot(userId)
                        .getWeights().size()
        );

        assertEquals(
                3,
                databaseHelper.createBackupSnapshot(otherUserId)
                        .getWeights().size()
        );
    }
}
