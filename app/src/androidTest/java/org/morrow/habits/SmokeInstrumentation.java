package org.morrow.habits;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.ContentValues;
import android.content.Intent;
import android.net.Uri;
import android.provider.MediaStore;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.inspector.WindowInspector;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.CheckBox;
import android.widget.DatePicker;
import android.widget.TimePicker;
import java.util.ArrayList;
import java.util.Collections;
import org.json.JSONObject;
import org.json.JSONException;

import java.time.LocalDate;
@android.annotation.TargetApi(29)
public final class SmokeInstrumentation extends Instrumentation {
    private Activity navigationActivity;
    @Override public void onCreate(Bundle arguments) {
        super.onCreate(arguments);
        start();
    }

    @Override public void onStart() {
        Bundle result = new Bundle();
        try {
            getTargetContext().deleteDatabase("morrow.db");
            ReminderReceiver.preferences(getTargetContext()).edit()
                    .putBoolean("permissionAsked", true).putBoolean("enabled", false)
                    .putString("theme", AppTheme.DEFAULT.id)
                    .putInt("hour", 21).putInt("minute", 0).commit();
            LocalDate today = LocalDate.now();
            HabitStore db = new HabitStore(getTargetContext());
            require(db.day(today).size() == 7, "Seven starter habits");
            Habit water = db.day(today).get(0);
            db.log(water, today, 1, "First bottle");
            water = db.day(today).get(0);
            require(water.amount == 1 && !water.done, "Partial water must remain incomplete");
            db.log(water, today, 1, "Second bottle");
            water = db.day(today).get(0);
            require(water.done && water.notes.contains("First bottle")
                    && water.notes.contains("Second bottle"), "Target and incremental notes");
            db.close();
            db = new HabitStore(getTargetContext());
            require(db.day(today).get(0).done, "Database survives reopen");
            Habit vegetables = db.day(today).get(1);
            db.log(vegetables, today, 0, "Spinach and broccoli");
            require(db.day(today).get(1).done, "Food record completes habit");
            db.reset(water.id, today);
            require(db.day(today).get(0).amount == 0 && !db.day(today).get(0).done, "Reset daily entry");

            // Set up a previous-day goal to verify edits do not rewrite history.
            String yesterday = today.minusDays(1).toString();
            ContentValues created = new ContentValues();
            created.put("created", yesterday);
            db.getWritableDatabase().update("habits", created, "id=?", new String[]{Long.toString(water.id)});
            db.getWritableDatabase().execSQL("UPDATE versions SET since=? WHERE habit_id=?",
                    new Object[]{yesterday, water.id});
            db.saveHabit(db.day(today).get(0), "Water", Habit.QUANTITY, 5, "liters");
            require(db.day(today.minusDays(1)).get(0).target == 2, "Historical goal preserved");
            require(db.day(today).get(0).target == 5, "Today's edited goal");
            db.log(db.day(today.minusDays(1)).get(0), today.minusDays(1), 2, "Yesterday");
            db.archive(water.id);
            require(db.day(today).size() == 6 && db.day(today.minusDays(1)).get(0).done,
                    "Archive retains historical completion");
            db.close();

            getTargetContext().deleteDatabase("morrow.db");
            verifyProfileSetup(today);
            getTargetContext().deleteDatabase("morrow.db");
            ReminderReceiver.preferences(getTargetContext()).edit()
                    .putInt("hour", 21).putInt("minute", 0).commit();
            HabitStore ready = new HabitStore(getTargetContext());
            ready.saveProfile("Sam", "", "", null);
            ready.close();
            Activity activity = startActivitySync(new Intent(getTargetContext(), MainActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            navigationActivity = activity;
            waitForIdleSync();
            SystemClock.sleep(1000);
            activity = verifyAppearance(activity);
            verifyGitHubLinks();
            final Activity boardActivity = activity;
            verifyRadialGesture(activity);
            int[] source = new int[2], target = new int[2], tileBefore = new int[2];
            runOnMainSync(() -> {
                ViewGroup decor = (ViewGroup) boardActivity.getWindow().getDecorView();
                require(findText(decor, "Daily lineup  /  7") != null, "Bento board rendered");
                View cardButton = findDescription(decor, "Log Water");
                require(cardButton != null, "Water has accessible logging action");
                View card = (View) cardButton.getParent();
                require(card.isLongClickable(), "Card supports drag gesture");
                card.getLocationOnScreen(tileBefore);
                View vegetableTile = (View) findDescription(decor, "Log Green vegetables").getParent();
                int[] beside = new int[2];
                vegetableTile.getLocationOnScreen(beside);
                require(beside[0] >= tileBefore[0] + card.getWidth() && beside[1] == tileBefore[1],
                        "First two habits share a two-column row");
                View scroll = widgetIn(decor, android.widget.ScrollView.class);
                View menu = findText(widgetIn(decor, RadialMenu.class), "Menu");
                int[] scrollPosition = new int[2], menuPosition = new int[2];
                scroll.getLocationOnScreen(scrollPosition);
                menu.getLocationOnScreen(menuPosition);
                require(scrollPosition[1] + scroll.getHeight() <= menuPosition[1],
                        "Floating menu stays clear of scrollable habit controls");
                View drop = findDescription(decor, "Habit check-in drop target");
                require(drop != null, "Check-in drop panel exists");
                card.getLocationOnScreen(source);
                source[0] += card.getWidth() / 3;
                source[1] += 25;
                drop.getLocationOnScreen(target);
                target[0] += drop.getWidth() / 2;
                target[1] += drop.getHeight() / 2;
                require(source[1] > 0 && source[1] < decor.getHeight(), "Drag source is on-screen: " + source[1]);
            });
            long down = SystemClock.uptimeMillis();
            pointer(down, MotionEvent.ACTION_DOWN, source[0], source[1]);
            SystemClock.sleep(800);
            for (int i = 1; i <= 20; i++) {
                pointer(down, MotionEvent.ACTION_MOVE, source[0] + (target[0] - source[0]) * i / 20f,
                        source[1] + (target[1] - source[1]) * i / 20f);
                SystemClock.sleep(30);
            }
            pointer(down, MotionEvent.ACTION_UP, target[0], target[1]);
            waitForIdleSync();
            SystemClock.sleep(300);
            int[] inputPosition = new int[2];
            runOnMainSync(() -> {
                EditText amount = findInput("Amount to add (liters)");
                require(amount != null, "Drag opens quantity input");
                amount.getLocationOnScreen(inputPosition);
                inputPosition[0] += amount.getWidth() / 2;
                inputPosition[1] += amount.getHeight() / 2;
            });
            long tap = SystemClock.uptimeMillis();
            pointer(tap, MotionEvent.ACTION_DOWN, inputPosition[0], inputPosition[1]);
            pointer(tap, MotionEvent.ACTION_UP, inputPosition[0], inputPosition[1]);
            if (android.os.Build.VERSION.SDK_INT >= 30) {
                long keyboardDeadline = SystemClock.uptimeMillis() + 5000;
                boolean[] keyboard = {false};
                do {
                    runOnMainSync(() -> {
                        EditText input = findInput("Amount to add (liters)");
                        keyboard[0] = input.getRootWindowInsets().isVisible(android.view.WindowInsets.Type.ime());
                    });
                    if (!keyboard[0]) SystemClock.sleep(50);
                } while (!keyboard[0] && SystemClock.uptimeMillis() < keyboardDeadline);
            } else SystemClock.sleep(1000);
            waitForIdleSync();
            runOnMainSync(() -> {
                require(windowText("Daily check-in") != null, "Real drag opens check-in form");
                EditText amount = findInput("Amount to add (liters)");
                require(amount != null, "Quantity input exists");
                if (android.os.Build.VERSION.SDK_INT >= 30) {
                    require(amount.getRootWindowInsets().isVisible(android.view.WindowInsets.Type.ime()),
                            "Keyboard is actually open for entry test");
                    View save = windowText("Save progress");
                    android.graphics.Rect visible = new android.graphics.Rect();
                    save.getWindowVisibleDisplayFrame(visible);
                    int[] position = new int[2];
                    save.getLocationOnScreen(position);
                    require(save.isShown() && position[1] + save.getHeight() <= visible.bottom,
                            "Save remains above the open keyboard");
                }
                amount.setText("0");
                windowText("Save progress").performClick();
                require(amount.getError() != null && windowText("Daily check-in") != null,
                        "Invalid amount cannot be saved");
                windowText("+1").performClick();
                require(windowText("After saving: 1 / 2 liters") != null && amount.getText().toString().equals("1"),
                        "Quick amount fills input and previews the new total");
                try (HabitStore unchanged = new HabitStore(getTargetContext())) {
                    require(unchanged.day(today).get(0).amount == 0, "Shortcut does not save before confirmation");
                }
                findInput("Notes (optional)").setText("First bottle");
                windowText("Save progress").performClick();
            });
            waitForIdleSync();
            HabitStore verify = new HabitStore(getTargetContext());
            require(verify.day(today).get(0).amount == 1 && !verify.day(today).get(0).done,
                    "Drag plus incremental entry stays in To do");
            runOnMainSync(() -> findDescription(boardActivity.getWindow().getDecorView(), "Log Water").performClick());
            waitForIdleSync();
            runOnMainSync(() -> {
                View previous = windowText("Previous entries");
                View history = findText((View) previous.getParent(), verify.day(today).get(0).notes);
                require(history != null && history.getVisibility() == View.GONE, "Previous notes start collapsed");
                previous.performClick();
                require(history.getVisibility() == View.VISIBLE && verify.day(today).get(0).notes.contains("First bottle"),
                        "Previous notes can be expanded without rewriting them");
                EditText amount = findInput("Amount to add (liters)");
                amount.setText("1000000");
                require(windowText("Daily total must not exceed 1,000,000.") != null,
                        "Preview reports a total that cannot be saved");
                windowText("Save progress").performClick();
                require(amount.getError() != null && verify.day(today).get(0).amount == 1,
                        "Over-limit total does not alter the existing entry");
                windowText("Use remaining 1 liters").performClick();
                require(windowText("After saving: 2 / 2 liters  /  Goal reached") != null
                        && verify.day(today).get(0).amount == 1, "Remaining shortcut previews goal without saving");
                windowText("Save progress").performClick();
            });
            waitForIdleSync();
            require(verify.day(today).get(0).done, "Second UI entry completes water");
            runOnMainSync(() -> {
                View tile = (View) findDescription(boardActivity.getWindow().getDecorView(), "Log Water").getParent();
                int[] position = new int[2];
                tile.getLocationOnScreen(position);
                require(position[0] == tileBefore[0] && position[1] == tileBefore[1],
                        "Completed habit stays in its original tile position");
                findDescription(boardActivity.getWindow().getDecorView(), "Log Green vegetables").performClick();
            });
            waitForIdleSync();
            runOnMainSync(() -> {
                EditText details = findInput("What did you eat or do? (required)");
                windowText("Save entry").performClick();
                require(details.getError() != null && !verify.day(today).get(1).done,
                        "Food details are still required");
                details.setText("Spinach and broccoli");
                windowText("Cancel").performClick();
            });
            waitForIdleSync();
            require(!verify.day(today).get(1).done && verify.day(today).get(1).notes.isEmpty(),
                    "Cancel does not persist draft details");
            runOnMainSync(() -> {
                View decor = boardActivity.getWindow().getDecorView();
                require(findText(decor, "1 / 7 completed") != null, "Completed count updated without regrouping tiles");
                navigate("Insights");
                require(findText(decor, "14%") != null, "Weekly summary reflects one of seven");
                findText(decor, "Monthly").performClick();
                require(findText(decor, "14%") != null, "Monthly summary reflects one of seven");
                navigate("Settings");
                require(findText(decor, "Reminder time   21:00") != null, "Default reminder is 21:00");
            });
            runOnMainSync(() -> navigate("Diary"));
            waitForIdleSync();
            runOnMainSync(() -> {
                DiaryEditor editor = windowWidget(DiaryEditor.class);
                require(editor != null, "Notebook diary editor exists");
                editor.setText("Today I walked outside.\nA little progress, a calmer mind.");
                windowText("Save diary").performClick();
                navigate("Today");
                navigate("Diary");
                require(windowWidget(DiaryEditor.class).getText().toString()
                        .equals("Today I walked outside.\nA little progress, a calmer mind."),
                        "Diary persists across navigation");
                windowWidget(DiaryEditor.class).append("\nGrateful for the little things.");
                navigate("Today");
                require(verify.diary(today).endsWith("Grateful for the little things."),
                        "Leaving diary saves new writing without an explicit Save tap");
                findDescription(boardActivity.getWindow().getDecorView(), "Add habit").performClick();
            });
            waitForIdleSync();
            runOnMainSync(() -> {
                findInput("Habit name").setText("Read a chapter");
                windowText("Done").performClick();
                windowText("Save").performClick();
            });
            require(verify.day(today).size() == 8
                    && verify.day(today).get(7).title.equals("Read a chapter"), "Prominent Add habit saves custom name");
            verify.saveDiary(today.minusDays(1), "Yesterday's separate page.");
            require(!verify.diary(today).equals(verify.diary(today.minusDays(1))), "Diary dates remain separate");
            verifyBackdatedEntries(boardActivity, verify, today);
            verifyTransfer(verify, today);
            verifyFileTransfer(boardActivity, verify, today);
            verify.close();
            runOnMainSync(boardActivity::finish);
            if (android.os.Build.VERSION.SDK_INT >= 33) {
                getUiAutomation().grantRuntimePermission(getTargetContext().getPackageName(),
                        android.Manifest.permission.POST_NOTIFICATIONS);
            }
            ReminderReceiver.preferences(getTargetContext()).edit()
                    .putBoolean("enabled", true).putInt("hour", 21).putInt("minute", 0).commit();
            require(ReminderReceiver.allowed(getTargetContext()), "Notifications permitted");
            ReminderReceiver.schedule(getTargetContext());
            new ReminderReceiver().onReceive(getTargetContext(), new Intent(ReminderReceiver.ACTION));
            android.app.NotificationManager notifications =
                    getTargetContext().getSystemService(android.app.NotificationManager.class);
            long deliveryDeadline = SystemClock.uptimeMillis() + 3000;
            while (notifications.getActiveNotifications().length == 0
                    && SystemClock.uptimeMillis() < deliveryDeadline) SystemClock.sleep(50);
            require(notifications.getActiveNotifications().length == 1, "Local reminder notification appears");
            notifications.cancel(7);
            long notificationDeadline = SystemClock.uptimeMillis() + 3000;
            while (notifications.getActiveNotifications().length != 0
                    && SystemClock.uptimeMillis() < notificationDeadline) SystemClock.sleep(50);
            ReminderReceiver.preferences(getTargetContext()).edit().putBoolean("enabled", false).commit();
            new ReminderReceiver().onReceive(getTargetContext(), new Intent(ReminderReceiver.ACTION));
            require(notifications.getActiveNotifications().length == 0, "Disabled reminder stays silent");
            result.putString("stream", "MORROW database and board smoke tests passed.");
            finish(Activity.RESULT_OK, result);
        } catch (Throwable failure) {
            android.util.Log.e("MORROW_TEST", "Smoke test failed", failure);
            result.putString("stream", android.util.Log.getStackTraceString(failure));
            finish(Activity.RESULT_CANCELED, result);
        }
    }

    private Activity verifyAppearance(Activity activity) {
        for (AppTheme palette : AppTheme.ALL) {
            AppTheme before = AppTheme.load(getTargetContext());
            runOnMainSync(() -> {
                navigate("Settings");
                windowText("Choose color style").performClick();
            });
            waitForIdleSync();
            runOnMainSync(() -> {
                View choice = findDescription(windowText("Wear your colors.").getRootView(),
                        "Preview " + palette.name + " theme");
                choice.performClick();
                TextView preview = (TextView) windowText(palette.name + " rhythm");
                require(choice.isSelected() && preview.getCurrentTextColor() == palette.text,
                        "Theme preview changes immediately");
                require(AppTheme.load(getTargetContext()) == before, "Preview does not change saved appearance");
                windowText("Cancel").performClick();
            });
            waitForIdleSync();
            require(AppTheme.load(getTargetContext()) == before, "Cancel preserves previous appearance");
            runOnMainSync(() -> windowText("Choose color style").performClick());
            waitForIdleSync();
            runOnMainSync(() -> {
                findDescription(windowText("Wear your colors.").getRootView(),
                        "Preview " + palette.name + " theme").performClick();
                windowText("Apply theme").performClick();
                require(AppTheme.load(getTargetContext()) == palette, "Apply persists the selected theme");
                require(((TextView) windowText("Your space.")).getCurrentTextColor() == palette.text,
                        "Settings uses the selected palette");
                verifyBackdrop(windowText("Your space."), palette);
                RadialMenu menu = widgetIn(activity.getWindow().getDecorView(), RadialMenu.class);
                android.graphics.drawable.RippleDrawable background =
                        (android.graphics.drawable.RippleDrawable) findText(menu, "Menu").getBackground();
                require(((android.graphics.drawable.GradientDrawable) background.getDrawable(0))
                        .getColor().getDefaultColor() == palette.menu, "Circular menu uses the selected team colors");
                navigate("Diary");
                DiaryEditor diary = windowWidget(DiaryEditor.class);
                require(diary.getCurrentTextColor() == palette.text, "Diary uses the selected palette");
                verifyBackdrop(diary, palette);
                if (palette == AppTheme.ALL.get(0)) diary.setText("Theme changes keep my diary.");
                else require(diary.getText().toString().equals("Theme changes keep my diary."),
                        "Theme changes preserve diary text");
                navigate("Insights");
                require(((TextView) windowText("See how far\nyou've come.")).getCurrentTextColor() == palette.text,
                        "Insights uses the selected palette");
                verifyBackdrop(windowText("See how far\nyou've come."), palette);
                navigate("Today");
                verifyBackdrop(windowText("Your day, your pace."), palette);
                View tile = (View) findDescription(activity.getWindow().getDecorView(), "Log Water").getParent();
                require(((TextView) findText(tile, "Water")).getCurrentTextColor() == palette.tileText,
                        "Contrasting tiles use their own readable foreground");
                findDescription(activity.getWindow().getDecorView(), "Log Water").performClick();
                TextView save = (TextView) windowText("Save progress");
                require(save.getCurrentTextColor() == palette.onAccent,
                        "Entry actions use the correct foreground for vibrant accents");
                windowText("Cancel").performClick();
            });
            waitForIdleSync();
        }
        runOnMainSync(activity::finish);
        waitForIdleSync();
        Activity reopened = startActivitySync(new Intent(getTargetContext(), MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        navigationActivity = reopened;
        waitForIdleSync();
        runOnMainSync(() -> {
            require(AppTheme.load(getTargetContext()).id.equals("rcb"), "Appearance survives reopening");
            require(((TextView) findText(reopened.getWindow().getDecorView(), "Your day, your pace."))
                    .getCurrentTextColor() == AppTheme.byId("rcb").text, "Reopened Today uses saved colors");
        });
        return reopened;
    }

    private void verifyGitHubLinks() {
        ArrayList<Intent> opened = new ArrayList<>();
        boolean[] unavailable = {false};
        ActivityMonitor monitor = new ActivityMonitor() {
            @Override public ActivityResult onStartActivity(Intent intent) {
                if (Intent.ACTION_VIEW.equals(intent.getAction())
                        && intent.getData() != null && "github.com".equals(intent.getData().getHost())) {
                    if (unavailable[0]) throw new android.content.ActivityNotFoundException("Test: no browser");
                    opened.add(new Intent(intent));
                    return new ActivityResult(Activity.RESULT_CANCELED, null);
                }
                return null;
            }
        };
        addMonitor(monitor);
        try {
            runOnMainSync(() -> {
                navigate("Settings");
                windowText("View repository / give a star").performClick();
                windowText("Report issue / suggest feature").performClick();
                require(opened.size() == 2
                        && opened.get(0).getDataString().equals("https://github.com/bavithiranhardy14/marrow")
                        && opened.get(1).getDataString().equals("https://github.com/bavithiranhardy14/marrow/issues/new"),
                        "Settings launches the requested repository and new-issue URLs");
                for (Intent intent : opened) {
                    require(intent.getExtras() == null, "GitHub links do not attach personal data");
                }
                unavailable[0] = true;
                windowText("View repository / give a star").performClick();
                require(windowText("No browser is available to open GitHub. You can use this URL:\n"
                        + "https://github.com/bavithiranhardy14/marrow") != null,
                        "Missing browser shows an explicit error with the usable URL");
                windowText("OK").performClick();
                navigate("Today");
            });
        } finally {
            removeMonitor(monitor);
        }
    }

    private void verifyBackdrop(View view, AppTheme palette) {
        while (!(view.getBackground() instanceof TeamBackdrop) && view.getParent() instanceof View) {
            view = (View) view.getParent();
        }
        require(view.getBackground() instanceof TeamBackdrop
                && ((TeamBackdrop) view.getBackground()).theme == palette,
                "Every page uses the selected team background");
    }

    private void verifyFileTransfer(Activity activity, HabitStore store, LocalDate today) throws Exception {
        ContentValues file = new ContentValues();
        file.put(MediaStore.Downloads.DISPLAY_NAME, "morrow-test-backup.json");
        file.put(MediaStore.Downloads.MIME_TYPE, "application/json");
        Uri uri = getTargetContext().getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, file);
        require(uri != null, "Test backup document created");
        try {
            runOnMainSync(() -> {
                navigate("Settings");
                ((MainActivity) activity).onActivityResult(40, Activity.RESULT_OK, new Intent().setData(uri));
            });
            waitForIdleSync();
            waitForWindow("Saving your backup", false);
            JSONObject exported;
            try (java.io.InputStream input = getTargetContext().getContentResolver().openInputStream(uri)) {
                require(input != null, "Exported backup is readable");
                exported = Backup.parse(Backup.read(input));
            }
            require(exported.getJSONObject("tables").toString().equals(
                    Backup.exportData(store, getTargetContext()).getJSONObject("tables").toString()),
                    "Downloaded JSON contains complete local data");
            require(exported.getJSONObject("appearance").getString("theme").equals(AppTheme.load(getTargetContext()).id),
                    "Downloaded backup includes selected theme");
            store.saveDiary(today, "Will be replaced from exported file.");
            runOnMainSync(() -> ((MainActivity) activity).onActivityResult(41, Activity.RESULT_OK, new Intent().setData(uri)));
            waitForWindow("Replace and restore", true);
            require(store.diary(today).equals("Will be replaced from exported file."),
                    "Restore waits for confirmation before replacing data");
            runOnMainSync(() -> windowText("Replace and restore").performClick());
            waitForWindow("Restoring your space", false);
            require(Backup.exportData(store, getTargetContext()).getJSONObject("tables").toString().equals(
                    exported.getJSONObject("tables").toString()), "File-picker restore restores complete data");
        } finally {
            getTargetContext().getContentResolver().delete(uri, null, null);
        }
    }

    private void waitForWindow(String text, boolean present) {
        long deadline = SystemClock.uptimeMillis() + 15_000;
        boolean[] matched = {false};
        do {
            waitForIdleSync();
            runOnMainSync(() -> matched[0] = (windowText(text) != null) == present);
            if (matched[0]) return;
            SystemClock.sleep(100);
        } while (SystemClock.uptimeMillis() < deadline);
        require(false, "Window state did not settle: " + text);
    }

    private void verifyProfileSetup(LocalDate today) {
        Activity[] setup = {startActivitySync(new Intent(getTargetContext(), MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))};
        waitForIdleSync();
        runOnMainSync(() -> {
            View decor = setup[0].getWindow().getDecorView();
            require(findText(decor, "Start my MORROW") != null, "First launch requires local setup");
            require(windowWidget(RadialMenu.class).getVisibility() == View.GONE, "Main menu hidden until setup");
            findText(decor, "Start my MORROW").performClick();
            require(findInput("Your name (required)").getError() != null, "Empty name rejected");
            findInput("Your name (required)").setText("Sam");
            findInput("Personal goal (optional)").setText("Feel healthier");
            findText(decor, "Choose date of birth (optional)").performClick();
        });
        waitForIdleSync();
        runOnMainSync(() -> {
            DatePicker picker = windowWidget(DatePicker.class);
            require(picker != null, "DOB picker opens");
            picker.updateDate(2000, 10, 29);
            windowText("OK").performClick();
        });
        waitForIdleSync();
        runOnMainSync(() -> {
            View decor = setup[0].getWindow().getDecorView();
            require(findText(decor, "29 Nov 2000  /  Age: "
                    + Profile.age(LocalDate.of(2000, 11, 29), today)) != null, "Age displayed from DOB");
            findText(decor, "Reminder time   21:00").performClick();
        });
        waitForIdleSync();
        runOnMainSync(() -> {
            TimePicker picker = windowWidget(TimePicker.class);
            require(picker != null, "Reminder time picker opens");
            picker.setHour(20);
            picker.setMinute(30);
            windowText("OK").performClick();
        });
        waitForIdleSync();
        runOnMainSync(() -> {
            View decor = setup[0].getWindow().getDecorView();
            CheckBox choice = (CheckBox) findText(decor, "Limit sugar");
            choice.setChecked(false);
            require(findText(decor, "Your color style") != null, "First-time setup offers team colors");
            findText(decor, "Choose color style").performClick();
        });
        waitForIdleSync();
        runOnMainSync(() -> {
            View picker = windowText("Wear your colors.").getRootView();
            findDescription(picker, "Preview RCB theme").performClick();
            windowText("Apply theme").performClick();
            require(AppTheme.load(getTargetContext()) == AppTheme.DEFAULT,
                    "Onboarding theme selection stays unsaved until profile submission");
            require(findInput("Your name (required)").getText().toString().equals("Sam")
                    && findInput("Personal goal (optional)").getText().toString().equals("Feel healthier"),
                    "Choosing colors preserves typed profile details");
            View decor = setup[0].getWindow().getDecorView();
            require(findText(decor, "RCB rhythm") != null, "Onboarding displays the chosen live preview");
            findText(decor, "Choose color style").performClick();
        });
        waitForIdleSync();
        runOnMainSync(() -> {
            findDescription(windowText("Wear your colors.").getRootView(), "Preview Barcelona theme").performClick();
            windowText("Cancel").performClick();
            require(findText(setup[0].getWindow().getDecorView(), "RCB rhythm") != null,
                    "Cancel preserves the onboarding theme draft");
        });
        ActivityMonitor monitor = addMonitor(MainActivity.class.getName(), null, false);
        try {
            runOnMainSync(setup[0]::recreate);
            Activity recreated = waitForMonitorWithTimeout(monitor, 5000);
            require(recreated != null, "Onboarding activity recreated");
            setup[0] = recreated;
        } finally {
            removeMonitor(monitor);
        }
        waitForIdleSync();
        runOnMainSync(() -> {
            View decor = setup[0].getWindow().getDecorView();
            require(findText(decor, "RCB rhythm") != null, "Theme draft survives activity recreation");
            require(findText(decor, "Reminder time   20:30") != null
                    && !((CheckBox) findText(decor, "Limit sugar")).isChecked(),
                    "Theme selection and recreation preserve reminder and starter drafts");
            findText(decor, "Start my MORROW").performClick();
        });
        waitForIdleSync();
        HabitStore verify = new HabitStore(getTargetContext());
        require(verify.profile().completed && verify.profile().name.equals("Sam")
                && verify.profile().goal.equals("Feel healthier"), "Profile persisted");
        require(verify.profile().birthDate.equals("2000-11-29"), "DOB saved from picker");
        require(ReminderReceiver.preferences(getTargetContext()).getInt("hour", 0) == 20
                && ReminderReceiver.preferences(getTargetContext()).getInt("minute", 0) == 30,
                "Chosen reminder time persisted");
        require(verify.day(today).size() == 6, "Starter habit selection applied");
        require(verify.dayForEntry(today.minusDays(1)).size() == 6,
                "Past-day logging does not reintroduce deselected starter habits");
        require(AppTheme.load(getTargetContext()) == AppTheme.RCB, "First-time profile saves the selected theme");
        runOnMainSync(setup[0]::finish);
        Activity reopened = startActivitySync(new Intent(getTargetContext(), MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        navigationActivity = reopened;
        waitForIdleSync();
        runOnMainSync(() -> {
            View decor = reopened.getWindow().getDecorView();
            require(findText(decor, "Start my MORROW") == null, "Setup not repeated on reopen");
            verifyBackdrop(findText(decor, "Your day, your pace."), AppTheme.RCB);
            navigate("Settings");
            findText(decor, "Edit profile").performClick();
            require(findText(reopened.getWindow().getDecorView(), "Your color style") == null,
                    "Profile editing does not repeat onboarding theme selection");
            findInput("Your name (required)").setText("Alex");
            findText(decor, "Save profile").performClick();
        });
        require(verify.profile().name.equals("Alex") && verify.day(today).size() == 6,
                "Editing profile preserves selected habits");
        require(AppTheme.load(getTargetContext()) == AppTheme.RCB, "Profile editing preserves the selected theme");
        verify.saveProfile("Alex", "", "2000-11-29", Collections.emptyList());
        require(verify.profile().birthDate.equals("2000-11-29") && verify.day(today).size() == 6,
                "DOB persists and profile edits do not reapply selection");
        verify.close();
        runOnMainSync(reopened::finish);
        getTargetContext().deleteDatabase("morrow.db");

        // Simulate the existing v1 schema, then open the new helper to migrate.
        HabitStore legacy = new HabitStore(getTargetContext());
        Habit water = legacy.day(today).get(0);
        legacy.log(water, today, 1, "Before upgrade");
        legacy.getWritableDatabase().execSQL("DROP TABLE profile");
        legacy.getWritableDatabase().execSQL("DROP TABLE diary");
        legacy.getWritableDatabase().setVersion(1);
        legacy.close();
        HabitStore migrated = new HabitStore(getTargetContext());
        require(migrated.profile().existingUser && !migrated.profile().completed, "Existing user migration");
        migrated.saveProfile("Existing user", "", "", new ArrayList<>());
        require(migrated.day(today).size() == 7 && migrated.day(today).get(0).amount == 1
                && migrated.day(today).get(0).notes.contains("Before upgrade"),
                "Upgrade and setup preserve existing habits and progress");
        migrated.getWritableDatabase().execSQL("DROP TABLE diary");
        migrated.getWritableDatabase().setVersion(2);
        migrated.close();
        HabitStore diaryUpgrade = new HabitStore(getTargetContext());
        require(diaryUpgrade.profile().name.equals("Existing user")
                && diaryUpgrade.day(today).get(0).amount == 1 && diaryUpgrade.diary(today).isEmpty(),
                "Version 1.1 migration adds diary without losing profile or habits");
        diaryUpgrade.close();
    }

    private void navigate(String screen) {
        RadialMenu menu = widgetIn(navigationActivity.getWindow().getDecorView(), RadialMenu.class);
        require(menu != null && menu.getVisibility() == View.VISIBLE, "Floating main menu available");
        if (!menu.isExpanded()) findText(menu, "Menu").performClick();
        View item = findDescription(menu, "Navigate to " + screen);
        require(item != null && item.getVisibility() == View.VISIBLE, "Expanded menu item: " + screen);
        item.performClick();
    }

    private void verifyRadialGesture(Activity activity) {
        int[] source = new int[2], target = new int[2];
        runOnMainSync(() -> {
            RadialMenu menu = windowWidget(RadialMenu.class);
            View circle = findText(menu, "Menu");
            circle.getLocationOnScreen(source);
            source[0] += circle.getWidth() / 2;
            source[1] += circle.getHeight() / 2;
        });
        long down = SystemClock.uptimeMillis();
        pointer(down, MotionEvent.ACTION_DOWN, source[0], source[1]);
        SystemClock.sleep(700);
        waitForIdleSync();
        runOnMainSync(() -> {
            RadialMenu menu = windowWidget(RadialMenu.class);
            require(menu.isExpanded(), "Holding circle expands menu");
            View diary = findDescription(menu, "Navigate to Diary");
            diary.getLocationOnScreen(target);
            target[0] += diary.getWidth() / 2;
            target[1] += diary.getHeight() / 2;
        });
        pointer(down, MotionEvent.ACTION_MOVE, target[0], target[1]);
        waitForIdleSync();
        runOnMainSync(() -> require(findDescription(windowWidget(RadialMenu.class), "Navigate to Diary").isSelected(),
                "Dragging highlights diary before release"));
        pointer(down, MotionEvent.ACTION_UP, target[0], target[1]);
        waitForIdleSync();
        runOnMainSync(() -> {
            require(windowWidget(DiaryEditor.class) != null, "Release opens highlighted diary");
            require(!windowWidget(RadialMenu.class).isExpanded(), "Menu closes after release");
            navigate("Today");
        });
        down = SystemClock.uptimeMillis();
        pointer(down, MotionEvent.ACTION_DOWN, source[0], source[1]);
        SystemClock.sleep(700);
        pointer(down, MotionEvent.ACTION_UP, source[0], source[1]);
        waitForIdleSync();
        runOnMainSync(() -> require(findText(activity.getWindow().getDecorView(), "Daily lineup  /  7") != null,
                "Release over center cancels without navigation"));
    }

    private void verifyBackdatedEntries(Activity activity, HabitStore store, LocalDate today) {
        LocalDate yesterday = today.minusDays(1);
        require(store.day(yesterday).isEmpty(), "Untracked days do not count before backfilling");
        runOnMainSync(() -> {
            navigate("Today");
            View previous = findDescription(activity.getWindow().getDecorView(), "Previous day");
            require(previous.isEnabled(), "Previous day is available even on installation day");
            previous.performClick();
            findDescription(activity.getWindow().getDecorView(), "Log Sleep").performClick();
        });
        waitForIdleSync();
        runOnMainSync(() -> {
            findInput("Amount to add (hours)").setText("7.5");
            windowText("Cancel").performClick();
        });
        require(store.day(yesterday).isEmpty() && store.firstDay().equals(today),
                "Cancel neither backfills an entry nor changes tracking start");
        runOnMainSync(() -> findDescription(activity.getWindow().getDecorView(), "Log Sleep").performClick());
        waitForIdleSync();
        runOnMainSync(() -> {
            findInput("Amount to add (hours)").setText("7.5");
            windowText("Save progress").performClick();
        });
        require(store.day(yesterday).size() == 1 && store.day(yesterday).get(0).title.equals("Sleep")
                && store.day(yesterday).get(0).amount == 7.5, "Last night's sleep saves to yesterday");
        require(store.day(today).get(3).amount == 0 && store.day(today).get(0).amount == 2,
                "Backfilling sleep does not change today's sleep or other records");
        store.saveHabit(store.day(today).get(3), "Sleep", Habit.QUANTITY, 9, "hours");
        require(store.day(yesterday).get(0).target == 8 && store.day(today).get(3).target == 9,
                "Backfilled goals stay historical when today's target changes");
        LocalDate older = today.minusMonths(2);
        Habit sleep = store.dayForEntry(older).get(3);
        boolean rejected = false;
        try { store.log(sleep, older, 1_000_001, "Invalid amount"); }
        catch (IllegalArgumentException e) { rejected = true; }
        require(rejected && store.firstDay().equals(yesterday),
                "Rejected backfill leaves tracking dates unchanged");
        store.log(sleep, older, 8, "Earlier night's sleep");
        require(store.day(older).size() == 1 && store.day(older).get(0).done
                && store.day(older).get(0).target == 8 && store.day(today).get(3).target == 9,
                "Older entries use the earliest goal without changing later history or other start dates");
        runOnMainSync(() -> {
            findDescription(activity.getWindow().getDecorView(), "Choose date").performClick();
        });
        waitForIdleSync();
        runOnMainSync(() -> {
            DatePicker picker = windowWidget(DatePicker.class);
            picker.updateDate(older.getYear(), older.getMonthValue() - 1, older.getDayOfMonth());
            require(picker.getYear() == older.getYear() && picker.getMonth() == older.getMonthValue() - 1
                    && picker.getDayOfMonth() == older.getDayOfMonth(), "Picker accepts the requested older date");
            windowText("OK").performClick();
        });
        waitForIdleSync();
        runOnMainSync(() -> {
            TextView date = (TextView) findDescription(activity.getWindow().getDecorView(), "Choose date");
            require(date.getText().toString().equals(older.format(java.time.format.DateTimeFormatter.ofPattern("EEE, d MMM yyyy"))),
                    "Older date applied to Today: " + date.getText());
            findDescription(activity.getWindow().getDecorView(), "Log Sleep").performClick();
        });
        waitForIdleSync();
        runOnMainSync(() -> {
            windowText("Previous entries").performClick();
            require(windowText(store.day(older).get(0).notes) != null,
                    "Date picker reopens the saved earlier sleep: " + store.day(older).get(0).notes);
            windowText("Cancel").performClick();
            findDescription(activity.getWindow().getDecorView(), "Choose date").performClick();
        });
        waitForIdleSync();
        runOnMainSync(() -> {
            DatePicker picker = windowWidget(DatePicker.class);
            picker.updateDate(today.getYear(), today.getMonthValue() - 1, today.getDayOfMonth());
            windowText("OK").performClick();
        });
    }

    private void verifyTransfer(HabitStore store, LocalDate today) throws JSONException {
        store.archive(store.day(today).get(7).id);
        ReminderReceiver.preferences(getTargetContext()).edit().putInt("hour", 19).putInt("minute", 45).commit();
        AppTheme.save(getTargetContext(), AppTheme.byId("csk"));
        JSONObject backup = Backup.parse(Backup.exportData(store, getTargetContext()).toString());
        String expectedTables = backup.getJSONObject("tables").toString();
        store.saveProfile("Temporary name", "", "", null);
        store.saveDiary(today, "Temporary diary");
        store.saveHabit(null, "Temporary habit", Habit.CHECK, 1, "");
        AppTheme.save(getTargetContext(), AppTheme.byId("barcelona"));
        Backup.restore(store, getTargetContext(), backup);
        require(Backup.exportData(store, getTargetContext()).getJSONObject("tables").toString().equals(expectedTables),
                "Backup restores every table including archive, history, diary and profile");
        require(ReminderReceiver.preferences(getTargetContext()).getInt("hour", 0) == 19
                && ReminderReceiver.preferences(getTargetContext()).getInt("minute", 0) == 45,
                "Backup restores reminder time");
        require(AppTheme.load(getTargetContext()).id.equals("csk"), "Backup restores appearance");
        Backup.restore(store, getTargetContext(), backup);
        require(Backup.exportData(store, getTargetContext()).getJSONObject("tables").toString().equals(expectedTables),
                "Repeated replacement restore does not duplicate data");
        JSONObject malformed = new JSONObject(backup.toString());
        malformed.getJSONObject("tables").getJSONArray("entries").getJSONObject(0).put("habit_id", 999999);
        boolean rejected = false;
        try { Backup.restore(store, getTargetContext(), malformed); }
        catch (android.database.SQLException e) { rejected = true; }
        require(rejected, "Orphan entry backup rejected");
        require(Backup.exportData(store, getTargetContext()).getJSONObject("tables").toString().equals(expectedTables),
                "Failed restore rolls back local data");
        require(AppTheme.load(getTargetContext()).id.equals("csk"), "Failed restore preserves appearance");
        malformed = new JSONObject(backup.toString());
        malformed.getJSONObject("appearance").put("theme", "unknown-team");
        rejected = false;
        try { Backup.parse(malformed.toString()); } catch (JSONException e) { rejected = true; }
        require(rejected, "Unknown appearance rejected before restore");
        JSONObject legacy = new JSONObject(backup.toString());
        legacy.remove("appearance");
        Backup.restore(store, getTargetContext(), legacy);
        require(AppTheme.load(getTargetContext()) == AppTheme.DEFAULT
                && Backup.exportData(store, getTargetContext()).getJSONObject("tables").toString().equals(expectedTables),
                "Older backups without appearance restore records with the default team style");
        for (String retired : new String[]{"morrow", "real-madrid"}) {
            legacy.put("appearance", new JSONObject().put("theme", retired));
            Backup.restore(store, getTargetContext(), legacy);
            require(AppTheme.load(getTargetContext()) == AppTheme.byId(retired)
                    && Backup.exportData(store, getTargetContext()).getJSONObject("tables").toString().equals(expectedTables),
                    "Retired theme backups migrate without changing records");
        }
        Backup.restore(store, getTargetContext(), backup);
        malformed = new JSONObject(backup.toString());
        malformed.getJSONObject("reminder").put("hour", 50);
        rejected = false;
        try { Backup.parse(malformed.toString()); } catch (JSONException e) { rejected = true; }
        require(rejected, "Invalid reminder backup rejected before replacement");
        rejected = false;
        try { Backup.parse(backup.toString().substring(0, 100)); } catch (JSONException e) { rejected = true; }
        require(rejected, "Truncated backup rejected");
        malformed = new JSONObject(backup.toString());
        malformed.getJSONObject("tables").getJSONArray("habits").getJSONObject(0).put("unexpected", "field");
        rejected = false;
        try { Backup.parse(malformed.toString()); } catch (JSONException e) { rejected = true; }
        require(rejected, "Unexpected schema fields rejected");
    }

    private static <T extends View> T windowWidget(Class<T> type) {
        for (View root : WindowInspector.getGlobalWindowViews()) {
            T found = widgetIn(root, type);
            if (found != null) return found;
        }
        return null;
    }

    private static <T extends View> T widgetIn(View view, Class<T> type) {
        if (type.isInstance(view)) return type.cast(view);
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                T found = widgetIn(group.getChildAt(i), type);
                if (found != null) return found;
            }
        }
        return null;
    }

    private void pointer(long down, int action, float x, float y) {
        MotionEvent event = MotionEvent.obtain(down, SystemClock.uptimeMillis(), action, x, y, 0);
        require(getUiAutomation().injectInputEvent(event, true), "Pointer injection succeeded");
        event.recycle();
    }

    private static View windowText(String text) {
        for (View root : WindowInspector.getGlobalWindowViews()) {
            View found = findText(root, text);
            if (found != null) return found;
        }
        return null;
    }

    private static EditText findInput(String hint) {
        for (View root : WindowInspector.getGlobalWindowViews()) {
            EditText found = inputIn(root, hint);
            if (found != null) return found;
        }
        return null;
    }

    private static EditText inputIn(View view, String hint) {
        if (view instanceof EditText && hint.contentEquals(((EditText) view).getHint())) return (EditText) view;
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                EditText found = inputIn(group.getChildAt(i), hint);
                if (found != null) return found;
            }
        }
        return null;
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static View findText(View view, String text) {
        if (view instanceof TextView && text.contentEquals(((TextView) view).getText())) return view;
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                View found = findText(group.getChildAt(i), text);
                if (found != null) return found;
            }
        }
        return null;
    }

    private static View findDescription(View view, String description) {
        if (description.contentEquals(view.getContentDescription() == null ? "" : view.getContentDescription())) return view;
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                View found = findDescription(group.getChildAt(i), description);
                if (found != null) return found;
            }
        }
        return null;
    }
}
