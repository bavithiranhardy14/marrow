package org.morrow.habits;

import org.junit.Test;
import java.time.LocalDate;
import java.time.LocalDateTime;
import static org.junit.Assert.*;

public class TrackingTest {
    @Test public void ageUpdatesOnBirthdayAndRejectsFutureBirthDates() {
        LocalDate birth = LocalDate.of(2000, 11, 29);
        assertEquals(25, Profile.age(birth, LocalDate.of(2026, 11, 28)));
        assertEquals(26, Profile.age(birth, LocalDate.of(2026, 11, 29)));
        assertEquals(24, Profile.age(LocalDate.of(2000, 2, 29), LocalDate.of(2025, 2, 28)));
        assertEquals(25, Profile.age(LocalDate.of(2000, 2, 29), LocalDate.of(2025, 3, 1)));
        assertThrows(IllegalArgumentException.class, () -> Profile.age(birth, birth.minusDays(1)));
    }

    @Test public void profileRequiresNameButNotOptionalDetails() {
        Profile.validate("Sam", "", "");
        assertThrows(IllegalArgumentException.class, () -> Profile.validate("  ", "", ""));
        assertThrows(IllegalArgumentException.class, () -> Profile.validate("x".repeat(81), "", ""));
        assertThrows(IllegalArgumentException.class, () -> Profile.validate("Sam", "x".repeat(501), ""));
        assertThrows(IllegalArgumentException.class,
                () -> Profile.validate("Sam", "", LocalDate.now().plusDays(1).toString()));
    }

    @Test public void incrementalGoalsRemainIncompleteUntilTarget() {
        assertFalse(Tracking.meetsTarget(1, 5));
        assertFalse(Tracking.meetsTarget(4.99, 5));
        assertTrue(Tracking.meetsTarget(5, 5));
        assertTrue(Tracking.meetsTarget(6, 5));
        assertTrue(Tracking.meetsTarget(0.1 + 0.2, 0.3));
    }

    @Test public void amountInputSupportsDecimalsAndRejectsInvalidTotals() {
        assertEquals(1.5, Tracking.positiveAmount(" 1,5 "), 0);
        for (String invalid : new String[]{"", "yes", "0", "-1", "NaN", "Infinity", "1e309", "1000001"}) {
            assertThrows(IllegalArgumentException.class, () -> Tracking.positiveAmount(invalid));
        }
    }

    @Test public void periodsUseMondayAndDoNotCountFutureDays() {
        LocalDate sunday = LocalDate.of(2026, 11, 29);
        assertEquals(LocalDate.of(2026, 11, 23), Tracking.periodStart(sunday, false));
        assertEquals(LocalDate.of(2026, 11, 1), Tracking.periodStart(sunday, true));
        assertEquals(sunday, Tracking.periodEnd(sunday, true, sunday));
        assertEquals(LocalDate.of(2026, 2, 28),
                Tracking.periodEnd(LocalDate.of(2026, 2, 3), true, sunday));
        assertEquals(LocalDate.of(2026, 11, 29),
                Tracking.periodEnd(LocalDate.of(2026, 11, 23), false, sunday));
    }

    @Test public void reminderRollsForwardAtAndAfterSelectedTime() {
        assertEquals(LocalDateTime.of(2026, 12, 1, 21, 0),
                Tracking.nextReminder(LocalDateTime.of(2026, 11, 30, 21, 0), 21, 0));
        assertEquals(LocalDateTime.of(2026, 11, 30, 21, 0),
                Tracking.nextReminder(LocalDateTime.of(2026, 11, 30, 20, 59), 21, 0));
    }
}
