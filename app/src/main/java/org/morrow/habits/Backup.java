package org.morrow.habits;

import android.content.ContentValues;
import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;

final class Backup {
    static final int MAX_BYTES = 32 * 1024 * 1024;
    private static final List<String> TABLES = Arrays.asList("habits", "versions", "entries", "profile", "diary");
    private Backup() {}

    static String read(InputStream input) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int count;
        while ((count = input.read(buffer)) != -1) {
            if (bytes.size() + count > MAX_BYTES) throw new IOException("Backup is larger than 32 MB.");
            bytes.write(buffer, 0, count);
        }
        return bytes.toString(StandardCharsets.UTF_8.name());
    }

    static JSONObject exportData(HabitStore store, Context context) throws JSONException {
        SQLiteDatabase db = store.getReadableDatabase();
        db.beginTransaction();
        try {
            JSONObject backup = new JSONObject();
            backup.put("format", "MORROW");
            backup.put("version", 1);
            backup.put("exportedAt", LocalDateTime.now().toString());
            JSONObject tables = new JSONObject();
            for (String table : TABLES) {
                JSONArray rows = new JSONArray();
                try (Cursor c = db.rawQuery("SELECT * FROM " + table + " ORDER BY 1", null)) {
                    while (c.moveToNext()) {
                        JSONObject row = new JSONObject();
                        for (int i = 0; i < c.getColumnCount(); i++) {
                            Object value;
                            switch (c.getType(i)) {
                                case Cursor.FIELD_TYPE_NULL: value = JSONObject.NULL; break;
                                case Cursor.FIELD_TYPE_INTEGER: value = c.getLong(i); break;
                                case Cursor.FIELD_TYPE_FLOAT: value = c.getDouble(i); break;
                                default: value = c.getString(i);
                            }
                            row.put(c.getColumnName(i), value);
                        }
                        rows.put(row);
                    }
                }
                tables.put(table, rows);
            }
            SharedPreferences p = ReminderReceiver.preferences(context);
            backup.put("tables", tables);
            backup.put("reminder", new JSONObject().put("hour", p.getInt("hour", 21))
                    .put("minute", p.getInt("minute", 0)).put("enabled", p.getBoolean("enabled", true)));
            backup.put("appearance", new JSONObject().put("theme", AppTheme.load(context).id));
            db.setTransactionSuccessful();
            return backup;
        } finally {
            db.endTransaction();
        }
    }

    static JSONObject parse(String text) throws JSONException {
        JSONObject backup = new JSONObject(text);
        if (!"MORROW".equals(string(backup, "format")) || integer(backup, "version") != 1) {
            throw new JSONException("This is not a supported MORROW backup.");
        }
        JSONObject reminder = backup.getJSONObject("reminder");
        long hour = integer(reminder, "hour"), minute = integer(reminder, "minute");
        if (hour < 0 || hour > 23 || minute < 0 || minute > 59
                || !(reminder.get("enabled") instanceof Boolean)) throw new JSONException("Invalid reminder settings.");
        if (backup.has("appearance")) {
            JSONObject appearance = backup.getJSONObject("appearance");
            keys(appearance, "theme");
            try { AppTheme.byId(string(appearance, "theme")); }
            catch (IllegalArgumentException e) { throw new JSONException("Invalid appearance theme."); }
        }
        JSONObject tables = backup.getJSONObject("tables");
        for (String table : TABLES) {
            JSONArray rows = tables.getJSONArray(table);
            if (rows.length() > 200_000) throw new JSONException("Too many records.");
            for (int i = 0; i < rows.length(); i++) validateRow(table, rows.getJSONObject(i));
        }
        if (tables.getJSONArray("profile").length() != 1) throw new JSONException("Backup must contain one profile.");
        return backup;
    }

    private static void validateRow(String table, JSONObject row) throws JSONException {
        switch (table) {
            case "habits":
                keys(row, "id", "created", "archived");
                id(row, "id"); date(row, "created");
                if (!row.isNull("archived")) {
                    date(row, "archived");
                    if (string(row, "archived").compareTo(string(row, "created")) < 0)
                        throw new JSONException("Habit archive date precedes creation.");
                }
                break;
            case "versions":
                keys(row, "habit_id", "since", "title", "type", "target", "unit");
                id(row, "habit_id"); date(row, "since");
                String title = string(row, "title"), type = string(row, "type"), unit = string(row, "unit");
                if (title.trim().isEmpty() || title.length() > 80
                        || !Arrays.asList(Habit.QUANTITY, Habit.NOTE, Habit.CHECK).contains(type)
                        || unit.length() > 24 || (type.equals(Habit.QUANTITY) && unit.trim().isEmpty()))
                    throw new JSONException("Invalid habit definition.");
                amount(row, "target", true);
                break;
            case "entries":
                keys(row, "habit_id", "day", "amount", "notes", "done");
                id(row, "habit_id"); date(row, "day"); amount(row, "amount", false);
                if (string(row, "notes").length() > 4_000_000) throw new JSONException("Habit notes are too long.");
                flag(row, "done");
                break;
            case "profile":
                keys(row, "id", "name", "goal", "birth_date", "completed", "existing_user");
                if (integer(row, "id") != 1) throw new JSONException("Invalid profile identifier.");
                flag(row, "completed"); flag(row, "existing_user");
                String name = string(row, "name"), goal = string(row, "goal"), birth = string(row, "birth_date");
                try {
                    Profile.validate(integer(row, "completed") == 1 ? name : "Not set", goal, birth);
                    if (name.length() > 80) throw new IllegalArgumentException("Name too long.");
                } catch (IllegalArgumentException | java.time.DateTimeException e) {
                    throw new JSONException("Invalid profile: " + e.getMessage());
                }
                break;
            case "diary":
                keys(row, "day", "body", "updated");
                date(row, "day");
                if (string(row, "body").length() > 100_000) throw new JSONException("Diary entry is too long.");
                try { LocalDateTime.parse(string(row, "updated")); }
                catch (java.time.DateTimeException e) { throw new JSONException("Invalid diary timestamp."); }
                break;
            default: throw new JSONException("Unknown table.");
        }
    }

    private static void keys(JSONObject row, String... fields) throws JSONException {
        if (row.length() != fields.length) throw new JSONException("Unexpected backup fields.");
        for (String field : fields) if (!row.has(field)) throw new JSONException("Missing field: " + field);
    }

    private static String string(JSONObject row, String field) throws JSONException {
        Object value = row.get(field);
        if (!(value instanceof String)) throw new JSONException("Expected text for " + field);
        return (String) value;
    }

    private static long integer(JSONObject row, String field) throws JSONException {
        Object value = row.get(field);
        if (!(value instanceof Integer) && !(value instanceof Long)) throw new JSONException("Expected integer for " + field);
        return ((Number) value).longValue();
    }

    private static void id(JSONObject row, String field) throws JSONException {
        if (integer(row, field) <= 0) throw new JSONException("Invalid record identifier.");
    }

    private static void flag(JSONObject row, String field) throws JSONException {
        long value = integer(row, field);
        if (value != 0 && value != 1) throw new JSONException("Invalid flag.");
    }

    private static void amount(JSONObject row, String field, boolean positive) throws JSONException {
        Object raw = row.get(field);
        if (!(raw instanceof Number)) throw new JSONException("Expected a numeric amount.");
        double value = ((Number) raw).doubleValue();
        if (!Double.isFinite(value) || value < 0 || value > 1_000_000 || (positive && value == 0))
            throw new JSONException("Invalid amount.");
    }

    private static void date(JSONObject row, String field) throws JSONException {
        String value = string(row, field);
        try {
            if (!LocalDate.parse(value).toString().equals(value)) throw new JSONException("Invalid date.");
        } catch (java.time.DateTimeException e) { throw new JSONException("Invalid date for " + field); }
    }

    static void restore(HabitStore store, Context context, JSONObject backup) throws JSONException {
        // Revalidate even when the caller already showed a preview.
        JSONObject checked = parse(backup.toString());
        SQLiteDatabase db = store.getWritableDatabase();
        SharedPreferences prefs = ReminderReceiver.preferences(context);
        int oldHour = prefs.getInt("hour", 21), oldMinute = prefs.getInt("minute", 0);
        boolean oldEnabled = prefs.getBoolean("enabled", true);
        String oldTheme = prefs.getString("theme", AppTheme.DEFAULT.id);
        boolean settingsChanged = false;
        boolean success = false;
        db.beginTransaction();
        try {
            for (String table : Arrays.asList("entries", "versions", "habits", "profile", "diary")) db.delete(table, null, null);
            JSONObject tables = checked.getJSONObject("tables");
            for (String table : TABLES) {
                JSONArray rows = tables.getJSONArray(table);
                for (int i = 0; i < rows.length(); i++) {
                    JSONObject row = rows.getJSONObject(i);
                    ContentValues values = new ContentValues();
                    java.util.Iterator<String> fields = row.keys();
                    while (fields.hasNext()) {
                        String field = fields.next();
                        Object value = row.get(field);
                        if (value == JSONObject.NULL) values.putNull(field);
                        else if (value instanceof Integer || value instanceof Long) values.put(field, ((Number) value).longValue());
                        else if (value instanceof Number) values.put(field, ((Number) value).doubleValue());
                        else values.put(field, (String) value);
                    }
                    db.insertOrThrow(table, null, values);
                }
            }
            requireNoRows(db, "SELECT h.id FROM habits h WHERE NOT EXISTS "
                    + "(SELECT 1 FROM versions v WHERE v.habit_id=h.id AND v.since=h.created)",
                    "Habit has no initial definition.");
            requireNoRows(db, "SELECT v.habit_id FROM versions v JOIN habits h ON h.id=v.habit_id WHERE v.since<h.created",
                    "Habit definition precedes creation.");
            requireNoRows(db, "SELECT e.habit_id FROM entries e JOIN habits h ON h.id=e.habit_id WHERE e.day<h.created",
                    "Entry precedes habit creation.");
            JSONObject reminder = checked.getJSONObject("reminder");
            String theme = checked.has("appearance")
                    ? AppTheme.byId(checked.getJSONObject("appearance").getString("theme")).id : AppTheme.DEFAULT.id;
            settingsChanged = true;
            if (!prefs.edit().putInt("hour", reminder.getInt("hour")).putInt("minute", reminder.getInt("minute"))
                    .putBoolean("enabled", reminder.getBoolean("enabled")).putString("theme", theme).commit()) {
                throw new IllegalStateException("Reminder and appearance settings could not be restored.");
            }
            db.setTransactionSuccessful();
            success = true;
        } finally {
            try { db.endTransaction(); }
            catch (RuntimeException e) { success = false; throw e; }
            finally {
                if (!success && settingsChanged && !prefs.edit().putInt("hour", oldHour).putInt("minute", oldMinute)
                        .putBoolean("enabled", oldEnabled).putString("theme", oldTheme).commit()) {
                    throw new IllegalStateException("Restore failed and local settings could not be rolled back.");
                }
            }
        }
    }

    private static void requireNoRows(SQLiteDatabase db, String sql, String message) throws JSONException {
        try (Cursor c = db.rawQuery(sql, null)) {
            if (c.moveToFirst()) throw new JSONException(message);
        }
    }
}
