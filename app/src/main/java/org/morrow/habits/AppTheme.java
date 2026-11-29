package org.morrow.habits;

import android.content.Context;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

final class AppTheme {
    static final AppTheme BARCELONA = new AppTheme("barcelona", "Barcelona",
            0xFF06112A, 0xFFFFFFFF, 0xFFDAE4FF, 0xFFFFCF24, 0xFF0B1939, 0xFFB60042, 0xFF192C57);
    static final AppTheme UNITED = new AppTheme("manchester-united", "Manchester United",
            0xFFFFFAFA, 0xFF151515, 0xFF555555, 0xFFD00017, 0xFFFFFFFF, 0xFF161616, 0xFFFFE5E5);
    static final AppTheme CSK = new AppTheme("csk", "CSK",
            0xFFFFFEF8, 0xFF071B4B, 0xFF48516A, 0xFFFFD400, 0xFF071B4B, 0xFF0057A7, 0xFFFFF1AB);
    static final AppTheme RCB = new AppTheme("rcb", "RCB",
            0xFF21080D, 0xFFFFFFFF, 0xFFFFE0D8, 0xFFD00017, 0xFFFFFFFF, 0xFFFFD058, 0xFF43161C);
    static final AppTheme DEFAULT = CSK;
    static final List<AppTheme> ALL = Collections.unmodifiableList(Arrays.asList(BARCELONA, UNITED, CSK, RCB));

    final String id;
    final String name;
    final int background;
    final int text;
    final int muted;
    final int accent;
    final int onAccent;
    final int stripe;
    final int soft;
    final int surface;
    final int paper;
    final int border;
    final boolean dark;
    final int backgroundEnd;
    final int tileText;
    final int tileMuted;
    final int ring;
    final int highlight;
    final int menu;

    private AppTheme(String id, String name, int background, int text, int muted,
                     int accent, int onAccent, int stripe, int soft) {
        this.id = id;
        this.name = name;
        this.background = background;
        this.text = text;
        this.muted = muted;
        this.accent = accent;
        this.onAccent = onAccent;
        this.stripe = stripe;
        this.soft = soft;
        dark = id.equals("barcelona") || id.equals("rcb");
        backgroundEnd = id.equals("rcb") ? 0xFF8F0014 : id.equals("barcelona") ? 0xFF65002F : background;
        surface = dark ? blend(background, soft, 0.65) : 0xFFFFFFFF;
        paper = surface;
        border = dark ? 0xFFFFCF54 : accent;
        tileText = dark ? id.equals("rcb") ? 0xFF281312 : 0xFF0B1939 : text;
        tileMuted = dark ? 0xFF654B50 : muted;
        ring = id.equals("rcb") || id.equals("manchester-united") ? 0xFFB70018 : 0xFF004A90;
        highlight = dark ? 0xFFFFCF54 : id.equals("csk") ? text : accent;
        menu = id.equals("csk") ? 0xFF071B4B : id.equals("barcelona") ? 0xFF06112A : 0xFF161616;
    }

    static AppTheme byId(String id) {
        // Retired choices remain valid in existing preferences and version-1 backups.
        if ("morrow".equals(id)) return DEFAULT;
        if ("real-madrid".equals(id)) return UNITED;
        for (AppTheme theme : ALL) if (theme.id.equals(id)) return theme;
        throw new IllegalArgumentException("Unknown appearance theme: " + id);
    }

    static AppTheme load(Context context) {
        return byId(ReminderReceiver.preferences(context).getString("theme", DEFAULT.id));
    }

    static void save(Context context, AppTheme theme) {
        if (!ReminderReceiver.preferences(context).edit().putString("theme", theme.id).commit()) {
            throw new IllegalStateException("Your appearance could not be saved.");
        }
    }

    int style() {
        switch (id) {
            case "barcelona": return R.style.BarcelonaTheme;
            case "manchester-united": return R.style.UnitedTheme;
            case "csk": return R.style.CskTheme;
            case "rcb": return R.style.RcbTheme;
            default: throw new IllegalStateException("Missing Android style for " + id);
        }
    }

    int tileColor(long habitId) {
        int index = (int) Math.floorMod(habitId - 1, 7);
        if (id.equals("rcb")) return index % 2 == 0 ? 0xFFFFF0E5 : 0xFFFFE0D6;
        if (id.equals("barcelona")) return index % 2 == 0 ? 0xFFE5EEFF : 0xFFFFE3EF;
        if (id.equals("csk")) return index % 3 == 0 ? 0xFFE3F3FF : 0xFFFFF2BD;
        return index % 3 == 0 ? 0xFFF0F0F0 : 0xFFFFE4E8;
    }

    static int blend(int first, int second, double weight) {
        int r = (int) Math.round(((first >> 16) & 255) * (1 - weight) + ((second >> 16) & 255) * weight);
        int g = (int) Math.round(((first >> 8) & 255) * (1 - weight) + ((second >> 8) & 255) * weight);
        int b = (int) Math.round((first & 255) * (1 - weight) + (second & 255) * weight);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }
}
