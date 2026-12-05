package com.example.weighttracker;

import android.app.Activity;
import android.app.AlertDialog;
import android.database.Cursor;
import android.os.Bundle;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.text.DateFormat;
import java.util.Date;

public class NotificationHistoryActivity extends Activity {

    private DatabaseHelper databaseHelper;
    private long userId;

    private LinearLayout containerNotifications;
    private TextView textUnreadCount;

    private static final int COLOR_PRIMARY = 0xFF234E70;
    private static final int COLOR_SECONDARY = 0xFF607D8B;
    private static final int COLOR_UNREAD = 0xFFE0EDF5;
    private static final int COLOR_READ = 0xFFFFFFFF;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_notification_history);

        userId = getIntent().getLongExtra("USER_ID", -1);

        if (userId <= 0) {
            Toast.makeText(
                    this,
                    "Please log in first.",
                    Toast.LENGTH_SHORT
            ).show();

            finish();
            return;
        }

        databaseHelper = new DatabaseHelper(this);

        containerNotifications =
                findViewById(R.id.containerNotifications);

        textUnreadCount =
                findViewById(R.id.textUnreadCount);

        Button btnBack =
                findViewById(R.id.btnBackToDashboard);

        btnBack.setOnClickListener(v -> finish());
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (databaseHelper != null) {
            loadNotifications();
        }
    }

    /**
     * Retrieves notifications belonging to the current user
     * and refreshes the notification history interface.
     */
    private void loadNotifications() {

        containerNotifications.removeAllViews();

        int unreadCount =
                databaseHelper.getUnreadNotificationCount(userId);

        textUnreadCount.setText(
                unreadCount + (unreadCount == 1
                        ? " unread notification"
                        : " unread notifications")
        );

        try (Cursor cursor =
                     databaseHelper.getNotifications(userId)) {

            if (cursor.getCount() == 0) {

                TextView emptyMessage = createTextView(
                        "No notifications yet.",
                        16,
                        COLOR_SECONDARY
                );

                containerNotifications.addView(emptyMessage);
                return;
            }

            int idColumn =
                    cursor.getColumnIndexOrThrow("_id");

            int messageColumn =
                    cursor.getColumnIndexOrThrow("message");

            int createdColumn =
                    cursor.getColumnIndexOrThrow("created_at");

            int readColumn =
                    cursor.getColumnIndexOrThrow("is_read");

            int readAtColumn =
                    cursor.getColumnIndexOrThrow("read_at");

            while (cursor.moveToNext()) {

                long notificationId =
                        cursor.getLong(idColumn);

                String message =
                        cursor.getString(messageColumn);

                long createdAt =
                        cursor.getLong(createdColumn);

                boolean isRead =
                        cursor.getInt(readColumn) == 1;

                Long readAt = cursor.isNull(readAtColumn)
                        ? null
                        : cursor.getLong(readAtColumn);

                addNotificationCard(
                        notificationId,
                        message,
                        createdAt,
                        isRead,
                        readAt
                );
            }
        }
    }

    /**
     * Creates a visual representation of a notification record.
     */
    private void addNotificationCard(
            long notificationId,
            String message,
            long createdAt,
            boolean isRead,
            Long readAt) {

        LinearLayout card = new LinearLayout(this);

        card.setOrientation(LinearLayout.VERTICAL);

        card.setPadding(
                dp(16), dp(16), dp(16), dp(16)
        );

        card.setBackgroundColor(
                isRead ? COLOR_READ : COLOR_UNREAD
        );

        LinearLayout.LayoutParams cardParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );

        cardParams.bottomMargin = dp(12);
        card.setLayoutParams(cardParams);

        // Display notification status.
        TextView statusView = createTextView(
                isRead ? "Read" : "Unread",
                14,
                COLOR_PRIMARY
        );

        statusView.setTypeface(
                null, android.graphics.Typeface.BOLD
        );

        card.addView(statusView);

        // Display notification content.
        TextView messageView = createTextView(
                message,
                16,
                COLOR_PRIMARY
        );

        card.addView(messageView);

        // Display the creation timestamp.
        TextView createdView = createTextView(
                "Created: " + formatTimestamp(createdAt),
                12,
                COLOR_SECONDARY
        );

        card.addView(createdView);

        // Display the read timestamp when available.
        if (isRead && readAt != null) {

            TextView readView = createTextView(
                    "Read: " + formatTimestamp(readAt),
                    12,
                    COLOR_SECONDARY
            );

            card.addView(readView);
        }

        // Create the notification action buttons.
        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);

        if (!isRead) {

            Button btnMarkRead = new Button(this);
            btnMarkRead.setText("Mark as Read");

            btnMarkRead.setLayoutParams(
                    new LinearLayout.LayoutParams(
                            0,
                            LinearLayout.LayoutParams.WRAP_CONTENT,
                            1
                    )
            );

            btnMarkRead.setOnClickListener(v ->
                    markAsRead(notificationId)
            );

            actions.addView(btnMarkRead);
        }

        Button btnDelete = new Button(this);
        btnDelete.setText("Delete");

        btnDelete.setLayoutParams(
                new LinearLayout.LayoutParams(
                        0,
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        1
                )
        );

        btnDelete.setOnClickListener(v ->
                confirmDelete(notificationId)
        );

        actions.addView(btnDelete);
        card.addView(actions);

        containerNotifications.addView(card);
    }

    /**
     * Updates the notification's read status in the database.
     */
    private void markAsRead(long notificationId) {

        boolean success =
                databaseHelper.markNotificationAsRead(
                        userId,
                        notificationId
                );

        if (!success) {
            Toast.makeText(
                    this,
                    "Unable to mark notification as read.",
                    Toast.LENGTH_SHORT
            ).show();
        }

        loadNotifications();
    }

    /**
     * Requests confirmation before deleting a notification.
     */
    private void confirmDelete(long notificationId) {

        new AlertDialog.Builder(this)
                .setTitle("Delete Notification")
                .setMessage(
                        "Are you sure you want to delete " +
                                "this notification?"
                )
                .setPositiveButton("Delete", (dialog, which) -> {

                    boolean success =
                            databaseHelper.deleteNotification(
                                    userId,
                                    notificationId
                            );

                    Toast.makeText(
                            this,
                            success
                                    ? "Notification deleted."
                                    : "Unable to delete notification.",
                            Toast.LENGTH_SHORT
                    ).show();

                    loadNotifications();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    /**
     * Converts an epoch-millisecond timestamp into
     * a human-readable local date and time.
     */
    private String formatTimestamp(long timestamp) {

        return DateFormat.getDateTimeInstance(
                DateFormat.MEDIUM,
                DateFormat.SHORT
        ).format(new Date(timestamp));
    }

    private TextView createTextView(
            String text,
            int textSize,
            int textColor) {

        TextView view = new TextView(this);

        view.setText(text);
        view.setTextSize(textSize);
        view.setTextColor(textColor);

        view.setPadding(0, 0, 0, dp(8));

        return view;
    }

    private int dp(int value) {

        return Math.round(
                value * getResources()
                        .getDisplayMetrics().density
        );
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();

        if (databaseHelper != null) {
            databaseHelper.close();
        }
    }
}