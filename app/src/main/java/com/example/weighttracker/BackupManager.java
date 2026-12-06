package com.example.weighttracker;

import org.json.JSONException;

import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.Arrays;

/**
 * Coordinates encrypted database backup and restoration.
 *
 * Separates database operations, serialization,
 * cryptography, and user interface responsibilities.
 *
 * Operations should be executed on a background thread.
 */
public final class BackupManager {

    private final DatabaseHelper databaseHelper;

    public BackupManager(DatabaseHelper databaseHelper) {

        if (databaseHelper == null) {
            throw new IllegalArgumentException(
                    "Database helper is required."
            );
        }

        this.databaseHelper = databaseHelper;
    }

    /**
     * Creates an encrypted, user-scoped logical backup.
     *
     * Plaintext data is never written to external storage
     * by this class.
     *
     * The caller is responsible for clearing the password
     * array when it is no longer needed.
     */
    public byte[] createEncryptedBackup(
            long userId,
            char[] password)
            throws JSONException,
            GeneralSecurityException {

        validateUserId(userId);
        validatePassword(password);

        // Extract a consistent database snapshot.
        BackupData snapshot =
                databaseHelper.createBackupSnapshot(userId);

        // Serialize the validated snapshot.
        String json = BackupSerializer.serialize(snapshot);

        byte[] plaintext =
                json.getBytes(StandardCharsets.UTF_8);

        try {

            // Return only authenticated encrypted data.
            return BackupCrypto.encrypt(
                    plaintext,
                    password
            );

        } finally {

            // Clear the temporary plaintext byte array.
            Arrays.fill(plaintext, (byte) 0);
        }
    }

    /**
     * Authenticates, decrypts, and validates a backup.
     *
     * Does not modify the database.
     *
     * The returned data can be inspected before the
     * user confirms restoration.
     */
    public BackupData prepareRestore(
            byte[] encryptedBackup,
            char[] password)
            throws GeneralSecurityException,
            JSONException,
            CharacterCodingException {

        validatePassword(password);

        // Authentication must succeed before parsing.
        byte[] plaintext = BackupCrypto.decrypt(
                encryptedBackup,
                password
        );

        try {

            // Reject malformed UTF-8 rather than silently
            // replacing invalid characters.
            String json = StandardCharsets.UTF_8
                    .newDecoder()
                    .onMalformedInput(
                            CodingErrorAction.REPORT
                    )
                    .onUnmappableCharacter(
                            CodingErrorAction.REPORT
                    )
                    .decode(ByteBuffer.wrap(plaintext))
                    .toString();

            // Deserialize and validate every record.
            return BackupSerializer.deserialize(json);

        } finally {

            // Clear the temporary decrypted byte array.
            Arrays.fill(plaintext, (byte) 0);
        }
    }

    /**
     * Restores previously validated backup data.
     *
     * Must only be called after explicit user confirmation.
     * The destination user ID must belong to the
     * currently authenticated account.
     */
    public void restoreBackup(
            long userId,
            BackupData backup) {

        validateUserId(userId);

        if (backup == null) {
            throw new IllegalArgumentException(
                    "Backup data is required."
            );
        }

        // DatabaseHelper manages atomicity and rollback.
        databaseHelper.restoreBackupSnapshot(
                userId,
                backup
        );
    }

    /**
     * Validates the supplied account identifier.
     */
    private static void validateUserId(long userId) {

        if (userId <= 0) {
            throw new IllegalArgumentException(
                    "Invalid user ID."
            );
        }
    }

    /**
     * Rejects invalid passwords before expensive
     * database or cryptographic operations.
     */
    private static void validatePassword(char[] password) {

        if (password == null ||
                password.length <
                        BackupCrypto.MIN_PASSWORD_LENGTH ||
                password.length >
                        BackupCrypto.MAX_PASSWORD_LENGTH) {

            throw new IllegalArgumentException(
                    "Backup password must contain " +
                            "between 12 and 256 characters."
            );
        }
    }
}
