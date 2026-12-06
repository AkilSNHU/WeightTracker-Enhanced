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

/**
 * Provides the user interface for encrypted logical
 * database backup and restoration.
 */
public class BackupActivity extends Activity {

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
     * Temporary in-memory export operation.
     *
     * Step 5.8 will connect this operation to Android's
     * Storage Access Framework.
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

        clearPasswordFields();

        setBusy(
                true,
                "Creating encrypted backup..."
        );

        executor.execute(() -> {

            byte[] encrypted = null;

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

                int backupSize = encrypted.length;

                postToUi(() -> setBusy(
                        false,
                        "Encrypted backup generated: " +
                                backupSize +
                                " bytes. File not saved."
                ));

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
     * Temporary restore entry point.
     *
     * File selection and decryption will be connected
     * in Step 5.8.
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

        Arrays.fill(password, '\0');

        clearPasswordFields();

        textBackupStatus.setText(
                "Password accepted. File selection " +
                        "will be connected in Step 5.8."
        );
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
                exception instanceof IllegalArgumentException) {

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

        if (editPassword != null) {
            clearPasswordFields();
        }

        // Allow an already-running operation to finish
        // and perform its resource cleanup.
        executor.shutdown();

        super.onDestroy();
    }
}