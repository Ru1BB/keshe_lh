// TabBar.java  通过可中断的位移动画标记当前标签，快速切换时从当前位置继续。
package cn.edu.salarybook;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.GradientDrawable;
import android.util.AttributeSet;
import android.widget.LinearLayout;

public final class TabBar extends LinearLayout {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private ValueAnimator move;
    private float position = -1;

    public TabBar(Context context, AttributeSet attrs) {
        super(context, attrs);
        GradientDrawable shell = new GradientDrawable();
        shell.setCornerRadius(1000);
        shell.setColor(context.getColor(R.color.panel));
        setBackground(shell);
        setWillNotDraw(false);
        paint.setColor(context.getColor(R.color.tint));
    }

    void select(int index, boolean animate) {
        if (move != null) move.cancel();
        if (animate && Motion.enabled() && position >= 0 && index != position) {
            move = ValueAnimator.ofFloat(position, index);
            move.setInterpolator(Motion.EASE);
            move.setDuration(285);
            move.addUpdateListener(a -> {
                position = (float) a.getAnimatedValue();
                invalidate();
            });
            move.start();
        } else {
            position = index;
            invalidate();
        }
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (position < 0 || getChildCount() == 0) return;
        float width = (float) (getWidth() - getPaddingLeft() - getPaddingRight()) / getChildCount();
        float left = getPaddingLeft() + position * width;
        float height = getHeight() - getPaddingTop() - getPaddingBottom();
        canvas.drawRoundRect(left, getPaddingTop(), left + width, getPaddingTop() + height,
                height / 2, height / 2, paint);
    }

    @Override protected void onDetachedFromWindow() {
        if (move != null) move.cancel();
        super.onDetachedFromWindow();
    }
}
