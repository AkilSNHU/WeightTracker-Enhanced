package com.example.weighttracker;

import org.junit.Test;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.Arrays;

import static org.junit.Assert.*;

public class BackupCryptoTest {

    private static final String TEST_PASSWORD =
            "TestBackupPassword123!";

    private static final byte[] PLAINTEXT =
            "{\"goal_weight\":180.0}"
                    .getBytes(StandardCharsets.UTF_8);

    @Test
    public void encryptDecrypt_roundTrip_preservesData()
            throws GeneralSecurityException {

        char[] password = TEST_PASSWORD.toCharArray();

        byte[] encrypted =
                BackupCrypto.encrypt(PLAINTEXT, password);

        byte[] decrypted =
                BackupCrypto.decrypt(encrypted, password);

        assertArrayEquals(PLAINTEXT, decrypted);
    }

    @Test
    public void encrypt_sameInput_producesDifferentOutput()
            throws GeneralSecurityException {

        char[] password = TEST_PASSWORD.toCharArray();

        byte[] first =
                BackupCrypto.encrypt(PLAINTEXT, password);

        byte[] second =
                BackupCrypto.encrypt(PLAINTEXT, password);

        assertFalse(Arrays.equals(first, second));

        assertArrayEquals(
                PLAINTEXT,
                BackupCrypto.decrypt(first, password)
        );

        assertArrayEquals(
                PLAINTEXT,
                BackupCrypto.decrypt(second, password)
        );
    }

    @Test(expected = GeneralSecurityException.class)
    public void decrypt_wrongPassword_rejectsBackup()
            throws GeneralSecurityException {

        byte[] encrypted = BackupCrypto.encrypt(
                PLAINTEXT,
                TEST_PASSWORD.toCharArray()
        );

        BackupCrypto.decrypt(
                encrypted,
                "IncorrectPassword123!".toCharArray()
        );
    }

    @Test(expected = GeneralSecurityException.class)
    public void decrypt_modifiedCiphertext_rejectsBackup()
            throws GeneralSecurityException {

        char[] password = TEST_PASSWORD.toCharArray();

        byte[] encrypted =
                BackupCrypto.encrypt(PLAINTEXT, password);

        // Modify the first ciphertext byte,
        // immediately following the 33-byte header.
        encrypted[33] ^= 0x01;

        BackupCrypto.decrypt(encrypted, password);
    }

    @Test(expected = GeneralSecurityException.class)
    public void decrypt_modifiedHeader_rejectsBackup()
            throws GeneralSecurityException {

        char[] password = TEST_PASSWORD.toCharArray();

        byte[] encrypted =
                BackupCrypto.encrypt(PLAINTEXT, password);

        // Modify the first byte of the stored salt.
        encrypted[5] ^= 0x01;

        BackupCrypto.decrypt(encrypted, password);
    }

    @Test(expected = IllegalArgumentException.class)
    public void decrypt_invalidMagic_rejectsBackup()
            throws GeneralSecurityException {

        char[] password = TEST_PASSWORD.toCharArray();

        byte[] encrypted =
                BackupCrypto.encrypt(PLAINTEXT, password);

        encrypted[0] = 'X';

        BackupCrypto.decrypt(encrypted, password);
    }

    @Test(expected = IllegalArgumentException.class)
    public void encrypt_shortPassword_rejectsInput()
            throws GeneralSecurityException {

        BackupCrypto.encrypt(
                PLAINTEXT,
                "short".toCharArray()
        );
    }
}