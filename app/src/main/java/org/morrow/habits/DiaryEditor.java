package org.morrow.habits;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.text.InputType;
import android.widget.EditText;

final class DiaryEditor extends EditText {
    private final Paint rule = new Paint(Paint.ANTI_ALIAS_FLAG);

    DiaryEditor(Context context, AppTheme theme) {
        super(context);
        float density = getResources().getDisplayMetrics().density;
        setBackgroundColor(Color.TRANSPARENT);
        setTextColor(theme.text);
        setHintTextColor(theme.muted);
        setTypeface(Typeface.create("serif", Typeface.NORMAL));
        setTextSize(19);
        setLineSpacing(12 * density, 1);
        setGravity(android.view.Gravity.TOP);
        setPadding((int) (20 * density), (int) (14 * density), (int) (14 * density), (int) (20 * density));
        setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        setMinLines(12);
        setHint("Dear diary,\nWhat made today yours?");
        setContentDescription("Daily diary entry");
        rule.setColor(theme.border);
        rule.setStrokeWidth(density);
    }

    @Override protected void onDraw(Canvas canvas) {
        int baseline = getBaseline() + (int) (8 * getResources().getDisplayMetrics().density);
        for (int y = baseline; y < getHeight(); y += getLineHeight()) {
            canvas.drawLine(getPaddingLeft(), y, getWidth() - getPaddingRight(), y, rule);
        }
        super.onDraw(canvas);
    }
}
