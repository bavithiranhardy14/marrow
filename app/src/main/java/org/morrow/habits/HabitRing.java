package org.morrow.habits;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

final class HabitRing extends View {
    private final Habit habit;
    private final AppTheme theme;
    private final HabitIcon icon;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    HabitRing(Context context, Habit habit, AppTheme theme) {
        super(context);
        this.habit = habit;
        this.theme = theme;
        icon = new HabitIcon(habit.title, theme.text);
        setContentDescription(habit.done ? habit.title + ": goal completed"
                : habit.title + ": " + (habit.type.equals(Habit.QUANTITY)
                ? Tracking.number(habit.amount) + " of " + Tracking.number(habit.target) + " " + habit.unit
                : "not recorded yet"));
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float density = getResources().getDisplayMetrics().density;
        float inset = 3 * density;
        float size = Math.min(getWidth(), getHeight());
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(4 * density);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setColor(AppTheme.blend(theme.text, theme.tileColor(habit.id), 0.86));
        canvas.drawCircle(size / 2, size / 2, size / 2 - inset, paint);
        double fraction = habit.done ? 1 : habit.type.equals(Habit.QUANTITY)
                ? Math.min(1, habit.amount / habit.target) : 0;
        paint.setColor(theme.accent);
        if (fraction > 0) canvas.drawArc(inset, inset, size - inset, size - inset,
                -90, (float) (360 * fraction), false, paint);
        if (habit.done) {
            Path check = new Path();
            check.moveTo(size * 0.32f, size * 0.5f);
            check.lineTo(size * 0.45f, size * 0.63f);
            check.lineTo(size * 0.7f, size * 0.36f);
            canvas.drawPath(check, paint);
        } else {
            int margin = (int) (14 * density);
            icon.setBounds(margin, margin, (int) size - margin, (int) size - margin);
            icon.draw(canvas);
        }
    }
}
