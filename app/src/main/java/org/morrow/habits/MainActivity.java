package org.morrow.habits;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.ClipData;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.InputType;
import android.util.Log;
import android.view.DragEvent;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.CheckBox;
import android.app.Dialog;
import android.graphics.drawable.RippleDrawable;
import android.content.res.ColorStateList;
import android.text.TextWatcher;
import android.text.Editable;
import android.net.Uri;
import android.widget.Toast;
import org.json.JSONObject;
import org.json.JSONException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.ArrayList;

public final class MainActivity extends Activity {
    private static final String REPOSITORY_URL = "https://github.com/bavithiranhardy14/marrow";
    private AppTheme theme = AppTheme.DEFAULT;
    private int BG = theme.background;
    private int INK = theme.text;
    private int MUTED = theme.muted;
    private int GREEN = theme.soft;
    private int PAPER = theme.paper;
    private HabitStore store;
    private LinearLayout root;
    private LinearLayout page;
    private android.widget.FrameLayout chrome;
    private RadialMenu mainMenu;
    private LocalDate selected = LocalDate.now();
    private LocalDate lastToday = LocalDate.now();
    private String tab = "Today";
    private boolean editingProfile;
    private android.window.OnBackInvokedCallback menuBack;
    private EditText profileName;
    private EditText profileGoal;
    private String draftBirthDate;
    private int draftHour = -1;
    private int draftMinute;
    private ArrayList<Long> draftHabits;
    private AppTheme draftProfileTheme;
    private Bundle restoredProfile;
    private DiaryEditor diaryInput;
    private TextView diaryStatus;
    private LocalDate diaryDate;
    private String savedDiary = "";
    private final ExecutorService fileWorker = Executors.newSingleThreadExecutor();
    private JSONObject pendingRestore;
    private final Runnable saveDiaryDraft = () -> saveDiary();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable midnight = new Runnable() {
        @Override public void run() {
            if (!lastToday.equals(LocalDate.now())) {
                if (selected.equals(lastToday)) selected = LocalDate.now();
                lastToday = LocalDate.now();
                if (store.profile().completed && !editingProfile) render();
            }
            handler.postDelayed(this, 30_000);
        }
    };

    @Override public void onCreate(Bundle state) {
        theme = AppTheme.load(this);
        setTheme(theme.style());
        super.onCreate(state);
        if (state != null) {
            selected = LocalDate.parse(state.getString("day", LocalDate.now().toString()));
            tab = state.getString("tab", "Today");
            editingProfile = state.getBoolean("editingProfile");
            restoredProfile = state.getBundle("profileDraft");
        }
        store = new HabitStore(this);
        root = column();
        root.setBackgroundColor(BG);
        root.setPadding(dp(20), 0, dp(20), 0);
        chrome = new android.widget.FrameLayout(this);
        chrome.addView(root, new android.widget.FrameLayout.LayoutParams(-1, -1));
        if (Build.VERSION.SDK_INT >= 33) menuBack = () -> mainMenu.close();
        mainMenu = new RadialMenu(this, screen -> {
            if (saveDiary()) { tab = screen; render(); }
        }, this::menuExpansionChanged);
        android.widget.FrameLayout.LayoutParams menuParams = new android.widget.FrameLayout.LayoutParams(
                dp(240), dp(240), Gravity.BOTTOM | Gravity.RIGHT);
        menuParams.rightMargin = dp(12);
        menuParams.bottomMargin = dp(12);
        chrome.addView(mainMenu, menuParams);
        setContentView(chrome);
        if (Build.VERSION.SDK_INT >= 30) {
            root.setOnApplyWindowInsetsListener((view, insets) -> {
                android.graphics.Insets bars = insets.getInsets(
                        android.view.WindowInsets.Type.systemBars()
                                | android.view.WindowInsets.Type.displayCutout());
                root.setPadding(dp(20) + bars.left, bars.top, dp(20) + bars.right, bars.bottom);
                positionMenu(bars.right, bars.bottom);
                return insets;
            });
        } else {
            root.setOnApplyWindowInsetsListener((view, insets) -> {
                root.setPadding(dp(20) + insets.getSystemWindowInsetLeft(),
                        insets.getSystemWindowInsetTop(), dp(20) + insets.getSystemWindowInsetRight(),
                        insets.getSystemWindowInsetBottom());
                positionMenu(insets.getSystemWindowInsetRight(), insets.getSystemWindowInsetBottom());
                return insets;
            });
        }
        render();
        showReminderPrompt();
    }

    private void showReminderPrompt() {
        if (store.profile().completed && Build.VERSION.SDK_INT >= 33
                && ReminderReceiver.preferences(this).getBoolean("enabled", true)
                && !ReminderReceiver.preferences(this).getBoolean("permissionAsked", false)) {
            new AlertDialog.Builder(this).setTitle("Your daily nudge")
                    .setMessage("MORROW can remind you at your chosen time. Allow notifications on the next screen. "
                            + "Change the time or switch reminders off in Settings.")
                    .setPositiveButton("Continue", (dialog, which) -> requestNotifications())
                    .setNegativeButton("Not now", (dialog, which) ->
                            ReminderReceiver.preferences(this).edit().putBoolean("permissionAsked", true).apply())
                    .show();
        }
    }

    @Override protected void onResume() {
        super.onResume();
        midnight.run();
        if (store != null) {
            if (!lastToday.equals(LocalDate.now())) {
                if (selected.equals(lastToday)) selected = LocalDate.now();
                lastToday = LocalDate.now();
            }
            if (store.profile().completed && !editingProfile) render();
            ReminderReceiver.schedule(this);
        }
    }

    @Override protected void onPause() {
        mainMenu.close();
        saveDiary();
        handler.removeCallbacks(midnight);
        super.onPause();
    }

    @Override protected void onDestroy() {
        handler.removeCallbacks(saveDiaryDraft);
        fileWorker.shutdown();
        if (store != null) store.close();
        super.onDestroy();
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        state.putString("day", selected.toString());
        state.putString("tab", tab);
        state.putBoolean("editingProfile", editingProfile);
        if (profileName != null) {
            Bundle draft = new Bundle();
            draft.putString("name", profileName.getText().toString());
            draft.putString("goal", profileGoal.getText().toString());
            draft.putString("birth", draftBirthDate);
            draft.putInt("hour", draftHour);
            draft.putInt("minute", draftMinute);
            if (draftProfileTheme != null) draft.putString("theme", draftProfileTheme.id);
            if (draftHabits != null) {
                long[] ids = new long[draftHabits.size()];
                for (int i = 0; i < ids.length; i++) ids[i] = draftHabits.get(i);
                draft.putLongArray("habits", ids);
            }
            state.putBundle("profileDraft", draft);
        }
        super.onSaveInstanceState(state);
    }

    private void requestNotifications() {
        ReminderReceiver.preferences(this).edit().putBoolean("permissionAsked", true).apply();
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 10);
        } else {
            startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName()));
        }
    }

    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(requestCode, permissions, results);
        ReminderReceiver.schedule(this);
        render();
        if (!ReminderReceiver.allowed(this)) {
            new AlertDialog.Builder(this).setTitle("Reminder is not available")
                    .setMessage("Notifications are blocked. Your habits still work offline. "
                            + "Enable notifications in Settings when you want a daily reminder.")
                    .setPositiveButton("OK", null).show();
        }
    }

    private void render() {
        if (!saveDiary()) return;
        applyTheme(AppTheme.load(this));
        diaryInput = null;
        diaryStatus = null;
        root.removeAllViews();
        LinearLayout brand = row();
        TextView name = text("morrow.", 26, INK, true);
        android.text.SpannableString wordmark = new android.text.SpannableString("morrow.");
        wordmark.setSpan(new android.text.style.ForegroundColorSpan(theme.accent), 6, 7, 0);
        name.setText(wordmark);
        name.setLetterSpacing(-0.04f);
        brand.addView(name, new LinearLayout.LayoutParams(0, dp(58), 1));
        TextView local = text(theme.name.toUpperCase(Locale.ROOT) + "\nYOUR DAILY SPACE", 9, MUTED, true);
        local.setMaxLines(2);
        local.setEllipsize(android.text.TextUtils.TruncateAt.END);
        local.setGravity(Gravity.CENTER_VERTICAL | Gravity.END);
        brand.addView(local, new LinearLayout.LayoutParams(dp(110), dp(58)));
        root.addView(brand);
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        page = column();
        page.setPadding(0, dp(6), 0, dp(88));
        scroll.addView(page);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        if (!store.profile().completed || editingProfile) {
            mainMenu.close();
            mainMenu.setVisibility(View.GONE);
            profileForm();
            return;
        }
        profileName = null;
        profileGoal = null;
        mainMenu.close();
        mainMenu.setVisibility(View.VISIBLE);
        mainMenu.setCurrent(tab);
        try {
            if (tab.equals("Today")) board();
            else if (tab.equals("Diary")) diary();
            else if (tab.equals("Insights")) insights();
            else settings();
        } catch (android.database.SQLException | IllegalStateException e) {
            error("Your records could not be loaded. No data has been reset.", e);
        }
    }

    private void positionMenu(int right, int bottom) {
        android.widget.FrameLayout.LayoutParams params =
                (android.widget.FrameLayout.LayoutParams) mainMenu.getLayoutParams();
        params.rightMargin = dp(12) + right;
        params.bottomMargin = dp(12) + bottom;
        mainMenu.setLayoutParams(params);
    }

    private void applyTheme(AppTheme value) {
        theme = value;
        setTheme(value.style());
        BG = value.background;
        INK = value.text;
        MUTED = value.muted;
        GREEN = value.soft;
        PAPER = value.paper;
        root.setBackground(new TeamBackdrop(value));
        mainMenu.setTheme(value);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        if (Build.VERSION.SDK_INT >= 30) {
            android.view.WindowInsetsController controller = getWindow().getDecorView().getWindowInsetsController();
            if (controller != null) {
                int light = android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                        | android.view.WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
                controller.setSystemBarsAppearance(value.dark ? 0 : light, light);
            }
        } else {
            int light = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
            View decor = getWindow().getDecorView();
            decor.setSystemUiVisibility(value.dark ? decor.getSystemUiVisibility() & ~light
                    : decor.getSystemUiVisibility() | light);
        }
    }

    private void menuExpansionChanged(boolean expanded) {
        if (Build.VERSION.SDK_INT >= 33) {
            if (expanded) getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                    android.window.OnBackInvokedDispatcher.PRIORITY_OVERLAY, menuBack);
            else getOnBackInvokedDispatcher().unregisterOnBackInvokedCallback(menuBack);
        }
    }

    @android.annotation.SuppressLint("GestureBackNavigation")
    @Override public void onBackPressed() {
        if (mainMenu.isExpanded()) mainMenu.close();
        else super.onBackPressed();
    }

    private void dateNavigation() {
        LinearLayout dates = row();
        dates.setBackground(teamSurface(theme.surface, 16));
        dates.setClipToOutline(true);
        dates.setPadding(dp(1), dp(1), dp(1), dp(1));
        Button previous = button("<", () -> { selected = selected.minusDays(1); render(); });
        previous.setBackground(ripple(theme.surface, 0));
        previous.setContentDescription("Previous day");
        LocalDate earliest = LocalDate.of(1900, 1, 1);
        previous.setEnabled(selected.isAfter(earliest));
        dates.addView(previous, new LinearLayout.LayoutParams(dp(48), dp(48)));
        String label = selected.equals(LocalDate.now()) ? "Today"
                : selected.format(DateTimeFormatter.ofPattern("EEE, d MMM yyyy"));
        Button chooseDate = button(label, () -> {
            DatePickerDialog picker = new DatePickerDialog(this, (view, year, month, day) -> {
                selected = LocalDate.of(year, month + 1, day); render();
            }, selected.getYear(), selected.getMonthValue() - 1, selected.getDayOfMonth());
            picker.getDatePicker().setMinDate(earliest.atStartOfDay(
                    java.time.ZoneId.systemDefault()).toInstant().toEpochMilli());
            picker.getDatePicker().setMaxDate(System.currentTimeMillis());
            picker.show();
        });
        chooseDate.setBackground(ripple(theme.surface, 0));
        chooseDate.setContentDescription("Choose date");
        dates.addView(chooseDate, new LinearLayout.LayoutParams(0, dp(48), 1));
        Button next = button(">", () -> { selected = selected.plusDays(1); render(); });
        next.setBackground(ripple(theme.surface, 0));
        next.setContentDescription("Next day");
        next.setEnabled(selected.isBefore(LocalDate.now()));
        dates.addView(next, new LinearLayout.LayoutParams(dp(48), dp(48)));
        page.addView(dates, spaced());
    }

    private void board() {
        Profile profile = store.profile();
        page.addView(text(selected.format(DateTimeFormatter.ofPattern("EEEE, d MMMM"))
                .toUpperCase(Locale.getDefault()), 10, MUTED, true));
        page.addView(text("Your day, your pace.", 22, INK, true));
        page.addView(text("Hey, " + profile.name + ".", 13, MUTED, false));
        if (!profile.goal.isEmpty()) caption(profile.goal);
        LinearLayout actions = row();
        actions.addView(text("Daily habits", 18, INK, true), new LinearLayout.LayoutParams(0, -2, 1));
        Button add = primary("+ Add habit", () -> editHabit(null));
        add.setContentDescription("Add habit");
        add.setMinimumHeight(dp(48));
        actions.addView(add, new LinearLayout.LayoutParams(dp(120), dp(48)));
        page.addView(actions, spaced());
        dateNavigation();
        List<Habit> habits = store.dayForEntry(selected);
        if (selected.isBefore(LocalDate.now())) {
            caption("Record missed habits for this date. For last night's sleep, choose the day you went to bed.\n"
                    + "Entries before a habit started use its earliest saved goal.");
        }
        int complete = 0;
        for (Habit habit : habits) if (habit.done) complete++;
        LinearLayout summary = panel(theme.surface);
        summary.setPadding(dp(16), dp(12), dp(16), dp(8));
        LinearLayout momentum = row();
        LinearLayout count = column();
        count.addView(text(selected.equals(LocalDate.now()) ? "TODAY'S MOMENTUM" : "THIS DAY'S MOMENTUM",
                10, theme.highlight, true));
        count.addView(text(complete + " / " + habits.size() + " completed", 20, INK, true));
        momentum.addView(count, new LinearLayout.LayoutParams(0, -2, 1));
        TextView percent = text((habits.isEmpty() ? 0 : Math.round(100f * complete / habits.size()))
                + "%", 24, theme.highlight, true);
        momentum.addView(percent);
        summary.addView(momentum);
        progress(summary, complete, habits.size(), theme.highlight);
        page.addView(summary, spaced());

        TextView drop = text("Drop here to check in", 12, theme.onAccent, true);
        drop.setGravity(Gravity.CENTER);
        drop.setMinimumHeight(dp(48));
        drop.setPadding(dp(12), dp(10), dp(12), dp(10));
        drop.setBackground(shape(theme.accent, 18));
        drop.setContentDescription("Habit check-in drop target");
        drop.setOnDragListener((view, event) -> {
            if (!(event.getLocalState() instanceof Habit)) return false;
            switch (event.getAction()) {
                case DragEvent.ACTION_DRAG_STARTED:
                    return true;
                case DragEvent.ACTION_DRAG_ENTERED:
                    drop.setBackground(teamSurface(theme.accent, 18));
                    return true;
                case DragEvent.ACTION_DRAG_EXITED:
                case DragEvent.ACTION_DRAG_ENDED:
                    drop.setBackground(shape(theme.accent, 18));
                    return true;
                case DragEvent.ACTION_DROP:
                    checkIn((Habit) event.getLocalState());
                    return true;
                default:
                    return true;
            }
        });
        LinearLayout.LayoutParams dropParams = spaced();
        dropParams.rightMargin = dp(76);
        dropParams.bottomMargin = dp(16);
        root.addView(drop, dropParams);
        page.addView(text("Daily lineup  /  " + habits.size(), 20, INK, true), spaced());
        page.addView(text((habits.size() - complete) + " left  /  " + complete + " done", 12, MUTED, false));
        boolean singleColumn = getResources().getConfiguration().screenWidthDp < 360
                || getResources().getConfiguration().fontScale > 1.3f;
        int columns = singleColumn ? 1 : 2;
        for (int i = 0; i < habits.size(); i += columns) {
            LinearLayout tiles = row();
            tiles.setGravity(Gravity.TOP);
            for (int j = 0; j < columns; j++) {
                LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, -1, 1);
                if (j == 0 && columns == 2) params.setMarginEnd(dp(12));
                if (i + j < habits.size()) tiles.addView(habitCard(habits.get(i + j)), params);
                else tiles.addView(new View(this), params);
            }
            page.addView(tiles, spaced());
        }
        if (habits.size() == complete && !habits.isEmpty()) caption("All done. Make room for a little rest.");
        if (habits.isEmpty()) caption("A fresh page. Tap Add habit to create your first daily loop.");
    }

    private LinearLayout habitCard(Habit habit) {
        LinearLayout card = panel(theme.tileColor(habit.id));
        card.setBackground(new RippleDrawable(ColorStateList.valueOf(0x22000000),
                teamSurface(theme.tileColor(habit.id), 26), shape(Color.WHITE, 26)));
        card.setPadding(dp(12), dp(12), dp(12), dp(12));
        card.setTag(habit.id);
        LinearLayout heading = row();
        heading.addView(new HabitRing(this, habit, theme), new LinearLayout.LayoutParams(dp(54), dp(54)));
        heading.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1));
        Button more = button("...", () -> habitMenu(habit));
        more.setContentDescription("Options for " + habit.title);
        more.setBackground(ripple(AppTheme.blend(theme.tileColor(habit.id), Color.WHITE, 0.65), 16));
        more.setTextColor(theme.tileText);
        heading.addView(more, new LinearLayout.LayoutParams(dp(48), dp(48)));
        card.addView(heading);
        TextView title = text(habit.title, 16, theme.tileText, true);
        title.setMinLines(2);
        title.setMaxLines(2);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams titleParams = spaced();
        titleParams.topMargin = dp(8);
        card.addView(title, titleParams);
        TextView detail = text(habit.type.equals(Habit.QUANTITY)
                ? Tracking.number(habit.amount) + " / " + Tracking.number(habit.target) + " " + habit.unit
                : habit.done ? "Recorded" : habit.type.equals(Habit.NOTE) ? "Food / activity notes" : "Daily check-in",
                12, theme.tileMuted, false);
        detail.setMaxLines(2);
        detail.setEllipsize(android.text.TextUtils.TruncateAt.END);
        card.addView(detail);
        card.addView(new View(this), new LinearLayout.LayoutParams(1, 0, 1));
        Button log = button(habit.done ? "Done / view"
                : habit.type.equals(Habit.QUANTITY) ? "Add amount"
                : habit.type.equals(Habit.NOTE) ? "Add details" : "Check in", () -> checkIn(habit));
        log.setContentDescription("Log " + habit.title);
        log.setTextColor(habit.done ? theme.onAccent : theme.tileText);
        log.setBackground(ripple(habit.done ? theme.accent
                : AppTheme.blend(theme.tileColor(habit.id), Color.WHITE, 0.65), 14));
        LinearLayout.LayoutParams logParams = new LinearLayout.LayoutParams(-1, dp(48));
        logParams.topMargin = dp(10);
        card.addView(log, logParams);
        card.setOnClickListener(view -> checkIn(habit));
        card.setOnLongClickListener(view -> view.startDragAndDrop(
                ClipData.newPlainText("habit", Long.toString(habit.id)),
                new View.DragShadowBuilder(view), habit, 0));
        return card;
    }

    private void habitMenu(Habit habit) {
        boolean today = selected.equals(LocalDate.now());
        String[] options = today ? new String[]{"View / log", "Reset this day's entry", "Edit habit", "Archive habit"}
                : new String[]{"View / log", "Reset this day's entry"};
        new AlertDialog.Builder(this).setTitle(habit.title).setItems(options, (dialog, which) -> {
            if (which == 0) checkIn(habit);
            else if (which == 1) new AlertDialog.Builder(this).setTitle("Reset " + habit.title + "?")
                    .setMessage("This removes only the amounts and notes for " + selected + ".")
                    .setNegativeButton("Cancel", null)
                    .setPositiveButton("Reset", (d, w) -> mutate(() -> store.reset(habit.id, selected))).show();
            else if (which == 2) editHabit(habit);
            else new AlertDialog.Builder(this).setTitle("Archive " + habit.title + "?")
                    .setMessage("Removes it from today onward. Earlier days and their records stay intact.")
                    .setNegativeButton("Cancel", null)
                    .setPositiveButton("Archive", (d, w) -> mutate(() -> store.archive(habit.id))).show();
        }).show();
    }

    private void checkIn(Habit habit) {
        LocalDate day = selected;
        LinearLayout form = form();
        form.addView(text(habit.title, 24, INK, true));
        form.addView(text(day.format(DateTimeFormatter.ofPattern("EEEE, d MMM"))
                + "  /  " + (day.equals(LocalDate.now()) ? "Today" : "Past entry"), 12, MUTED, false));
        if (!habit.notes.isEmpty()) {
            TextView history = text(habit.notes, 14, INK, false);
            history.setTextIsSelectable(true);
            history.setVisibility(View.GONE);
            Button previous = button("Previous entries", () ->
                    history.setVisibility(history.getVisibility() == View.GONE ? View.VISIBLE : View.GONE));
            form.addView(previous, spaced());
            form.addView(history, spaced());
        }
        EditText amount = input("Amount to add (" + habit.unit + ")",
                InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        amount.setSelectAllOnFocus(true);
        if (habit.type.equals(Habit.QUANTITY)) {
            LinearLayout target = panel(GREEN);
            target.setPadding(dp(16), dp(12), dp(16), dp(8));
            target.addView(text("ALREADY LOGGED", 10, MUTED, true));
            target.addView(text(Tracking.number(habit.amount) + " / "
                    + Tracking.number(habit.target) + " " + habit.unit, 22, INK, true));
            progress(target, habit.amount, habit.target, INK);
            form.addView(target, spaced());
            form.addView(text("QUICK AMOUNTS  /  " + habit.unit, 10, MUTED, true), spaced());
            LinearLayout quick = row();
            double[] amounts = habit.unit.equals("liters") ? new double[]{0.25, 0.5, 1}
                    : habit.unit.equals("hours") ? new double[]{1, 2, 4} : new double[]{5, 15, 30};
            Button[] chips = new Button[amounts.length];
            for (int i = 0; i < amounts.length; i++) {
                double value = amounts[i];
                Button chip = button("+" + Tracking.number(value), () -> amount.setText(Tracking.number(value)));
                chip.setContentDescription("Use " + Tracking.number(value) + " " + habit.unit);
                LinearLayout.LayoutParams chipParams = new LinearLayout.LayoutParams(0, dp(48), 1);
                if (i < amounts.length - 1) chipParams.setMarginEnd(dp(8));
                quick.addView(chip, chipParams);
                chips[i] = chip;
            }
            form.addView(quick, spaced());
            double remaining = habit.target - habit.amount;
            if (!Tracking.meetsTarget(habit.amount, habit.target)) {
                Button rest = button("Use remaining " + Tracking.number(remaining) + " " + habit.unit,
                        () -> amount.setText(Double.toString(remaining)));
                rest.setContentDescription("Use remaining amount");
                LinearLayout.LayoutParams restParams = spaced();
                restParams.topMargin = dp(8);
                form.addView(rest, restParams);
            }
            field(form, "AMOUNT TO ADD  /  " + habit.unit, amount);
            TextView preview = text("Choose a quick amount or enter your own.", 13, MUTED, false);
            preview.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
            form.addView(preview, spaced());
            amount.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
                @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                    double value = 0;
                    try {
                        value = Tracking.positiveAmount(s.toString());
                        if (habit.amount + value > 1_000_000) {
                            throw new IllegalArgumentException("Daily total must not exceed 1,000,000.");
                        }
                        preview.setText("After saving: " + Tracking.number(habit.amount + value) + " / "
                                + Tracking.number(habit.target) + " " + habit.unit
                                + (Tracking.meetsTarget(habit.amount + value, habit.target) ? "  /  Goal reached" : ""));
                    } catch (IllegalArgumentException e) {
                        preview.setText(s.toString().trim().isEmpty()
                                ? "Choose a quick amount or enter your own." : e.getMessage());
                    }
                    for (int i = 0; i < chips.length; i++) {
                        boolean active = Math.abs(value - amounts[i]) < 0.0000001;
                        chips[i].setSelected(active);
                        chips[i].setBackground(ripple(active ? theme.accent : BG, 16));
                        chips[i].setTextColor(active ? theme.onAccent : INK);
                    }
                }
                @Override public void afterTextChanged(Editable editable) {}
            });
        }
        EditText note = input(habit.type.equals(Habit.NOTE) ? "What did you eat or do? (required)"
                : habit.title.equalsIgnoreCase("Exercise") ? "Activity type, e.g. walking (required)"
                : "Notes (optional)", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
                | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        note.setMinLines(2);
        field(form, habit.type.equals(Habit.NOTE) || habit.title.equalsIgnoreCase("Exercise")
                ? "DETAILS  /  REQUIRED" : "NOTES  /  OPTIONAL", note);
        LinearLayout footer = column();
        footer.setPadding(dp(24), dp(8), dp(24), dp(16));
        Dialog dialog = sheet("Daily check-in", form, footer);
        Button save = primary(habit.type.equals(Habit.QUANTITY) ? "Save progress" : "Save entry", () -> {
            String notes = note.getText().toString().trim();
            if ((habit.type.equals(Habit.NOTE) || habit.title.equalsIgnoreCase("Exercise")) && notes.isEmpty()) {
                note.setError("Please record what you consumed or did."); return;
            }
            if (notes.length() > 2000) { note.setError("Please use at most 2,000 characters."); return; }
            double increment = 0;
            if (habit.type.equals(Habit.QUANTITY)) {
                try { increment = Tracking.positiveAmount(amount.getText().toString()); }
                catch (IllegalArgumentException e) { amount.setError(e.getMessage()); return; }
            }
            try {
                store.log(habit, day, increment, notes);
                dialog.dismiss();
                render();
                if (!habit.done && (!habit.type.equals(Habit.QUANTITY)
                        || Tracking.meetsTarget(habit.amount + increment, habit.target))) {
                    root.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY);
                    View tile = root.findViewWithTag(habit.id);
                    if (tile != null) {
                        tile.setAlpha(0.7f);
                        tile.animate().alpha(1).setDuration(220).start();
                    }
                }
                Toast.makeText(this, "Saved for " + day.format(DateTimeFormatter.ofPattern("d MMM")),
                        Toast.LENGTH_SHORT).show();
            } catch (IllegalArgumentException e) {
                amount.setError(e.getMessage());
            } catch (android.database.SQLException | IllegalStateException e) {
                error("This entry could not be saved. Please try again.", e);
            }
        });
        LinearLayout buttons = row();
        LinearLayout.LayoutParams cancelParams = new LinearLayout.LayoutParams(dp(90), dp(54));
        cancelParams.setMarginEnd(dp(10));
        buttons.addView(button("Cancel", dialog::dismiss), cancelParams);
        buttons.addView(save, new LinearLayout.LayoutParams(0, dp(54), 1));
        footer.addView(buttons);
        showSheet(dialog, ViewGroup.LayoutParams.MATCH_PARENT);
    }

    private void editHabit(Habit habit) {
        LinearLayout form = form();
        form.addView(text(habit == null ? "Make space for\na new habit." : "Your habit,\nyour rhythm.", 28, INK, true));
        form.addView(text("A name, a way to track it, a little intention.", 14, MUTED, false), spaced());
        EditText title = input("Habit name", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        if (habit != null) title.setText(habit.title);
        field(form, "HABIT NAME", title);
        String[] types = {Habit.QUANTITY, Habit.NOTE, Habit.CHECK};
        String[] chosenType = {habit == null ? Habit.QUANTITY : habit.type};
        EditText target = input("Daily goal (for Quantity)",
                InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        EditText unit = input("Unit, e.g. liters / minutes", InputType.TYPE_CLASS_TEXT);
        if (habit != null) {
            target.setText(Tracking.number(habit.target));
            unit.setText(habit.unit);
            unit.setEnabled(false);
        }
        form.addView(text("HOW WILL YOU TRACK IT?", 11, MUTED, true), spaced());
        LinearLayout choices = row();
        LinearLayout quantities = column();
        Button[] chips = new Button[types.length];
        String[] labels = {"Amount", "Details", "Done"};
        for (int i = 0; i < types.length; i++) {
            final String value = types[i];
            chips[i] = button(labels[i], () -> {
                chosenType[0] = value;
                for (int j = 0; j < types.length; j++) {
                    chips[j].setBackground(ripple(types[j].equals(value) ? GREEN : BG, 16));
                }
                quantities.setVisibility(value.equals(Habit.QUANTITY) ? View.VISIBLE : View.GONE);
            });
            chips[i].setContentDescription("Track by " + types[i]);
            chips[i].setEnabled(habit == null);
            chips[i].setBackground(ripple(types[i].equals(chosenType[0]) ? GREEN : BG, 16));
            choices.addView(chips[i], new LinearLayout.LayoutParams(0, dp(48), 1));
        }
        form.addView(choices, spaced());
        field(quantities, "DAILY TARGET", target);
        field(quantities, "UNIT", unit);
        quantities.setVisibility(chosenType[0].equals(Habit.QUANTITY) ? View.VISIBLE : View.GONE);
        form.addView(quantities);
        form.addView(text("Changes apply from today. Earlier records stay intact.\n"
                + "Targets are personal choices, not health advice.", 12, MUTED, false), spaced());
        Dialog dialog = sheet(habit == null ? "Create a daily loop" : "Edit daily loop", form);
        form.addView(primary("Save", () -> {
            String name = title.getText().toString().trim();
            String selectedType = chosenType[0];
            String unitText = unit.getText().toString().trim();
            if (name.isEmpty() || name.length() > 80) { title.setError("Use a name of 1 to 80 characters."); return; }
            double goal = 1;
            if (selectedType.equals(Habit.QUANTITY)) {
                try { goal = Tracking.positiveAmount(target.getText().toString()); }
                catch (IllegalArgumentException e) { target.setError(e.getMessage()); return; }
                if (unitText.isEmpty() || unitText.length() > 24) { unit.setError("Use a unit of 1 to 24 characters."); return; }
            } else unitText = "";
            try {
                store.saveHabit(habit, name, selectedType, goal, unitText);
                dialog.dismiss(); render();
            } catch (android.database.SQLException | IllegalStateException e) {
                error("This habit could not be saved. Please try again.", e);
            }
        }), spaced());
        form.addView(button("Cancel", dialog::dismiss), spaced());
        showSheet(dialog);
    }

    private void insights() {
        page.addView(text("See how far\nyou've come.", 32, INK, true));
        caption("Consistency, not perfection.");
        dateNavigation();
        boolean month = getPreferences(MODE_PRIVATE).getBoolean("month", false);
        LinearLayout toggle = row();
        for (String mode : new String[]{"Weekly", "Monthly"}) {
            Button button = button(mode, () -> {
                getPreferences(MODE_PRIVATE).edit().putBoolean("month", mode.equals("Monthly")).apply(); render();
            });
            button.setBackground(shape(month == mode.equals("Monthly") ? GREEN : theme.surface, 16));
            toggle.addView(button, new LinearLayout.LayoutParams(0, dp(48), 1));
        }
        page.addView(toggle, spaced());
        LocalDate start = Tracking.periodStart(selected, month);
        if (start.isBefore(store.firstDay())) start = store.firstDay();
        LocalDate end = Tracking.periodEnd(selected, month, LocalDate.now());
        if (start.isAfter(end)) {
            caption("No habits were tracked during this period. Add past entries on Today to include them.");
            return;
        }
        caption(start.format(DateTimeFormatter.ofPattern("d MMM")) + " - "
                + end.format(DateTimeFormatter.ofPattern("d MMM yyyy")));
        Map<Long, double[]> totals = new LinkedHashMap<>();
        Map<Long, String> names = new LinkedHashMap<>();
        int done = 0, possible = 0;
        LinearLayout daily = column();
        for (LocalDate day = start; !day.isAfter(end); day = day.plusDays(1)) {
            List<Habit> habits = store.day(day);
            int count = 0;
            for (Habit habit : habits) {
                double[] tally = totals.computeIfAbsent(habit.id, key -> new double[2]);
                tally[1]++;
                if (habit.done) { tally[0]++; count++; }
                names.put(habit.id, habit.title);
            }
            done += count;
            possible += habits.size();
            LinearLayout line = panel(theme.surface);
            LocalDate chosen = day;
            line.addView(text(day.format(DateTimeFormatter.ofPattern("EEE, d MMM"))
                    + "    " + count + " / " + habits.size(), 14, INK, true));
            progress(line, count, habits.size(), INK);
            line.setContentDescription("View habits for " + day);
            line.setOnClickListener(view -> { selected = chosen; tab = "Today"; render(); });
            daily.addView(line, spaced());
        }
        LinearLayout score = panel(theme.surface);
        int percent = possible == 0 ? 0 : Math.round(100f * done / possible);
        score.addView(text(percent + "%", 40, theme.highlight, true));
        score.addView(text(done + " of " + possible + " habit-days completed", 15, INK, false));
        page.addView(score, spaced());
        caption("Only days since you started count, through today.\nArchived habits count on their earlier active days.");
        page.addView(text("By habit", 22, INK, true), spaced());
        for (Map.Entry<Long, double[]> entry : totals.entrySet()) {
            double[] tally = entry.getValue();
            LinearLayout card = panel(theme.surface);
            card.addView(text(names.get(entry.getKey()), 18, INK, true));
            card.addView(text((int) tally[0] + " / " + (int) tally[1] + " active days", 14, MUTED, false));
            progress(card, tally[0], tally[1], INK);
            page.addView(card, spaced());
        }
        page.addView(text("Day by day", 22, INK, true), spaced());
        caption("Tap a day to see amounts and food / activity notes.");
        page.addView(daily);
    }

    private void settings() {
        page.addView(text("Your space.", 32, INK, true));
        caption("Personal, portable, always yours.");
        Profile profile = store.profile();
        LinearLayout personal = panel(theme.surface);
        personal.addView(text(profile.name, 22, INK, true));
        if (!profile.goal.isEmpty()) personal.addView(text(profile.goal, 14, MUTED, false));
        if (!profile.birthDate.isEmpty()) personal.addView(text("Age: "
                + Profile.age(LocalDate.parse(profile.birthDate), LocalDate.now()), 14, MUTED, false));
        personal.addView(button("Edit profile", () -> { editingProfile = true; render(); }));
        page.addView(personal, spaced());
        LinearLayout appearance = panel(theme.surface);
        appearance.addView(text("Appearance", 22, INK, true));
        appearance.addView(text(theme.name + "  /  Your colors, your rhythm.", 13, MUTED, false));
        appearance.addView(themeStripes(theme), spaced());
        appearance.addView(button("Choose color style", this::chooseTheme), spaced());
        page.addView(appearance, spaced());
        LinearLayout community = panel(theme.surface);
        community.addView(text("Build MORROW with us.", 22, INK, true));
        community.addView(text(REPOSITORY_URL, 12, MUTED, false), spaced());
        community.addView(primary("View repository / give a star", () -> openGitHub("")), spaced());
        community.addView(button("Report issue / suggest feature", () -> openGitHub("/issues/new")), spaced());
        community.addView(text("Opens GitHub in your browser. A GitHub account is needed to star or post.\n"
                + "Do not share private diary entries or backup files in public issues.", 12, MUTED, false), spaced());
        page.addView(community, spaced());
        LinearLayout transfer = panel(theme.surface);
        transfer.addView(text("Take your story\nwith you.", 25, INK, true));
        transfer.addView(text("One file. Your profile, habits, progress,\ndiary, theme and reminder settings.", 13, MUTED, false), spaced());
        transfer.addView(button("Download backup", () -> new AlertDialog.Builder(this)
                .setTitle("Save your complete backup")
                .setMessage("The JSON file includes your name, date of birth and diary. It is not encrypted. "
                        + "Choose a private location and keep it safe. You control where it is saved.")
                .setNegativeButton("Cancel", null).setPositiveButton("Choose location", (d, w) -> {
                    if (saveDiary()) startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT)
                            .addCategory(Intent.CATEGORY_OPENABLE).setType("application/json")
                            .putExtra(Intent.EXTRA_TITLE, "MORROW-backup-" + LocalDate.now() + ".json"), 40);
                }).show()), spaced());
        transfer.addView(button("Restore backup", this::chooseRestore), spaced());
        page.addView(transfer, spaced());
        SharedPreferences prefs = ReminderReceiver.preferences(this);
        LinearLayout reminder = panel(theme.surface);
        reminder.addView(text("Daily reminder", 22, INK, true));
        Switch enabled = new Switch(this);
        enabled.setText("Remind me to check in");
        enabled.setTextColor(INK);
        enabled.setThumbTintList(ColorStateList.valueOf(theme.accent));
        enabled.setTrackTintList(ColorStateList.valueOf(theme.border));
        enabled.setChecked(prefs.getBoolean("enabled", true));
        enabled.setMinimumHeight(dp(56));
        enabled.setOnCheckedChangeListener((view, checked) -> {
            prefs.edit().putBoolean("enabled", checked).apply();
            ReminderReceiver.schedule(this);
            if (checked && !ReminderReceiver.allowed(this)) requestNotifications();
            render();
        });
        reminder.addView(enabled);
        int hour = prefs.getInt("hour", 21), minute = prefs.getInt("minute", 0);
        reminder.addView(button(String.format(Locale.US, "Reminder time   %02d:%02d", hour, minute), () ->
                new TimePickerDialog(this, (view, h, m) -> {
                    prefs.edit().putInt("hour", h).putInt("minute", m).apply();
                    ReminderReceiver.schedule(this); render();
                }, hour, minute, android.text.format.DateFormat.is24HourFormat(this)).show()));
        reminder.addView(text(!prefs.getBoolean("enabled", true) ? "Reminder is off."
                : ReminderReceiver.allowed(this) ? "Scheduled daily, around your chosen time."
                : "Notifications blocked: reminder cannot be shown.", 14, MUTED, false));
        if (!ReminderReceiver.allowed(this)) reminder.addView(button("Enable notifications", this::requestNotifications));
        reminder.addView(text("Android may delay reminders to save battery. After force-stop, reopen MORROW "
                + "to restore reminders.", 12, MUTED, false), spaced());
        page.addView(reminder, spaced());
        page.addView(text("Your daily loops", 22, INK, true), spaced());
        page.addView(primary("+ Add habit", () -> editHabit(null)), spaced());
        for (Habit habit : store.day(LocalDate.now())) {
            LinearLayout card = panel(theme.surface);
            card.addView(text(habit.title, 18, INK, true));
            card.addView(text(habit.type.equals(Habit.QUANTITY)
                    ? Tracking.number(habit.target) + " " + habit.unit + " / day" : habit.type, 14, MUTED, false));
            card.addView(button("Edit goal / name", () -> editHabit(habit)));
            card.addView(button("Archive habit", () -> new AlertDialog.Builder(this)
                    .setTitle("Archive " + habit.title + "?")
                    .setMessage("Removes it from today onward, keeping earlier history.")
                    .setNegativeButton("Cancel", null)
                    .setPositiveButton("Archive", (d, w) -> mutate(() -> store.archive(habit.id))).show()));
            page.addView(card, spaced());
        }
        LinearLayout privacy = panel(GREEN);
        privacy.addView(text("Private by design.", 22, INK, true));
        privacy.addView(text("No account. No ads. No analytics. No internet permission.\n"
                + "Records stay in this phone's private app storage. Automatic backups are disabled. "
                + "Only a backup you explicitly download leaves the app.\n\n"
                + "Download a backup before uninstalling or changing phones.\n\n"
                + "Starter goals are examples, not health advice. Choose targets appropriate for you.\n\n"
                + "MORROW 1.9  /  Open-source under the MIT license.", 14, INK, false));
        page.addView(privacy, spaced());
    }

    private void openGitHub(String path) {
        String url = REPOSITORY_URL + path;
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (android.content.ActivityNotFoundException e) {
            error("No browser is available to open GitHub. You can use this URL:\n" + url, e);
        }
    }

    private LinearLayout themeStripes(AppTheme palette) {
        LinearLayout stripes = row();
        for (int color : new int[]{palette.accent, palette.stripe, palette.soft}) {
            View stripe = new View(this);
            stripe.setBackground(shape(color, 4));
            stripes.addView(stripe, new LinearLayout.LayoutParams(0, dp(8), 1));
        }
        return stripes;
    }

    private LinearLayout themePreview(AppTheme palette) {
        LinearLayout preview = panel(palette.background);
        preview.setBackground(new TeamBackdrop(palette));
        preview.setContentDescription("Theme preview: " + palette.name);
        preview.addView(themeStripes(palette));
        preview.addView(text(palette.name + " rhythm", 20, palette.text, true), spaced());
        LinearLayout tiles = row();
        for (Habit habit : new Habit[]{
                new Habit(1, "Water", Habit.QUANTITY, 2, "liters", 1, "", false),
                new Habit(4, "Sleep", Habit.QUANTITY, 8, "hours", 8, "", true)}) {
            LinearLayout tile = panel(palette.tileColor(habit.id));
            GradientDrawable tileBackground = shape(palette.tileColor(habit.id), 26);
            tileBackground.setStroke(dp(1), palette.border);
            tile.setBackground(tileBackground);
            tile.setPadding(dp(10), dp(10), dp(10), dp(10));
            tile.addView(new HabitRing(this, habit, palette), new LinearLayout.LayoutParams(dp(48), dp(48)));
            tile.addView(text(habit.title, 14, palette.tileText, true));
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, -1, 1);
            if (habit.id == 1) params.setMarginEnd(dp(10));
            tiles.addView(tile, params);
        }
        preview.addView(tiles, spaced());
        return preview;
    }

    private void chooseTheme() {
        chooseTheme(theme, palette -> {
            AppTheme.save(this, palette);
            render();
        });
    }

    private void chooseTheme(AppTheme initial, java.util.function.Consumer<AppTheme> onApply) {
        AppTheme[] draft = {initial};
        LinearLayout form = form();
        form.addView(text("Wear your colors.", 26, INK, true));
        form.addView(text("Team-inspired palettes. No official logos or affiliation.", 12, MUTED, false));
        LinearLayout preview = column();
        preview.addView(themePreview(draft[0]));
        form.addView(preview, spaced());
        Button[] options = new Button[AppTheme.ALL.size()];
        for (int i = 0; i < options.length; i++) {
            AppTheme palette = AppTheme.ALL.get(i);
            Button option = button(palette.name, () -> {
                draft[0] = palette;
                preview.removeAllViews();
                preview.addView(themePreview(palette));
                for (int j = 0; j < options.length; j++) {
                    boolean active = AppTheme.ALL.get(j) == palette;
                    options[j].setSelected(active);
                    options[j].setText(AppTheme.ALL.get(j).name + (active ? "  /  Selected" : ""));
                }
            });
            option.setContentDescription("Preview " + palette.name + " theme");
            option.setBackground(ripple(palette.soft, 16));
            option.setTextColor(palette.text);
            option.setSelected(palette == initial);
            option.setText(palette.name + (palette == initial ? "  /  Selected" : ""));
            options[i] = option;
            form.addView(option, spaced());
        }
        LinearLayout footer = column();
        footer.setPadding(dp(24), dp(8), dp(24), dp(16));
        Dialog dialog = sheet("Appearance", form, footer);
        LinearLayout actions = row();
        LinearLayout.LayoutParams cancelParams = new LinearLayout.LayoutParams(dp(90), dp(54));
        cancelParams.setMarginEnd(dp(10));
        actions.addView(button("Cancel", dialog::dismiss), cancelParams);
        actions.addView(primary("Apply theme", () -> {
            try {
                onApply.accept(draft[0]);
                dialog.dismiss();
            } catch (IllegalStateException e) {
                error("Your theme could not be saved. Please try again.", e);
            }
        }), new LinearLayout.LayoutParams(0, dp(54), 1));
        footer.addView(actions);
        showSheet(dialog, ViewGroup.LayoutParams.MATCH_PARENT);
    }

    private void profileForm() {
        Profile profile = store.profile();
        boolean initial = !profile.completed;
        page.addView(text(initial ? "Welcome to\nyour MORROW." : "Your local\nprofile.", 32, INK, true));
        caption("No account. These details stay only on this phone.\nOnly your name is required.");
        profileName = input("Your name (required)", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        profileGoal = input("Personal goal (optional)", InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        profileName.setText(restoredProfile == null ? profile.name : restoredProfile.getString("name"));
        profileGoal.setText(restoredProfile == null ? profile.goal : restoredProfile.getString("goal"));
        draftBirthDate = restoredProfile == null ? profile.birthDate : restoredProfile.getString("birth", "");
        SharedPreferences reminder = ReminderReceiver.preferences(this);
        draftHour = restoredProfile == null ? reminder.getInt("hour", 21) : restoredProfile.getInt("hour", 21);
        draftMinute = restoredProfile == null ? reminder.getInt("minute", 0) : restoredProfile.getInt("minute", 0);
        draftProfileTheme = initial ? restoredProfile == null ? theme
                : AppTheme.byId(restoredProfile.getString("theme", theme.id)) : null;
        field(page, "WHAT SHOULD WE CALL YOU?", profileName);
        field(page, "YOUR INTENTION", profileGoal);
        TextView age = text("", 14, MUTED, false);
        Button birth = button("", () -> {
            LocalDate date = draftBirthDate.isEmpty() ? LocalDate.now().minusYears(25)
                    : LocalDate.parse(draftBirthDate);
            DatePickerDialog picker = new DatePickerDialog(this, (view, year, month, day) -> {
                draftBirthDate = LocalDate.of(year, month + 1, day).toString();
                updateBirthLabel(age);
            }, date.getYear(), date.getMonthValue() - 1, date.getDayOfMonth());
            picker.getDatePicker().setMaxDate(System.currentTimeMillis());
            picker.show();
        });
        birth.setText("Choose date of birth (optional)");
        page.addView(birth, spaced());
        page.addView(age, spaced());
        updateBirthLabel(age);
        page.addView(button("Clear date of birth", () -> { draftBirthDate = ""; updateBirthLabel(age); }));
        Button time = button("", () -> {});
        time.setText(String.format(Locale.US, "Reminder time   %02d:%02d", draftHour, draftMinute));
        time.setOnClickListener(view -> new TimePickerDialog(this, (picker, hour, minute) -> {
            draftHour = hour;
            draftMinute = minute;
            time.setText(String.format(Locale.US, "Reminder time   %02d:%02d", hour, minute));
        }, draftHour, draftMinute, android.text.format.DateFormat.is24HourFormat(this)).show());
        page.addView(time, spaced());
        caption("Default: 9 PM. Reminders can be disabled in Settings.");
        if (initial) {
            LinearLayout appearance = panel(theme.surface);
            appearance.addView(text("Your color style", 20, INK, true));
            appearance.addView(text("Choose your team colors. Change them later in Settings.", 12, MUTED, false));
            LinearLayout preview = column();
            preview.addView(themePreview(draftProfileTheme));
            appearance.addView(preview, spaced());
            appearance.addView(button("Choose color style", () -> chooseTheme(draftProfileTheme, palette -> {
                draftProfileTheme = palette;
                preview.removeAllViews();
                preview.addView(themePreview(palette));
            })), spaced());
            page.addView(appearance, spaced());
        }
        draftHabits = null;
        if (initial && !profile.existingUser) {
            page.addView(text("Choose your starter habits", 20, INK, true), spaced());
            caption("Select any, or start empty and create your own in Settings.");
            draftHabits = new ArrayList<>();
            long[] restoredIds = restoredProfile == null ? null : restoredProfile.getLongArray("habits");
            for (Habit habit : store.day(LocalDate.now())) {
                boolean checked = restoredIds == null;
                if (restoredIds != null) for (long id : restoredIds) if (id == habit.id) checked = true;
                CheckBox choice = new CheckBox(this);
                choice.setText(habit.title);
                choice.setTextColor(INK);
                choice.setButtonTintList(ColorStateList.valueOf(theme.accent));
                choice.setMinimumHeight(dp(48));
                choice.setChecked(checked);
                if (checked) draftHabits.add(habit.id);
                choice.setOnCheckedChangeListener((view, chosen) -> {
                    if (chosen) draftHabits.add(habit.id); else draftHabits.remove(Long.valueOf(habit.id));
                });
                page.addView(choice);
            }
        } else if (initial) {
            caption("Your existing habits and records will stay unchanged.");
        }
        restoredProfile = null;
        Button save = button(initial ? "Start my MORROW" : "Save profile", () -> {
            String name = profileName.getText().toString().trim();
            String goal = profileGoal.getText().toString().trim();
            if (name.isEmpty() || name.length() > 80) {
                profileName.setError("Enter a name of 1 to 80 characters."); return;
            }
            if (goal.length() > 500) { profileGoal.setError("Use at most 500 characters."); return; }
            try {
                SharedPreferences.Editor preferences = reminder.edit()
                        .putInt("hour", draftHour).putInt("minute", draftMinute);
                if (initial) preferences.putString("theme", draftProfileTheme.id);
                if (!preferences.commit()) {
                    throw new IllegalStateException("Profile settings could not be saved.");
                }
                store.saveProfile(name, goal, draftBirthDate, draftHabits);
                editingProfile = false;
                ReminderReceiver.schedule(this);
                render();
                showReminderPrompt();
            } catch (android.database.SQLException | IllegalStateException | IllegalArgumentException e) {
                error("Your profile could not be saved. Please try again.", e);
            }
        });
        save.setBackground(shape(GREEN, 16));
        page.addView(save, spaced());
        if (!initial) page.addView(button("Cancel", () -> { editingProfile = false; render(); }), spaced());
        else page.addView(button("Already have a backup? Restore", this::chooseRestore), spaced());
    }

    private void diary() {
        caption("A MOMENT FOR YOU");
        page.addView(text("Your daily pages.", 30, INK, true));
        caption("The everyday is worth keeping.");
        dateNavigation();
        diaryDate = selected;
        savedDiary = store.diary(diaryDate);
        LinearLayout paper = panel(PAPER);
        TextView date = text(diaryDate.format(DateTimeFormatter.ofPattern("d MMMM yyyy")), 24, INK, true);
        date.setTypeface(Typeface.create("serif", Typeface.ITALIC));
        paper.addView(date);
        paper.addView(text("MY DAILY PAGES", 10, MUTED, true), spaced());
        diaryInput = new DiaryEditor(this, theme);
        diaryInput.setText(savedDiary);
        paper.addView(diaryInput, spaced());
        diaryStatus = text(savedDiary.isEmpty() ? "A fresh page. Start anywhere." : "Saved on this phone.", 12, MUTED, false);
        paper.addView(diaryStatus, spaced());
        diaryInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                diaryStatus.setText("Saving your words...");
                handler.removeCallbacks(saveDiaryDraft);
                handler.postDelayed(saveDiaryDraft, 700);
            }
            @Override public void afterTextChanged(Editable s) {}
        });
        paper.addView(primary("Save diary", () -> {
            if (saveDiary()) diaryStatus.setText("Saved on this phone.");
        }), spaced());
        page.addView(paper, spaced());
        caption("Your words autosave here, on this phone.");
        List<LocalDate> days = store.diaryDays();
        if (!days.isEmpty()) page.addView(text("Earlier pages", 22, INK, true), spaced());
        for (LocalDate day : days) {
            if (day.equals(diaryDate)) continue;
            page.addView(button(day.format(DateTimeFormatter.ofPattern("EEE, d MMM yyyy")), () -> {
                if (saveDiary()) { selected = day; render(); }
            }), spaced());
        }
    }

    private boolean saveDiary() {
        handler.removeCallbacks(saveDiaryDraft);
        if (diaryInput == null) return true;
        String body = diaryInput.getText().toString();
        if (body.equals(savedDiary)) return true;
        try {
            store.saveDiary(diaryDate, body);
            savedDiary = body;
            diaryStatus.setText("Saved on this phone.");
            return true;
        } catch (android.database.SQLException | IllegalArgumentException | IllegalStateException e) {
            diaryStatus.setText("Not saved. " + e.getMessage());
            error("Your diary could not be saved. Keep this page open and try again.", e);
            return false;
        }
    }

    private void chooseRestore() {
        if (saveDiary()) startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE).setType("*/*")
                .putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"application/json", "text/plain", "application/octet-stream"}), 41);
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if ((requestCode != 40 && requestCode != 41) || resultCode != RESULT_OK) return;
        if (data == null || data.getData() == null) {
            error("The file picker did not return a file. Please try again.", new IOException("Missing document URI."));
            return;
        }
        Uri uri = data.getData();
        Dialog busy = busyDialog(requestCode == 40 ? "Saving your backup" : "Checking your backup");
        fileWorker.execute(() -> {
            try {
                if (requestCode == 40) {
                    byte[] bytes;
                    try (HabitStore database = new HabitStore(this)) {
                        bytes = Backup.exportData(database, this).toString(2).getBytes(StandardCharsets.UTF_8);
                    }
                    if (bytes.length > Backup.MAX_BYTES) throw new IOException("Backup exceeds the 32 MB transfer limit.");
                    try (OutputStream out = getContentResolver().openOutputStream(uri, "wt")) {
                        if (out == null) throw new IOException("The selected destination cannot be written.");
                        out.write(bytes);
                        out.flush();
                    }
                    runOnUiThread(() -> {
                        busy.dismiss();
                        Toast.makeText(getApplicationContext(), "Complete backup saved.", Toast.LENGTH_LONG).show();
                    });
                } else {
                    JSONObject backup;
                    try (InputStream input = getContentResolver().openInputStream(uri)) {
                        if (input == null) throw new IOException("The selected backup cannot be read.");
                        backup = Backup.parse(Backup.read(input));
                    }
                    runOnUiThread(() -> {
                        busy.dismiss();
                        if (!isDestroyed()) confirmRestore(backup);
                    });
                }
            } catch (IOException | JSONException | android.database.SQLException | IllegalStateException | SecurityException e) {
                Log.e("MORROW", "Backup operation failed", e);
                runOnUiThread(() -> {
                    busy.dismiss();
                    if (!isDestroyed()) error("Backup could not be "
                            + (requestCode == 40 ? "saved" : "read") + ": " + e.getMessage(), e);
                    else Toast.makeText(getApplicationContext(), "Backup failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
                });
            }
        });
    }

    private void confirmRestore(JSONObject backup) {
        pendingRestore = backup;
        new AlertDialog.Builder(this).setTitle("Replace this phone's data?")
                .setMessage("This restores your profile, all habits and progress, diary, theme and reminder settings. "
                        + "Current local data will be replaced, not merged. Download a backup first if you want to keep it.")
                .setNegativeButton("Cancel", (dialog, which) -> pendingRestore = null)
                .setPositiveButton("Replace and restore", (dialog, which) -> restoreBackup())
                .setOnCancelListener(dialog -> pendingRestore = null).show();
    }

    private void restoreBackup() {
        if (pendingRestore == null) return;
        JSONObject backup = pendingRestore;
        pendingRestore = null;
        Dialog busy = busyDialog("Restoring your space");
        fileWorker.execute(() -> {
            try {
                try (HabitStore database = new HabitStore(this)) {
                    Backup.restore(database, this, backup);
                }
                runOnUiThread(() -> {
                    busy.dismiss();
                    if (!isDestroyed()) {
                        editingProfile = false;
                        selected = LocalDate.now();
                        tab = "Today";
                        render();
                        showReminderPrompt();
                        try {
                            ReminderReceiver.schedule(this);
                        } catch (android.database.SQLException | IllegalStateException | SecurityException e) {
                            error("Your data is restored, but the reminder could not be scheduled. "
                                    + "Check reminder settings.", e);
                        }
                    }
                    Toast.makeText(getApplicationContext(), "Your complete backup is restored.", Toast.LENGTH_LONG).show();
                });
            } catch (JSONException | android.database.SQLException | IllegalStateException e) {
                Log.e("MORROW", "Restore failed", e);
                runOnUiThread(() -> {
                    busy.dismiss();
                    if (!isDestroyed()) error("Restore failed. Local records were not replaced: " + e.getMessage(), e);
                    else Toast.makeText(getApplicationContext(), "Restore failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
                });
            }
        });
    }

    private void updateBirthLabel(TextView label) {
        label.setText(draftBirthDate.isEmpty() ? "Date of birth not set."
                : LocalDate.parse(draftBirthDate).format(DateTimeFormatter.ofPattern("d MMM yyyy"))
                + "  /  Age: " + Profile.age(LocalDate.parse(draftBirthDate), LocalDate.now()));
    }

    private void mutate(Runnable action) {
        try {
            action.run(); render();
        } catch (android.database.SQLException | IllegalStateException e) {
            error("The change could not be saved. Please try again.", e);
        }
    }

    private void error(String message, Exception exception) {
        Log.e("MORROW", message, exception);
        new AlertDialog.Builder(this).setTitle("Something needs attention").setMessage(message)
                .setPositiveButton("OK", null).show();
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private LinearLayout column() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }

    private LinearLayout row() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.HORIZONTAL);
        layout.setGravity(Gravity.CENTER_VERTICAL);
        return layout;
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setGravity(Gravity.CENTER_VERTICAL);
        view.setFontFeatureSettings("kern");
        if (bold) view.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        return view;
    }

    private void caption(String value) {
        page.addView(text(value, 14, MUTED, false), spaced());
    }

    private Button button(String label, Runnable click) {
        Button button = new Button(this);
        button.setText(label);
        button.setTextSize(14);
        button.setTextColor(INK);
        button.setAllCaps(false);
        button.setMinimumHeight(dp(48));
        button.setMinWidth(0);
        button.setPadding(dp(10), 0, dp(10), 0);
        button.setBackground(ripple(BG, 16));
        button.setStateListAnimator(null);
        button.setElevation(0);
        button.setOnClickListener(view -> click.run());
        return button;
    }

    private GradientDrawable shape(int color, int radius) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(radius));
        return drawable;
    }

    private RippleDrawable ripple(int color, int radius) {
        return new RippleDrawable(ColorStateList.valueOf((theme.text & 0x00FFFFFF) | 0x20000000),
                shape(color, radius), shape(Color.WHITE, radius));
    }

    private Button primary(String label, Runnable click) {
        Button button = button(label, click);
        button.setBackground(ripple(theme.accent, 20));
        button.setTextColor(theme.onAccent);
        button.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        button.setMinimumHeight(dp(54));
        return button;
    }

    private void field(LinearLayout parent, String label, EditText input) {
        TextView heading = text(label, 10, MUTED, true);
        heading.setLetterSpacing(0.1f);
        parent.addView(heading, spaced());
        LinearLayout.LayoutParams params = spaced();
        params.topMargin = dp(6);
        parent.addView(input, params);
    }

    private Dialog sheet(String title, LinearLayout form) {
        return sheet(title, form, null);
    }

    private Dialog sheet(String title, LinearLayout form, LinearLayout footer) {
        Dialog dialog = footer == null ? new Dialog(this)
                : new Dialog(this, theme.dark ? android.R.style.Theme_Material_NoActionBar
                : android.R.style.Theme_Material_Light_NoActionBar);
        LinearLayout container = column();
        container.setBackground(shape(PAPER, 30));
        container.setClipToOutline(true);
        TextView handle = text("____", 16, MUTED, true);
        handle.setGravity(Gravity.CENTER);
        container.addView(handle, new LinearLayout.LayoutParams(-1, dp(28)));
        TextView heading = text(title, 12, MUTED, true);
        heading.setPadding(dp(24), 0, dp(24), dp(8));
        container.addView(heading);
        container.addView(scrollForm(form), new LinearLayout.LayoutParams(-1, 0, 1));
        if (footer == null) {
            dialog.setContentView(container);
        } else {
            container.addView(footer);
            LinearLayout overlay = column();
            View outside = new View(this);
            outside.setOnClickListener(view -> dialog.dismiss());
            overlay.addView(outside, new LinearLayout.LayoutParams(-1, 0, 15));
            overlay.addView(container, new LinearLayout.LayoutParams(-1, 0, 85));
            if (Build.VERSION.SDK_INT >= 30) {
                overlay.setOnApplyWindowInsetsListener((view, insets) -> {
                    android.graphics.Insets safe = insets.getInsets(android.view.WindowInsets.Type.systemBars()
                            | android.view.WindowInsets.Type.displayCutout() | android.view.WindowInsets.Type.ime());
                    view.setPadding(safe.left, safe.top, safe.right, safe.bottom);
                    return insets;
                });
            } else {
                overlay.setFitsSystemWindows(true);
            }
            dialog.setContentView(overlay);
        }
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
            dialog.getWindow().setGravity(Gravity.BOTTOM);
            dialog.getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            dialog.getWindow().setDimAmount(0.4f);
            dialog.getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
            if (footer != null && Build.VERSION.SDK_INT >= 30) {
                dialog.getWindow().setDecorFitsSystemWindows(false);
            }
        }
        return dialog;
    }

    private void showSheet(Dialog dialog) {
        showSheet(dialog, (int) (getResources().getDisplayMetrics().heightPixels * 0.85f));
    }

    private void showSheet(Dialog dialog, int height) {
        dialog.show();
        if (dialog.getWindow() != null) dialog.getWindow().setLayout(-1, height);
    }

    private Dialog busyDialog(String title) {
        Dialog dialog = new Dialog(this);
        LinearLayout card = panel(PAPER);
        card.addView(text(title, 20, INK, true));
        card.addView(text("Keeping every little detail together.", 13, MUTED, false), spaced());
        ProgressBar spinner = new ProgressBar(this);
        spinner.setIndeterminateTintList(ColorStateList.valueOf(INK));
        card.addView(spinner, new LinearLayout.LayoutParams(-1, dp(48)));
        dialog.setContentView(card);
        dialog.setCancelable(false);
        dialog.show();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
            dialog.getWindow().setLayout((int) (getResources().getDisplayMetrics().widthPixels * 0.9f), -2);
        }
        return dialog;
    }

    private LinearLayout panel(int color) {
        LinearLayout layout = column();
        layout.setPadding(dp(20), dp(20), dp(20), dp(20));
        layout.setBackground(teamSurface(color, 26));
        return layout;
    }

    private GradientDrawable teamSurface(int color, int radius) {
        GradientDrawable background = shape(color, radius);
        background.setStroke(dp(1), theme.border);
        return background;
    }

    private LinearLayout.LayoutParams spaced() {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.topMargin = dp(14);
        return params;
    }

    private void progress(LinearLayout parent, double value, double target, int color) {
        ProgressBar bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(1000);
        bar.setProgress(target <= 0 ? 0 : (int) Math.min(1000, Math.round(1000 * value / target)));
        bar.setProgressTintList(android.content.res.ColorStateList.valueOf(color));
        bar.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(theme.border));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, dp(6));
        params.topMargin = dp(10);
        params.bottomMargin = dp(10);
        parent.addView(bar, params);
    }

    private LinearLayout form() {
        LinearLayout form = column();
        form.setPadding(dp(24), dp(8), dp(24), dp(24));
        return form;
    }

    private ScrollView scrollForm(LinearLayout form) {
        ScrollView scroll = new ScrollView(this);
        scroll.addView(form);
        return scroll;
    }

    private EditText input(String hint, int inputType) {
        EditText input = new EditText(this);
        input.setHint(hint);
        input.setTextColor(INK);
        input.setTextSize(16);
        input.setInputType(inputType);
        input.setMinimumHeight(dp(58));
        input.setPadding(dp(18), dp(16), dp(18), dp(16));
        input.setHintTextColor(MUTED);
        input.setHighlightColor(theme.soft);
        input.setBackgroundTintList(null);
        android.graphics.drawable.StateListDrawable background = new android.graphics.drawable.StateListDrawable();
        GradientDrawable focused = shape(theme.surface, 16);
        focused.setStroke(dp(2), theme.accent);
        background.addState(new int[]{android.R.attr.state_focused}, focused);
        GradientDrawable idle = shape(AppTheme.blend(theme.soft, theme.surface, 0.65), 16);
        idle.setStroke(dp(1), theme.border);
        background.addState(new int[]{}, idle);
        input.setBackground(background);
        input.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        return input;
    }
}
