package com.example.weighttracker;


import java.nio.ByteBuffer;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Arrays;

import javax.crypto.Cipher;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * Provides authenticated encryption and decryption
 * for WeightTracker backup files.
 *
 * Uses AES-256-GCM with password-based key derivation
 * through PBKDF2-HMAC-SHA256
 */
public class BackupCrypto {

    private static final byte[] MAGIC = {
            'W', 'T', 'B', 'K'
    };

    private static final byte ENCRYPTION_VERSION = 1;

    private static final int SALT_LENGTH = 16;
    private static final int NONCE_LENGTH = 12;

    private static final int KEY_BITS = 256;
    private static final int TAG_BITS = 128;
    private static final int TAG_LENGTH = TAG_BITS / 8;

    private static final int PBKDF2_ITERATIONS = 600000;

    private static final int HEADER_LENGTH =
            MAGIC.length + 1 + SALT_LENGTH + NONCE_LENGTH;

    public static final int MIN_PASSWORD_LENGTH = 12;
    public static final int MAX_PASSWORD_LENGTH = 256;

    public static final int MAX_PLAINTEXT_BYTES =
            16 * 1024 * 1024;

    public static final int MAX_BACKUP_BYTES =
            MAX_PLAINTEXT_BYTES
                    + HEADER_LENGTH
                    + TAG_LENGTH;

    private static final SecureRandom RANDOM =
            new SecureRandom();


    private BackupCrypto(){

    }

    /**Encrypts plaintext using a password-derived AES key.
     *
     * Generates a fresh salt and nonce for every operation.
     */
    public static byte[] encrypt(
            byte[] plaintext,
            char[] password)
            throws GeneralSecurityException {

        validatePassword(password);

        if (plaintext == null ||
                plaintext.length == 0 ||
                plaintext.length > MAX_PLAINTEXT_BYTES) {

            throw new IllegalArgumentException(
                    "Invalid plaintext size."
            );
        }

        byte[] salt = new byte[SALT_LENGTH];
        byte[] nonce = new byte[NONCE_LENGTH];

        RANDOM.nextBytes(salt);
        RANDOM.nextBytes(nonce);

        byte[] header = createHeader(salt, nonce);

        SecretKeySpec key = deriveKey(password, salt);

        Cipher cipher = Cipher.getInstance(
                "AES/GCM/NoPadding"
        );

        GCMParameterSpec parameters =
                new GCMParameterSpec(TAG_BITS, nonce);

        cipher.init(
                Cipher.ENCRYPT_MODE,
                key,
                parameters
        );

        // Authenticate the unecrypted file header.
        cipher.updateAAD(header);

        // The returned bytes include the GCM tag.
        byte[] ciphertext = cipher.doFinal(plaintext);

        return ByteBuffer.allocate(
                        header.length + ciphertext.length
                )
                .put(header)
                .put(ciphertext)
                .array();
    }

    /**
     * Authenticates and decrypts an encrypted backup.
     *
     * Rejects unsupported, malformed, oversized,
     * or unauthenticated backup files.
     */
    public static byte[] decrypt(
            byte[] encryptedBackup,
            char[] password)
            throws GeneralSecurityException {

        validatePassword(password);

        if (encryptedBackup == null ||
                encryptedBackup.length <
                        HEADER_LENGTH + TAG_LENGTH + 1 ||
                encryptedBackup.length > MAX_BACKUP_BYTES) {

            throw new IllegalArgumentException(
                    "Invalid encryption backup size."
            );
        }

        ByteBuffer buffer =
                ByteBuffer.wrap(encryptedBackup);

        byte[] magic = new byte[MAGIC.length];

        buffer.get(magic);

        if (!Arrays.equals(magic, MAGIC)) {

            throw new IllegalArgumentException(
                    "Unrecognized back file format."
            );
        }

        byte version = buffer.get();

        if (version != ENCRYPTION_VERSION) {

            throw new IllegalArgumentException(
                    "Unsupported encryption version."
            );
        }

        byte[] salt = new byte[SALT_LENGTH];
        byte[] nonce = new byte[NONCE_LENGTH];

        buffer.get(salt);
        buffer.get(nonce);

        byte[] header = Arrays.copyOfRange(
                encryptedBackup,
                0,
                HEADER_LENGTH
        );

        SecretKeySpec key = deriveKey(password, salt);

        Cipher cipher = Cipher.getInstance(
                "AES/GCM/NoPadding"
        );

        GCMParameterSpec parameters =
                new GCMParameterSpec(TAG_BITS, nonce);

        cipher.init(
                Cipher.DECRYPT_MODE,
                key,
                parameters
        );

        cipher.updateAAD(header);

        // Authentication must succeed before
        // decrypted data is returned to the caller.
        return cipher.doFinal(
                encryptedBackup,
                HEADER_LENGTH,
                encryptedBackup.length - HEADER_LENGTH
        );
    }

    /**
     * Derives a 256-bit AES from a password
     * and a randomly generated salt.
     */
    private static SecretKeySpec deriveKey(
            char[] password,
            byte[] salt)
            throws GeneralSecurityException {

        PBEKeySpec specification = new PBEKeySpec(
                password,
                salt,
                PBKDF2_ITERATIONS,
                KEY_BITS
        );

        byte[] keyBytes = null;

        try {

            SecretKeyFactory factory =
                    SecretKeyFactory.getInstance(
                            "PBKDF2WithHmacSHA256"
                    );

            keyBytes = factory
                    .generateSecret(specification)
                    .getEncoded();

            return new SecretKeySpec(
                    keyBytes,
                    "AES"
            );

        } finally {

            specification.clearPassword();

            if (keyBytes != null) {
                Arrays.fill(keyBytes, (byte) 0);
            }
        }
    }

    /**
     * Constructs the versioned binary file header.
     */
    private static byte[] createHeader(
            byte[] salt,
            byte[] nonce) {

        return ByteBuffer.allocate(HEADER_LENGTH)
                .put(MAGIC)
                .put(ENCRYPTION_VERSION)
                .put(salt)
                .put(nonce)
                .array();
    }

    /**
     * Enforces the supported backup password length
     */
    private static void validatePassword(
            char[] password) {

        if (password == null ||
                password.length < MIN_PASSWORD_LENGTH ||
                password.length > MAX_PASSWORD_LENGTH) {

            throw new IllegalArgumentException(
                    "Backup password must contain " +
                            "between 12 and 256 chracters."
            );
        }
    }
}
