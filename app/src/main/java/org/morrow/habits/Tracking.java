package org.morrow.habits;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.TemporalAdjusters;
import java.util.Locale;

final class Tracking {
    private Tracking() {}

    static double positiveAmount(String text) {
        final double amount;
        try {
            amount = Double.parseDouble(text.trim().replace(',', '.'));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Enter a valid number.", e);
        }
        if (!Double.isFinite(amount) || amount <= 0 || amount > 1_000_000) {
            throw new IllegalArgumentException("Enter an amount above 0 and at most 1,000,000.");
        }
        return amount;
    }

    static boolean meetsTarget(double amount, double target) {
        return amount >= target || Math.abs(amount - target) < 0.0000001;
    }

    static String number(double value) {
        return String.format(Locale.US, "%.2f", value).replaceAll("\\.?0+$", "");
    }

    static LocalDate periodStart(LocalDate date, boolean month) {
        return month ? date.withDayOfMonth(1)
                : date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }

    static LocalDate periodEnd(LocalDate date, boolean month, LocalDate today) {
        LocalDate end = month ? date.with(TemporalAdjusters.lastDayOfMonth())
                : periodStart(date, false).plusDays(6);
        return end.isAfter(today) ? today : end;
    }

    static LocalDateTime nextReminder(LocalDateTime now, int hour, int minute) {
        LocalDateTime next = now.toLocalDate().atTime(LocalTime.of(hour, minute));
        return next.isAfter(now) ? next : next.plusDays(1);
    }
}
