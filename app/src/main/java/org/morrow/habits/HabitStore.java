package org.morrow.habits;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

final class HabitStore extends SQLiteOpenHelper {
    HabitStore(Context context) {
        super(context, "morrow.db", null, 3);
    }

    @Override public void onConfigure(SQLiteDatabase db) {
        db.setForeignKeyConstraintsEnabled(true);
    }

    @Override public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE habits (id INTEGER PRIMARY KEY, created TEXT NOT NULL, archived TEXT)");
        db.execSQL("CREATE TABLE versions (habit_id INTEGER NOT NULL REFERENCES habits(id), "
                + "since TEXT NOT NULL, title TEXT NOT NULL, type TEXT NOT NULL, target REAL NOT NULL, "
                + "unit TEXT NOT NULL, PRIMARY KEY(habit_id,since))");
        db.execSQL("CREATE TABLE entries (habit_id INTEGER NOT NULL REFERENCES habits(id), "
                + "day TEXT NOT NULL, amount REAL NOT NULL DEFAULT 0, notes TEXT NOT NULL DEFAULT '', "
                + "done INTEGER NOT NULL DEFAULT 0, PRIMARY KEY(habit_id,day))");
        String day = LocalDate.now().toString();
        seed(db, day, "Water", Habit.QUANTITY, 2, "liters");
        seed(db, day, "Green vegetables", Habit.NOTE, 1, "");
        seed(db, day, "Exercise", Habit.QUANTITY, 30, "minutes");
        seed(db, day, "Sleep", Habit.QUANTITY, 8, "hours");
        seed(db, day, "Meditation", Habit.QUANTITY, 5, "minutes");
        seed(db, day, "Limit sugar", Habit.CHECK, 1, "");
        seed(db, day, "Antioxidant foods", Habit.NOTE, 1, "");
        createProfile(db, false);
        createDiary(db);
    }

    @Override public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion < 1 || newVersion > 3) {
            throw new IllegalStateException("No database migration exists for this version.");
        }
        if (oldVersion < 2) createProfile(db, true);
        if (oldVersion < 3) createDiary(db);
    }

    private void createDiary(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE diary (day TEXT PRIMARY KEY, body TEXT NOT NULL, updated TEXT NOT NULL)");
    }

    String diary(LocalDate day) {
        try (Cursor c = getReadableDatabase().rawQuery("SELECT body FROM diary WHERE day=?",
                new String[]{day.toString()})) {
            return c.moveToFirst() ? c.getString(0) : "";
        }
    }

    void saveDiary(LocalDate day, String body) {
        if (body.length() > 100_000) throw new IllegalArgumentException("Use at most 100,000 characters per diary day.");
        ContentValues values = new ContentValues();
        values.put("day", day.toString());
        values.put("body", body);
        values.put("updated", java.time.LocalDateTime.now().toString());
        if (getWritableDatabase().insertWithOnConflict("diary", null, values, SQLiteDatabase.CONFLICT_REPLACE) == -1) {
            throw new IllegalStateException("Diary could not be saved.");
        }
    }

    List<LocalDate> diaryDays() {
        List<LocalDate> days = new ArrayList<>();
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT day FROM diary WHERE body<>'' ORDER BY day DESC", null)) {
            while (c.moveToNext()) days.add(LocalDate.parse(c.getString(0)));
        }
        return days;
    }

    private void createProfile(SQLiteDatabase db, boolean existingUser) {
        db.execSQL("CREATE TABLE profile (id INTEGER PRIMARY KEY CHECK(id=1), "
                + "name TEXT NOT NULL DEFAULT '', goal TEXT NOT NULL DEFAULT '', "
                + "birth_date TEXT NOT NULL DEFAULT '', completed INTEGER NOT NULL DEFAULT 0, "
                + "existing_user INTEGER NOT NULL)");
        db.execSQL("INSERT INTO profile(id,existing_user) VALUES(1,?)", new Object[]{existingUser ? 1 : 0});
    }

    Profile profile() {
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT name,goal,birth_date,completed,existing_user FROM profile WHERE id=1", null)) {
            if (!c.moveToFirst()) throw new IllegalStateException("Local profile is missing.");
            return new Profile(c.getString(0), c.getString(1), c.getString(2), c.getInt(3) != 0, c.getInt(4) != 0);
        }
    }

    void saveProfile(String name, String goal, String birthDate, List<Long> selectedHabits) {
        Profile.validate(name, goal, birthDate);
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            Profile previous = profile();
            if (!previous.completed && !previous.existingUser && selectedHabits != null) {
                for (Habit habit : day(LocalDate.now())) {
                    if (!selectedHabits.contains(habit.id)) archive(habit.id);
                }
            }
            ContentValues values = new ContentValues();
            values.put("name", name.trim());
            values.put("goal", goal.trim());
            values.put("birth_date", birthDate);
            values.put("completed", 1);
            if (db.update("profile", values, "id=1", null) != 1) {
                throw new IllegalStateException("Profile could not be saved.");
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    private void seed(SQLiteDatabase db, String day, String title, String type, double target, String unit) {
        ContentValues habit = new ContentValues();
        habit.put("created", day);
        long id = db.insertOrThrow("habits", null, habit);
        version(db, id, day, title, type, target, unit);
    }

    private void version(SQLiteDatabase db, long id, String day, String title, String type,
                         double target, String unit) {
        ContentValues v = new ContentValues();
        v.put("habit_id", id);
        v.put("since", day);
        v.put("title", title);
        v.put("type", type);
        v.put("target", target);
        v.put("unit", unit);
        if (db.insertWithOnConflict("versions", null, v, SQLiteDatabase.CONFLICT_REPLACE) == -1) {
            throw new IllegalStateException("Habit version could not be saved.");
        }
    }

    List<Habit> day(LocalDate date) {
        return day(date, false);
    }

    List<Habit> dayForEntry(LocalDate date) {
        return day(date, true);
    }

    private List<Habit> day(LocalDate date, boolean allowEarlier) {
        String day = date.toString();
        List<Habit> result = new ArrayList<>();
        String definition = allowEarlier
                ? "SELECT COALESCE(MAX(CASE WHEN since<=? THEN since END),MIN(since)) FROM versions WHERE habit_id=h.id"
                : "SELECT MAX(since) FROM versions WHERE habit_id=h.id AND since<=?";
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT h.id,v.title,v.type,v.target,v.unit,COALESCE(e.amount,0),"
                + "COALESCE(e.notes,''),COALESCE(e.done,0) FROM habits h "
                + "JOIN versions v ON v.habit_id=h.id AND v.since=("
                + definition + ") "
                + "LEFT JOIN entries e ON e.habit_id=h.id AND e.day=? "
                + "WHERE " + (allowEarlier ? "(h.created<=? OR h.archived IS NULL) AND " : "h.created<=? AND ")
                + "(h.archived IS NULL OR h.archived>?) ORDER BY h.id",
                new String[]{day, day, day, day})) {
            while (c.moveToNext()) {
                double amount = c.getDouble(5);
                String type = c.getString(2);
                double target = c.getDouble(3);
                boolean done = type.equals(Habit.QUANTITY)
                        ? Tracking.meetsTarget(amount, target) : c.getInt(7) != 0;
                result.add(new Habit(c.getLong(0), c.getString(1), type, target,
                        c.getString(4), amount, c.getString(6), done));
            }
        }
        return result;
    }

    void saveHabit(Habit existing, String title, String type, double target, String unit) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            String today = LocalDate.now().toString();
            if (existing == null) {
                seed(db, today, title, type, target, unit);
            } else {
                version(db, existing.id, today, title, type, target, unit);
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    void archive(long id) {
        ContentValues v = new ContentValues();
        v.put("archived", LocalDate.now().toString());
        if (getWritableDatabase().update("habits", v, "id=?", new String[]{Long.toString(id)}) != 1) {
            throw new IllegalStateException("Habit could not be archived.");
        }
    }

    void log(Habit habit, LocalDate day, double increment, String note) {
        if (day.isAfter(LocalDate.now())) throw new IllegalArgumentException("Choose today or a past date.");
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            double amount = habit.amount + increment;
            if (!Double.isFinite(amount) || amount > 1_000_000) {
                throw new IllegalArgumentException("Daily total must not exceed 1,000,000.");
            }
            extendHistory(db, habit.id, day);
            String line = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"))
                    + (habit.type.equals(Habit.QUANTITY)
                    ? "  +" + Tracking.number(increment) + " " + habit.unit : "  Completed")
                    + (note.isEmpty() ? "" : " - " + note);
            ContentValues values = new ContentValues();
            values.put("habit_id", habit.id);
            values.put("day", day.toString());
            values.put("amount", amount);
            values.put("notes", habit.notes.isEmpty() ? line : habit.notes + "\n" + line);
            values.put("done", habit.type.equals(Habit.QUANTITY)
                    ? (Tracking.meetsTarget(amount, habit.target) ? 1 : 0) : 1);
            if (db.insertWithOnConflict("entries", null, values, SQLiteDatabase.CONFLICT_REPLACE) == -1) {
                throw new IllegalStateException("Daily entry could not be saved.");
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    private void extendHistory(SQLiteDatabase db, long habitId, LocalDate day) {
        try (Cursor habit = db.rawQuery("SELECT created FROM habits WHERE id=?",
                new String[]{Long.toString(habitId)})) {
            if (!habit.moveToFirst()) throw new IllegalStateException("This habit no longer exists.");
            if (!day.isBefore(LocalDate.parse(habit.getString(0)))) return;
        }
        try (Cursor first = db.rawQuery(
                "SELECT since,title,type,target,unit FROM versions WHERE habit_id=? ORDER BY since LIMIT 1",
                new String[]{Long.toString(habitId)})) {
            if (!first.moveToFirst()) throw new IllegalStateException("This habit's history is missing.");
            // Backfill with the earliest known goal; never rewrite later definitions.
            if (day.isBefore(LocalDate.parse(first.getString(0)))) {
                version(db, habitId, day.toString(), first.getString(1), first.getString(2),
                        first.getDouble(3), first.getString(4));
            }
        }
        ContentValues values = new ContentValues();
        values.put("created", day.toString());
        if (db.update("habits", values, "id=?", new String[]{Long.toString(habitId)}) != 1) {
            throw new IllegalStateException("This habit's start date could not be saved.");
        }
    }

    void reset(long id, LocalDate day) {
        getWritableDatabase().delete("entries", "habit_id=? AND day=?",
                new String[]{Long.toString(id), day.toString()});
    }

    LocalDate firstDay() {
        try (Cursor c = getReadableDatabase().rawQuery("SELECT MIN(created) FROM habits", null)) {
            c.moveToFirst();
            return c.isNull(0) ? LocalDate.now() : LocalDate.parse(c.getString(0));
        }
    }
}
