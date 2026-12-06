package com.example.weighttracker;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * Converts validated backup records to and from JSON.
 *
 * JSON exists temporarily in memory and is encrypted
 * before being written to external storage.
 */
public final class BackupSerializer {

    private BackupSerializer() {
    }

    /**
     * Serializes a validated backup into versioned JSON.
     */
    public static String serialize(BackupData data)
            throws JSONException {

        JSONObject root = new JSONObject();

        root.put(
                "format_version",
                BackupData.FORMAT_VERSION
        );

        root.put("exported_at", data.getExportedAt());

        JSONArray weights = new JSONArray();

        for (BackupData.WeightRecord record :
                data.getWeights()) {

            JSONObject item = new JSONObject();

            item.put("date", record.getDate());
            item.put("weight", record.getWeight());

            weights.put(item);
        }

        root.put("weights", weights);

        root.put(
                "goal_weight",
                data.getGoalWeight() == null
                        ? JSONObject.NULL
                        : data.getGoalWeight()
        );

        JSONArray notifications = new JSONArray();

        for (BackupData.NotificationRecord record :
                data.getNotifications()) {

            JSONObject item = new JSONObject();

            item.put("message", record.getMessage());
            item.put("created_at", record.getCreatedAt());
            item.put("is_read", record.isRead());

            item.put(
                    "read_at",
                    record.getReadAt() == null
                            ? JSONObject.NULL
                            : record.getReadAt()
            );

            notifications.put(item);
        }

        root.put("notifications", notifications);

        return root.toString();
    }

    /**
     * Parses and validates a decrypted JSON backup.
     *
     * No database changes occur during deserialization.
     */
    public static BackupData deserialize(String json)
            throws JSONException {

        JSONObject root = new JSONObject(json);

        long version = requireLong(
                root, "format_version"
        );

        if (version != BackupData.FORMAT_VERSION) {

            throw new JSONException(
                    "Unsupported backup format version."
            );
        }

        long exportedAt = requireLong(
                root, "exported_at"
        );

        JSONArray weightArray =
                root.getJSONArray("weights");

        if (weightArray.length() >
                BackupData.MAX_WEIGHT_RECORDS) {

            throw new JSONException(
                    "Too many weight records."
            );
        }

        List<BackupData.WeightRecord> weights =
                new ArrayList<>();

        for (int i = 0; i < weightArray.length(); i++) {

            JSONObject item = weightArray.getJSONObject(i);

            weights.add(
                    new BackupData.WeightRecord(
                            requireString(item, "date"),
                            requireDouble(item, "weight")
                    )
            );
        }

        Object goalValue = root.get("goal_weight");

        Double goalWeight = goalValue == JSONObject.NULL
                ? null
                : requireDouble(root, "goal_weight");

        JSONArray notificationArray =
                root.getJSONArray("notifications");

        if (notificationArray.length() >
                BackupData.MAX_NOTIFICATIONS) {

            throw new JSONException(
                    "Too many notification records."
            );
        }

        List<BackupData.NotificationRecord> notifications =
                new ArrayList<>();

        for (int i = 0;
             i < notificationArray.length();
             i++) {

            JSONObject item =
                    notificationArray.getJSONObject(i);

            Object readAtValue = item.get("read_at");

            Long readAt = readAtValue == JSONObject.NULL
                    ? null
                    : requireLong(item, "read_at");

            notifications.add(
                    new BackupData.NotificationRecord(
                            requireString(item, "message"),
                            requireLong(item, "created_at"),
                            requireBoolean(item, "is_read"),
                            readAt
                    )
            );
        }

        return new BackupData(
                exportedAt,
                weights,
                goalWeight,
                notifications
        );
    }

    /**
     * Rejects implicit conversion of non-string values.
     */
    private static String requireString(
            JSONObject object,
            String key) throws JSONException {

        Object value = object.get(key);

        if (!(value instanceof String)) {

            throw new JSONException(
                    "Expected string: " + key
            );
        }

        return (String) value;
    }

    /**
     * Requires an integer-valued JSON field.
     */
    private static long requireLong(
            JSONObject object,
            String key) throws JSONException {

        Object value = object.get(key);

        if (!(value instanceof Integer) &&
                !(value instanceof Long)) {

            throw new JSONException(
                    "Expected integer: " + key
            );
        }

        return ((Number) value).longValue();
    }

    /**
     * Requires a finite numeric JSON field.
     */
    private static double requireDouble(
            JSONObject object,
            String key) throws JSONException {

        Object value = object.get(key);

        if (!(value instanceof Number)) {

            throw new JSONException(
                    "Expected number: " + key
            );
        }

        double result = ((Number) value).doubleValue();

        if (!Double.isFinite(result)) {

            throw new JSONException(
                    "Invalid numeric value: " + key
            );
        }

        return result;
    }

    /**
     * Rejects strings and numbers masquerading as booleans.
     */
    private static boolean requireBoolean(
            JSONObject object,
            String key) throws JSONException {

        Object value = object.get(key);

        if (!(value instanceof Boolean)) {

            throw new JSONException(
                    "Expected boolean: " + key
            );
        }

        return (Boolean) value;
    }
}