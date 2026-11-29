package org.morrow.habits;

import java.time.LocalDate;
import java.time.Period;

final class Profile {
    final String name;
    final String goal;
    final String birthDate;
    final boolean completed;
    final boolean existingUser;

    Profile(String name, String goal, String birthDate, boolean completed, boolean existingUser) {
        this.name = name;
        this.goal = goal;
        this.birthDate = birthDate;
        this.completed = completed;
        this.existingUser = existingUser;
    }

    static int age(LocalDate birthDate, LocalDate today) {
        if (birthDate.isAfter(today)) throw new IllegalArgumentException("Date of birth cannot be in the future.");
        return Period.between(birthDate, today).getYears();
    }

    static void validate(String name, String goal, String birthDate) {
        if (name.trim().isEmpty() || name.trim().length() > 80) {
            throw new IllegalArgumentException("Enter a name of 1 to 80 characters.");
        }
        if (goal.length() > 500) throw new IllegalArgumentException("Use at most 500 characters for your goal.");
        if (!birthDate.isEmpty()) age(LocalDate.parse(birthDate), LocalDate.now());
    }
}
