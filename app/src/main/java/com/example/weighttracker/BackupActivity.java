package com.example.weighttracker;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.Bundle;
import android.text.Editable;
import android.text.method.PasswordTransformationMethod;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONException;

import java.io.IOException;
import java.security.GeneralSecurityException;
import java.text.DateFormat;
import java.util.Arrays;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import android.content.Intent;
import android.net.Uri;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;

import java.nio.charset.CharacterCodingException;

import java.text.SimpleDateFormat;

/**
 * Provides the user interface for encrypted logical
 * database backup and restoration.
 */
public class BackupActivity extends Activity {

    private static final int REQUEST_CREATE_BACKUP = 1001;

    private static final int REQUEST_OPEN_BACKUP = 1002;

    private static final String BACKUP_MIME_TYPE =
            "application/octet-stream";

    private char[] pendingPassword;

    private long userId;

    private EditText editPassword;
    private EditText editConfirmPassword;
    private CheckBox checkShowPassword;

    private Button btnCreateBackup;
    private Button btnRestoreBackup;
    private Button btnBack;

    private ProgressBar progressBackup;
    private TextView textBackupStatus;

    private final ExecutorService executor =
            Executors.newSingleThreadExecutor();

    private boolean busy = false;
    private boolean destroyed = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {

        super.onCreate(savedInstanceState);

        // Protect sensitive screen contents from ordinary
        // screenshots and recent-app previews.
        getWindow().addFlags(
                WindowManager.LayoutParams.FLAG_SECURE
        );

        setContentView(R.layout.activity_backup);

        userId = getIntent().getLongExtra(
                "USER_ID",
                -1
        );

        if (userId <= 0) {

            Toast.makeText(
                    this,
                    "Please log in to continue.",
                    Toast.LENGTH_SHORT
            ).show();

            finish();
            return;
        }

        editPassword =
                findViewById(R.id.editBackupPassword);

        editConfirmPassword =
                findViewById(
                        R.id.editConfirmBackupPassword
                );

        checkShowPassword =
                findViewById(
                        R.id.checkShowBackupPassword
                );

        btnCreateBackup =
                findViewById(R.id.btnCreateBackup);

        btnRestoreBackup =
                findViewById(R.id.btnRestoreBackup);

        btnBack =
                findViewById(R.id.btnBackFromBackup);

        progressBackup =
                findViewById(R.id.progressBackup);

        textBackupStatus =
                findViewById(R.id.textBackupStatus);

        checkShowPassword.setOnCheckedChangeListener(
                (buttonView, isChecked) ->
                        updatePasswordVisibility(isChecked)
        );

        btnCreateBackup.setOnClickListener(
                v -> beginBackup()
        );

        btnRestoreBackup.setOnClickListener(
                v -> beginRestore()
        );

        btnBack.setOnClickListener(v -> {

            if (!busy) {
                finish();
            }
        });
    }

    /**
     * Updates password visibility for both input fields.
     */
    private void updatePasswordVisibility(boolean visible) {

        if (visible) {

            editPassword.setTransformationMethod(null);

            editConfirmPassword.setTransformationMethod(
                    null
            );

        } else {

            editPassword.setTransformationMethod(
                    PasswordTransformationMethod.getInstance()
            );

            editConfirmPassword.setTransformationMethod(
                    PasswordTransformationMethod.getInstance()
            );
        }

        editPassword.setSelection(editPassword.length());

        editConfirmPassword.setSelection(
                editConfirmPassword.length()
        );
    }

    /**
     * Copies password characters without constructing
     * an additional immutable String.
     */
    private char[] copyPassword(EditText field) {

        Editable text = field.getText();

        char[] password = new char[text.length()];

        text.getChars(
                0,
                text.length(),
                password,
                0
        );

        return password;
    }

    /**
     * Validates the backup password and, when exporting,
     * verifies that both password fields match.
     */
    private char[] readValidatedPassword(
            boolean requireConfirmation) {

        char[] password = copyPassword(editPassword);

        if (password.length <
                BackupCrypto.MIN_PASSWORD_LENGTH ||
                password.length >
                        BackupCrypto.MAX_PASSWORD_LENGTH) {

            Arrays.fill(password, '\0');

            editPassword.setError(
                    "Enter between 12 and 256 characters."
            );

            editPassword.requestFocus();

            return null;
        }

        if (requireConfirmation) {

            char[] confirmation =
                    copyPassword(editConfirmPassword);

            boolean matches;

            try {

                matches = Arrays.equals(
                        password,
                        confirmation
                );

            } finally {

                Arrays.fill(confirmation, '\0');
            }

            if (!matches) {

                Arrays.fill(password, '\0');

                editConfirmPassword.setError(
                        "Passwords do not match."
                );

                editConfirmPassword.requestFocus();

                return null;
            }
        }

        return password;
    }

    /**
     * Clears password fields and resets visibility.
     */
    private void clearPasswordFields() {

        editPassword.getText().clear();

        editConfirmPassword.getText().clear();

        checkShowPassword.setChecked(false);
    }

    /**
     * Clears a password retained while waiting for
     * the system file picker.
     */
    private void clearPendingPassword() {

        if (pendingPassword != null) {

            Arrays.fill(pendingPassword, '\0');

            pendingPassword = null;
        }
    }

    /**
     * Prevents overlapping operations and updates
     * the progress indicator.
     */
    private void setBusy(
            boolean operationInProgress,
            String status) {

        busy = operationInProgress;

        btnCreateBackup.setEnabled(!busy);
        btnRestoreBackup.setEnabled(!busy);
        btnBack.setEnabled(!busy);

        editPassword.setEnabled(!busy);
        editConfirmPassword.setEnabled(!busy);
        checkShowPassword.setEnabled(!busy);

        progressBackup.setVisibility(
                busy ? View.VISIBLE : View.GONE
        );

        textBackupStatus.setText(status);
    }

    /**
     * Validates the backup password and launches
     * the system document creation interface.
     */
    private void beginBackup() {

        if (busy) {
            return;
        }

        char[] password =
                readValidatedPassword(true);

        if (password == null) {
            return;
        }

        clearPendingPassword();

        pendingPassword = password;

        clearPasswordFields();

        setBusy(true, "Select a backup location...");

        String timestamp = new SimpleDateFormat(
                "yyyyMMdd_HHmmss",
                Locale.US
        ).format(new Date());

        String filename =
                "WeightTracker_" +
                        timestamp +
                        ".wtbackup";

        Intent intent = new Intent(
                Intent.ACTION_CREATE_DOCUMENT
        );

        intent.addCategory(Intent.CATEGORY_OPENABLE);

        intent.setType(BACKUP_MIME_TYPE);

        intent.putExtra(
                Intent.EXTRA_TITLE,
                filename
        );

        try {

            startActivityForResult(
                    intent,
                    REQUEST_CREATE_BACKUP
            );

        } catch (Exception exception) {

            clearPendingPassword();

            showOperationError(
                    "Unable to select backup location",
                    exception
            );
        }
    }

    /**
     * Validates the supplied password and launches
     * the system document selection interface.
     */
    private void beginRestore() {

        if (busy) {
            return;
        }

        char[] password =
                readValidatedPassword(false);

        if (password == null) {
            return;
        }

        clearPendingPassword();

        pendingPassword = password;

        clearPasswordFields();

        setBusy(true, "Select an encrypted backup...");

        Intent intent = new Intent(
                Intent.ACTION_OPEN_DOCUMENT
        );

        intent.addCategory(Intent.CATEGORY_OPENABLE);

        // Document providers may assign different MIME
        // types to custom backup file extensions.
        intent.setType("*/*");

        try {

            startActivityForResult(
                    intent,
                    REQUEST_OPEN_BACKUP
            );

        } catch (Exception exception) {

            clearPendingPassword();

            showOperationError(
                    "Unable to select backup file",
                    exception
            );
        }
    }

    /**
     * Receives the result of the system file picker
     * and dispatches the appropriate background operation
     */
    @Override
    protected void onActivityResult(
            int requestCode,
            int resultCode,
            Intent data) {
        super.onActivityResult(
                requestCode,
                resultCode,
                data
        );

        if (requestCode != REQUEST_CREATE_BACKUP &&
                requestCode != REQUEST_OPEN_BACKUP) {

            return;
        }

        if (resultCode != RESULT_OK ||
                data == null ||
                data.getData() == null) {

            clearPendingPassword();

            setBusy(false, "File selection canceled.");

            return;
        }

        // Activity recreation or process termination may
        // have discarded the temporary password.
        if (pendingPassword == null) {

            setBusy(
                    false,
                    "Operation interrupted. Please try again."
            );

            return;
        }

        Uri uri = data.getData();

        // Transfer password ownership to the worker.
        char[] password = pendingPassword;

        pendingPassword = null;

        if (requestCode == REQUEST_CREATE_BACKUP) {

            writeEncryptedBackup(uri, password);

        } else {

            readEncryptedBackup(uri, password);
        }
    }

    /**
     * Generates an encrypted backup and writes it to
     * the user-selected document.
     */
    private void writeEncryptedBackup(
            Uri uri,
            char[] password) {

        setBusy(true, "Creating encrypted backup...");

        executor.execute(() -> {

            byte[] encrypted = null;

            try {

                // Generate the complete encrypted backup
                // before opening the destination stream.
                try (DatabaseHelper helper =
                             new DatabaseHelper(
                                     getApplicationContext()
                             )) {

                    BackupManager manager =
                            new BackupManager(helper);

                    encrypted =
                            manager.createEncryptedBackup(
                                    userId,
                                    password
                            );
                }

                // Only encrypted bytes are written.
                try (OutputStream output =
                             getContentResolver()
                                     .openOutputStream(
                                             uri,
                                             "wt"
                                     )) {

                    if (output == null) {

                        throw new IOException(
                                "Unable to open output stream."
                        );
                    }

                    output.write(encrypted);

                    output.flush();
                }

                int backupSize = encrypted.length;

                postToUi(() -> {

                    setBusy(
                            false,
                            "Encrypted backup saved: " +
                                    backupSize +
                                    " bytes."
                    );

                    new AlertDialog.Builder(this)
                            .setTitle("Backup Complete")
                            .setMessage(
                                    "Your encrypted backup " +
                                            "has been saved successfully."
                                            + "\n\nKeep the backup file " +
                                            "and remember its password."
                            )
                            .setPositiveButton("OK", null)
                            .show();
                });

            } catch (Exception exception) {

                postToUi(() -> showOperationError(
                        "Backup failed",
                        exception
                ));

            } finally {

                Arrays.fill(password, '\0');

                if (encrypted != null) {

                    Arrays.fill(encrypted, (byte) 0);
                }
            }
        });
    }

    /**
     * Reads an encrypted backup without allowing an
     * unrestricted allocation based on file size
     */
    private byte[] readBackupBytes(Uri uri)
            throws IOException {

        try (InputStream input =
                     getContentResolver()
                             .openInputStream(uri);

             ByteArrayOutputStream output =
                     new ByteArrayOutputStream()) {

            if (input == null) {

                throw new IOException(
                        "Unable to open input stream."
                );
            }

            byte[] buffer = new byte[8192];

            int totalBytes = 0;

            int bytesRead;

            while ((bytesRead = input.read(buffer)) != -1) {

                if (bytesRead >
                        BackupCrypto.MAX_BACKUP_BYTES -
                                totalBytes) {

                    throw new IllegalArgumentException(
                            "Backup exceeds maximum size."
                    );
                }

                output.write(
                        buffer,
                        0,
                        bytesRead
                );

                totalBytes += bytesRead;
            }

            return output.toByteArray();
        }
    }

    /**
     * Reads, authenticates, decrypts, and validates
     * a user-selected encrypted backup
     *
     * Does not modify database records.
     */
    private void readEncryptedBackup(
            Uri uri,
            char[] password) {

        setBusy(true, "Reading and validating backup...");

        executor.execute(() -> {

            byte[] encrypted = null;

            try {

                encrypted = readBackupBytes(uri);

                BackupData preparedBackup;

                try (DatabaseHelper helper =
                             new DatabaseHelper(
                                     getApplicationContext()
                             )) {

                    BackupManager manager =
                            new BackupManager(helper);

                    preparedBackup =
                            manager.prepareRestore(
                                    encrypted,
                                    password
                            );
                }

                postToUi(() ->
                        showRestoreConfirmation(
                                preparedBackup
                        )
                );

            } catch (Exception exception) {

                postToUi(() -> showOperationError(
                        "Unable to prepare backup",
                        exception
                ));

            } finally {

                Arrays.fill(password, '\0');

                if (encrypted != null) {

                    Arrays.fill(encrypted, (byte) 0);
                }
            }
        });
    }

    /**
     * Displays validated backup contents and obtains
     * explicit confirmation before replacing records.
     */
    private void showRestoreConfirmation(
            BackupData backup) {

        String exportedAt = DateFormat
                .getDateTimeInstance(
                        DateFormat.MEDIUM,
                        DateFormat.SHORT
                )
                .format(new Date(backup.getExportedAt()));

        String goal = backup.getGoalWeight() == null
                ? "Not set"
                : String.format(
                Locale.US,
                "%.1f lbs",
                backup.getGoalWeight()
        );

        String message =
                "Backup created: " + exportedAt +
                        "\n\nWeight records: " +
                        backup.getWeights().size() +
                        "\nGoal weight: " + goal +
                        "\nNotifications: " +
                        backup.getNotifications().size() +
                        "\n\nRestoring this backup will replace " +
                        "your existing weight history, goal, " +
                        "and notifications." +
                        "\n\nYour account credentials and phone " +
                        "number will remain unchanged.";

        setBusy(false, "Backup validated.");

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Restore Backup?")
                .setMessage(message)
                .setNegativeButton(
                        "Cancel",
                        (d, which) ->
                                textBackupStatus.setText(
                                        "Restoration canceled."
                                )
                )
                .setPositiveButton(
                        "Restore",
                        (d, which) ->
                                executeRestore(backup)
                )
                .create();

        dialog.setOnCancelListener(d ->
                textBackupStatus.setText(
                        "Restoration canceled."
                )
        );

        dialog.show();
    }

    /**
     * Executes a confirmed restoration on a background
     * thread using the authenticated account ID.
     */
    private void executeRestore(BackupData backup) {

        if (busy) {
            return;
        }

        setBusy(true, "Restoring backup...");

        executor.execute(() -> {

            try (DatabaseHelper helper =
                         new DatabaseHelper(
                                 getApplicationContext()
                         )) {

                BackupManager manager =
                        new BackupManager(helper);

                manager.restoreBackup(
                        userId,
                        backup
                );

                postToUi(() -> {

                    setBusy(
                            false,
                            "Backup restored successfully."
                    );

                    new AlertDialog.Builder(this)
                            .setTitle("Restoration Complete")
                            .setMessage(
                                    "Your backup has been " +
                                            "restored successfully."
                            )
                            .setPositiveButton(
                                    "OK",
                                    null
                            )
                            .show();
                });

            } catch (Exception exception) {

                postToUi(() -> showOperationError(
                        "Restoration failed",
                        exception
                ));
            }
        });
    }

    /**
     * Displays an appropriate error without exposing
     * raw database or cryptographic exception details.
     */
    private void showOperationError(
            String title,
            Exception exception) {

        String message;

        if (exception instanceof GeneralSecurityException) {

            message =
                    "Unable to encrypt or authenticate " +
                            "the backup. Verify the password " +
                            "and backup file.";

        } else if (exception instanceof JSONException ||
                exception instanceof IllegalArgumentException ||
                exception instanceof CharacterCodingException) {

            message =
                    "The backup data or supplied input " +
                            "is invalid or unsupported.";

        } else if (exception instanceof IOException) {

            message =
                    "Unable to read or write the backup file.";

        } else {

            message =
                    "The operation could not be completed.";
        }

        setBusy(false, title + ".");

        new AlertDialog.Builder(this)
                .setTitle(title)
                .setMessage(message)
                .setPositiveButton("OK", null)
                .show();
    }

    /**
     * Prevents background operations from updating
     * an activity that has already been destroyed.
     */
    private void postToUi(Runnable action) {

        runOnUiThread(() -> {

            if (!destroyed &&
                    !isFinishing() &&
                    !isDestroyed()) {

                action.run();
            }
        });
    }

    @Override
    public void onBackPressed() {

        if (busy) {

            Toast.makeText(
                    this,
                    "Please wait for the operation to finish.",
                    Toast.LENGTH_SHORT
            ).show();

            return;
        }

        super.onBackPressed();
    }

    @Override
    protected void onDestroy() {

        destroyed = true;

        clearPendingPassword();

        if (editPassword != null) {
            clearPasswordFields();
        }

        // Allow an already-running operation to finish
        // and perform its resource cleanup.
        executor.shutdown();

        super.onDestroy();
    }
}