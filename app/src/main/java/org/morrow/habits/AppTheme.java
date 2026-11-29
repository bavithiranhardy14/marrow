package org.morrow.habits;

import android.content.Context;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

final class AppTheme {
    static final AppTheme ORIGINAL = new AppTheme("morrow", "MORROW",
            0xFFF8F7F1, 0xFF1E3A2D, 0xFF596254, 0xFF1E3A2D, 0xFF8AA658, 0xFFDEECC3);
    static final List<AppTheme> ALL = Collections.unmodifiableList(Arrays.asList(ORIGINAL,
            new AppTheme("barcelona", "Barcelona", 0xFFF3F4FC, 0xFF182647, 0xFF555A6D,
                    0xFF173A82, 0xFFA91F4B, 0xFFF4DCE7),
            new AppTheme("real-madrid", "Real Madrid", 0xFFFAF9FC, 0xFF29243F, 0xFF60576B,
                    0xFF58418E, 0xFFC49A35, 0xFFEDE7FA),
            new AppTheme("csk", "CSK", 0xFFFFFBEA, 0xFF342F1C, 0xFF625839,
                    0xFF235590, 0xFFF4C521, 0xFFFFF0A6),
            new AppTheme("rcb", "RCB", 0xFFFAF3F2, 0xFF301B21, 0xFF65515A,
                    0xFF20232D, 0xFFB21F35, 0xFFF5D8DD)));

    final String id;
    final String name;
    final int background;
    final int text;
    final int muted;
    final int accent;
    final int stripe;
    final int soft;
    final int surface;
    final int paper;
    final int border;

    private AppTheme(String id, String name, int background, int text, int muted,
                     int accent, int stripe, int soft) {
        this.id = id;
        this.name = name;
        this.background = background;
        this.text = text;
        this.muted = muted;
        this.accent = accent;
        this.stripe = stripe;
        this.soft = soft;
        surface = blend(background, 0xFFFFFFFF, 0.75);
        paper = blend(soft, 0xFFFFFFFF, 0.94);
        border = blend(accent, 0xFFFFFFFF, 0.82);
    }

    static AppTheme byId(String id) {
        for (AppTheme theme : ALL) if (theme.id.equals(id)) return theme;
        throw new IllegalArgumentException("Unknown appearance theme: " + id);
    }

    static AppTheme load(Context context) {
        return byId(ReminderReceiver.preferences(context).getString("theme", ORIGINAL.id));
    }

    static void save(Context context, AppTheme theme) {
        if (!ReminderReceiver.preferences(context).edit().putString("theme", theme.id).commit()) {
            throw new IllegalStateException("Your appearance could not be saved.");
        }
    }

    int style() {
        switch (id) {
            case "barcelona": return R.style.BarcelonaTheme;
            case "real-madrid": return R.style.MadridTheme;
            case "csk": return R.style.CskTheme;
            case "rcb": return R.style.RcbTheme;
            case "morrow": return R.style.AppTheme;
            default: throw new IllegalStateException("Missing Android style for " + id);
        }
    }

    int tileColor(long habitId) {
        int index = (int) Math.floorMod(habitId - 1, 7);
        if (this == ORIGINAL) {
            int[] colors = {0xFFDBEFFF, 0xFFE7F2D7, 0xFFFCE5D5, 0xFFEBE2FB,
                    0xFFF9EBC5, 0xFFF7DFE7, 0xFFD9F0E8};
            return colors[index];
        }
        return index % 3 == 0 ? blend(accent, 0xFFFFFFFF, 0.89)
                : index % 3 == 1 ? blend(stripe, 0xFFFFFFFF, 0.87) : blend(soft, 0xFFFFFFFF, 0.3);
    }

    static int blend(int first, int second, double weight) {
        int r = (int) Math.round(((first >> 16) & 255) * (1 - weight) + ((second >> 16) & 255) * weight);
        int g = (int) Math.round(((first >> 8) & 255) * (1 - weight) + ((second >> 8) & 255) * weight);
        int b = (int) Math.round((first & 255) * (1 - weight) + (second & 255) * weight);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }
}
