package org.morrow.habits;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.drawable.Drawable;
import java.util.Locale;

final class HabitIcon extends Drawable {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final String kind;

    HabitIcon(String name, int color) {
        kind = name.toLowerCase(Locale.ROOT);
        paint.setColor(color);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.8f);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
    }

    @Override public void draw(Canvas canvas) {
        canvas.save();
        canvas.translate(getBounds().left, getBounds().top);
        canvas.scale(getBounds().width() / 24f, getBounds().height() / 24f);
        Path path = new Path();
        if (kind.contains("water")) {
            path.moveTo(12, 3); path.cubicTo(9, 7, 5, 11, 5, 15);
            path.cubicTo(5, 23, 19, 23, 19, 15); path.cubicTo(19, 11, 15, 7, 12, 3);
            canvas.drawPath(path, paint);
            canvas.drawArc(8, 12, 16, 19, 35, 100, false, paint);
        } else if (kind.contains("vegetable") || kind.contains("food")) {
            path.moveTo(4, 19); path.cubicTo(3, 5, 14, 3, 21, 3);
            path.cubicTo(21, 18, 14, 22, 4, 19);
            canvas.drawPath(path, paint); canvas.drawLine(4, 21, 16, 9, paint);
        } else if (kind.contains("sleep")) {
            path.moveTo(17, 3); path.cubicTo(3, 1, 1, 18, 12, 21);
            path.cubicTo(18, 23, 22, 18, 22, 14); path.cubicTo(12, 17, 8, 7, 17, 3);
            canvas.drawPath(path, paint);
        } else if (kind.contains("exercise")) {
            canvas.drawLine(5, 6, 5, 18, paint); canvas.drawLine(2, 9, 2, 15, paint);
            canvas.drawLine(19, 6, 19, 18, paint); canvas.drawLine(22, 9, 22, 15, paint);
            canvas.drawLine(5, 12, 19, 12, paint);
        } else {
            canvas.drawCircle(12, 12, 9, paint);
            canvas.drawLine(7, 12, 10, 15, paint); canvas.drawLine(10, 15, 17, 8, paint);
        }
        canvas.restore();
    }

    @Override public void setAlpha(int alpha) { paint.setAlpha(alpha); }
    @Override public void setColorFilter(ColorFilter filter) { paint.setColorFilter(filter); }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
