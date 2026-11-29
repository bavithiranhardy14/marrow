package org.morrow.habits;

import org.junit.Test;
import static org.junit.Assert.assertTrue;

public class AppThemeTest {
    @Test public void allPalettesKeepTextReadableAcrossSurfacesAndTiles() {
        for (AppTheme theme : AppTheme.ALL) {
            for (int surface : new int[]{theme.background, theme.surface, theme.paper, theme.soft}) {
                readable(theme.name + " body", theme.text, surface);
                readable(theme.name + " secondary", theme.muted, surface);
            }
            readable(theme.name + " buttons", 0xFFFFFFFF, theme.accent);
            readable(theme.name + " summary", theme.soft, theme.accent);
            for (long id = 1; id <= 7; id++) readable(theme.name + " tile", theme.text, theme.tileColor(id));
        }
    }

    private static void readable(String label, int text, int background) {
        double first = luminance(text), second = luminance(background);
        double ratio = (Math.max(first, second) + 0.05) / (Math.min(first, second) + 0.05);
        assertTrue(label + " contrast " + ratio + " must be at least 4.5:1", ratio >= 4.5);
    }

    private static double luminance(int color) {
        return 0.2126 * channel((color >> 16) & 255) + 0.7152 * channel((color >> 8) & 255)
                + 0.0722 * channel(color & 255);
    }

    private static double channel(int value) {
        double normalized = value / 255.0;
        return normalized <= 0.04045 ? normalized / 12.92 : Math.pow((normalized + 0.055) / 1.055, 2.4);
    }
}
