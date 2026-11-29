package org.morrow.habits;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.Button;
import android.widget.FrameLayout;

import java.util.function.Consumer;

final class RadialMenu extends FrameLayout {
    private AppTheme theme = AppTheme.DEFAULT;
    private final String[] destinations = {"Today", "Diary", "Insights", "Settings"};
    private final Button[] items = new Button[4];
    private final Button circle;
    private final Consumer<String> navigate;
    private final Consumer<Boolean> expansionChanged;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private boolean expanded;
    private boolean holding;
    private boolean down;
    private float downX;
    private float downY;
    private int highlighted = -1;
    private String current = "Today";
    private final Runnable startHold = this::beginHold;

    private void beginHold() {
        if (!down) return;
        holding = true;
        expand(true);
        circle.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS);
    }

    RadialMenu(Context context, Consumer<String> navigate, Consumer<Boolean> expansionChanged) {
        super(context);
        this.navigate = navigate;
        this.expansionChanged = expansionChanged;
        setWillNotDraw(false);
        setClipChildren(false);
        for (int i = 0; i < items.length; i++) {
            final String destination = destinations[i];
            items[i] = makeButton(destination, 11);
            items[i].setContentDescription("Navigate to " + destination);
            items[i].setOnClickListener(view -> choose(destination));
            items[i].setVisibility(GONE);
            addView(items[i], new LayoutParams(dp(68), dp(68)));
        }
        circle = makeButton("Menu", 12);
        circle.setTextColor(Color.WHITE);
        circle.setBackground(background(theme.menu, 28));
        circle.setContentDescription("Main menu. Hold, drag to a screen, then release. Or tap to expand.");
        circle.setOnClickListener(view -> expand(!expanded));
        circle.setOnTouchListener((view, event) -> gesture(event));
        addView(circle, new LayoutParams(dp(56), dp(56)));
    }

    void setCurrent(String screen) {
        current = screen;
        updateItems();
    }

    void setTheme(AppTheme value) {
        theme = value;
        circle.setBackground(background(theme.menu, 28));
        updateItems();
    }

    boolean isExpanded() { return expanded; }

    void close() {
        handler.removeCallbacks(startHold);
        holding = false;
        down = false;
        expand(false);
    }

    private Button makeButton(String label, int size) {
        Button button = new Button(getContext());
        button.setText(label);
        button.setTextSize(size);
        button.setTextColor(theme.text);
        button.setAllCaps(false);
        button.setPadding(0, 0, 0, 0);
        button.setMinWidth(0);
        button.setMinHeight(0);
        button.setGravity(Gravity.CENTER);
        button.setStateListAnimator(null);
        button.setElevation(dp(3));
        return button;
    }

    private RippleDrawable background(int color, int radius) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(dp(radius));
        shape.setStroke(dp(2), theme.border);
        return new RippleDrawable(ColorStateList.valueOf((theme.text & 0x00FFFFFF) | 0x28000000), shape, null);
    }

    private boolean gesture(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                down = true;
                holding = false;
                downX = event.getX();
                downY = event.getY();
                getParent().requestDisallowInterceptTouchEvent(true);
                handler.postDelayed(startHold, ViewConfiguration.getLongPressTimeout());
                return true;
            case MotionEvent.ACTION_MOVE:
                if (holding) {
                    float x = circle.getLeft() + event.getX();
                    float y = circle.getTop() + event.getY();
                    int next = -1;
                    double nearest = dp(50);
                    for (int i = 0; i < items.length; i++) {
                        double distance = Math.hypot(x - (items[i].getLeft() + items[i].getWidth() / 2f),
                                y - (items[i].getTop() + items[i].getHeight() / 2f));
                        if (distance < nearest) { nearest = distance; next = i; }
                    }
                    if (next != highlighted) {
                        highlighted = next;
                        updateItems();
                        if (next >= 0) circle.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK);
                    }
                } else if (Math.hypot(event.getX() - downX, event.getY() - downY)
                        > ViewConfiguration.get(getContext()).getScaledTouchSlop()) {
                    handler.removeCallbacks(startHold);
                    down = false;
                }
                return true;
            case MotionEvent.ACTION_UP:
                handler.removeCallbacks(startHold);
                boolean wasHolding = holding;
                boolean wasDown = down;
                down = false;
                holding = false;
                getParent().requestDisallowInterceptTouchEvent(false);
                if (wasHolding) {
                    String destination = highlighted < 0 ? null : destinations[highlighted];
                    expand(false);
                    if (destination != null) navigate.accept(destination);
                } else if (wasDown) {
                    circle.performClick();
                }
                return true;
            case MotionEvent.ACTION_CANCEL:
                close();
                getParent().requestDisallowInterceptTouchEvent(false);
                return true;
            default:
                return true;
        }
    }

    private void choose(String destination) {
        expand(false);
        navigate.accept(destination);
    }

    private void expand(boolean open) {
        if (expanded != open) expansionChanged.accept(open);
        expanded = open;
        highlighted = -1;
        for (Button item : items) item.setVisibility(open ? VISIBLE : GONE);
        circle.setText(open ? "Close" : "Menu");
        circle.setContentDescription(open ? "Close main menu" :
                "Main menu. Hold, drag to a screen, then release. Or tap to expand.");
        updateItems();
        requestLayout();
    }

    private void updateItems() {
        for (int i = 0; i < items.length; i++) {
            boolean active = i == highlighted;
            items[i].setBackground(background(active ? theme.accent
                    : destinations[i].equals(current) ? theme.soft : theme.surface, 34));
            items[i].setTextColor(active ? theme.onAccent : theme.text);
            items[i].setSelected(active);
        }
        invalidate();
    }

    @Override protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        int cx = getWidth() - dp(36), cy = getHeight() - dp(36);
        circle.layout(cx - dp(28), cy - dp(28), cx + dp(28), cy + dp(28));
        for (int i = 0; i < items.length; i++) {
            double angle = Math.toRadians(180 + i * 30);
            int x = cx + (int) (dp(150) * Math.cos(angle));
            int y = cy + (int) (dp(150) * Math.sin(angle));
            items[i].layout(x - dp(34), y - dp(34), x + dp(34), y + dp(34));
        }
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (!expanded) return;
        float x = getWidth() - dp(36), y = getHeight() - dp(36);
        paint.setColor(theme.border);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(dp(3));
        canvas.drawArc(x - dp(150), y - dp(150), x + dp(150), y + dp(150), 180, 90, false, paint);
        if (highlighted >= 0) {
            paint.setColor(theme.accent);
            canvas.drawLine(x, y, items[highlighted].getLeft() + dp(34),
                    items[highlighted].getTop() + dp(34), paint);
        }
    }

    @Override protected void onDetachedFromWindow() {
        handler.removeCallbacks(startHold);
        super.onDetachedFromWindow();
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
