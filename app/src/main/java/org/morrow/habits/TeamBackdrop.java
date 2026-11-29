package org.morrow.habits;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;

final class TeamBackdrop extends Drawable {
    final AppTheme theme;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int alpha = 255;

    TeamBackdrop(AppTheme theme) {
        this.theme = theme;
    }

    @Override public void draw(Canvas canvas) {
        Rect bounds = getBounds();
        paint.setShader(new LinearGradient(bounds.left, bounds.top, bounds.right, bounds.bottom,
                theme.background, theme.backgroundEnd, Shader.TileMode.CLAMP));
        paint.setAlpha(alpha);
        canvas.drawRect(bounds, paint);
        paint.setShader(null);
        canvas.save();
        canvas.clipRect(bounds);
        float width = bounds.width(), height = bounds.height();
        for (int i = 0; i < 3; i++) {
            float x = bounds.right - width * (0.15f - i * 0.055f);
            Path stripe = new Path();
            stripe.moveTo(x, bounds.bottom);
            stripe.lineTo(bounds.right, bounds.bottom - height * (0.18f - i * 0.045f));
            stripe.lineTo(bounds.right, bounds.bottom - height * (0.15f - i * 0.045f));
            stripe.lineTo(x + width * 0.035f, bounds.bottom);
            stripe.close();
            paint.setColor(i == 1 ? theme.stripe : theme.accent);
            paint.setAlpha(alpha);
            canvas.drawPath(stripe, paint);
        }
        canvas.restore();
    }

    @Override public void setAlpha(int alpha) { this.alpha = alpha; invalidateSelf(); }
    @Override public void setColorFilter(ColorFilter filter) { paint.setColorFilter(filter); invalidateSelf(); }
    @Override public int getOpacity() { return alpha == 255 ? PixelFormat.OPAQUE : PixelFormat.TRANSLUCENT; }
}
