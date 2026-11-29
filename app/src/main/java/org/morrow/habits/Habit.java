package org.morrow.habits;

final class Habit {
    static final String QUANTITY = "Quantity";
    static final String NOTE = "Food / activity";
    static final String CHECK = "Checkbox";

    final long id;
    final String title;
    final String type;
    final double target;
    final String unit;
    final double amount;
    final String notes;
    final boolean done;

    Habit(long id, String title, String type, double target, String unit,
          double amount, String notes, boolean done) {
        this.id = id;
        this.title = title;
        this.type = type;
        this.target = target;
        this.unit = unit;
        this.amount = amount;
        this.notes = notes;
        this.done = done;
    }
}
