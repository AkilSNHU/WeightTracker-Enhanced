package com.example.weighttracker;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Represents a validated, user-scoped logical database backup.
 *
 * Contains no account credentials, user identifiers,
 * phone numbers, or original database primary keys.
 */
public final class BackupData {

    public static final int FORMAT_VERSION = 1;

    public static final int MAX_WEIGHT_RECORDS = 100000;
    public static final int MAX_NOTIFICATIONS = 10000;
    public static final int MAX_MESSAGE_LENGTH = 4096;

    private final long exportedAt;
    private final List<WeightRecord> weights;
    private final Double goalWeight;
    private final List<NotificationRecord> notifications;

    public BackupData(
            long exportedAt,
            List<WeightRecord> weights,
            Double goalWeight,
            List<NotificationRecord> notifications) {

        if (exportedAt <= 0) {
            throw new IllegalArgumentException(
                    "Invalid export timestamp."
            );
        }

        if (weights == null ||
                weights.size() > MAX_WEIGHT_RECORDS) {
            throw new IllegalArgumentException(
                    "Invalid weight record collection."
            );
        }

        if (notifications == null ||
                notifications.size() > MAX_NOTIFICATIONS) {
            throw new IllegalArgumentException(
                    "Invalid notification collection."
            );
        }

        if (goalWeight != null) {
            validateWeight(goalWeight);
        }

        for (WeightRecord record : weights) {
            if (record == null) {
                throw new IllegalArgumentException(
                        "Null weight record."
                );
            }
        }

        for (NotificationRecord record : notifications) {
            if (record == null) {
                throw new IllegalArgumentException(
                        "Null notification record."
                );
            }
        }

        this.exportedAt = exportedAt;

        this.weights = Collections.unmodifiableList(
                new ArrayList<>(weights)
        );

        this.goalWeight = goalWeight;

        this.notifications = Collections.unmodifiableList(
                new ArrayList<>(notifications)
        );
    }

    public long getExportedAt() {
        return exportedAt;
    }

    public List<WeightRecord> getWeights() {
        return weights;
    }

    public Double getGoalWeight() {
        return goalWeight;
    }

    public List<NotificationRecord> getNotifications() {
        return notifications;
    }

    /**
     * Validates a finite, positive weight measurement.
     */
    private static void validateWeight(double weight) {

        if (!Double.isFinite(weight) || weight <= 0) {
            throw new IllegalArgumentException(
                    "Weight must be finite and positive."
            );
        }
    }

    /**
     * Validates a canonical ISO-8601 measurement date.
     */
    private static void validateDate(String date) {

        if (date == null || date.length() != 10) {
            throw new IllegalArgumentException(
                    "Invalid measurement date."
            );
        }

        try {
            LocalDate parsed = LocalDate.parse(date);

            if (!parsed.toString().equals(date)) {
                throw new IllegalArgumentException(
                        "Noncanonical measurement date."
                );
            }

        } catch (java.time.format.DateTimeParseException e) {

            throw new IllegalArgumentException(
                    "Invalid measurement date.", e
            );
        }
    }

    /**
     * Represents a single historical weight measurement.
     */
    public static final class WeightRecord {

        private final String date;
        private final double weight;

        public WeightRecord(String date, double weight) {

            validateDate(date);
            validateWeight(weight);

            this.date = date;
            this.weight = weight;
        }

        public String getDate() {
            return date;
        }

        public double getWeight() {
            return weight;
        }
    }

    /**
     * Represents a persistent notification and its read state.
     */
    public static final class NotificationRecord {

        private final String message;
        private final long createdAt;
        private final boolean read;
        private final Long readAt;

        public NotificationRecord(
                String message,
                long createdAt,
                boolean read,
                Long readAt) {

            if (message == null ||
                    message.isBlank() ||
                    message.length() > MAX_MESSAGE_LENGTH) {

                throw new IllegalArgumentException(
                        "Invalid notification message."
                );
            }

            if (createdAt <= 0) {
                throw new IllegalArgumentException(
                        "Invalid notification creation timestamp."
                );
            }

            if (!read && readAt != null) {
                throw new IllegalArgumentException(
                        "Unread notification has a read timestamp."
                );
            }

            if (read &&
                    (readAt == null || readAt < createdAt)) {

                throw new IllegalArgumentException(
                        "Invalid notification read timestamp."
                );
            }

            this.message = message;
            this.createdAt = createdAt;
            this.read = read;
            this.readAt = readAt;
        }

        public String getMessage() {
            return message;
        }

        public long getCreatedAt() {
            return createdAt;
        }

        public boolean isRead() {
            return read;
        }

        public Long getReadAt() {
            return readAt;
        }
    }
}