// Trend.java  按月份间距绘制薪资趋势。点选或横向拖动时联动金额与明细。
package cn.edu.salarybook;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.*;
import android.view.MotionEvent;
import android.view.View;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.function.IntConsumer;
import cn.edu.salarybook.PayrollDb.Pay;

final class Trend extends View {
    private final List<Pay> items;
    private final IntConsumer select;
    private final Path line = new Path(), fill = new Path();
    private final Paint pen = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float[] x, y;
    private final float dp;
    private LinearGradient gradient;
    private float shown = 1, focusX, focusY;
    private int current;
    private ValueAnimator reveal, focus;

    public Trend(Context context) {
        this(context, java.util.Collections.emptyList(), index -> {});
    }

    Trend(Context context, List<Pay> items, IntConsumer onSelect) {
        super(context);
        this.items = items;
        select = onSelect;
        x = new float[items.size()];
        y = new float[items.size()];
        dp = getResources().getDisplayMetrics().density;
        setContentDescription("近 " + items.size() + " 个有记录月份的薪资趋势，可从下方明细选取月份");
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (reveal != null || !Motion.enabled()) {
            shown = 1;
            return;
        }
        shown = 0;
        reveal = ValueAnimator.ofFloat(0f, 1f);
        reveal.setInterpolator(Motion.EASE);
        reveal.setDuration(550);
        reveal.addUpdateListener(a -> {
            shown = (float) a.getAnimatedValue();
            invalidate();
        });
        reveal.start();
    }

    @Override protected void onDetachedFromWindow() {
        if (reveal != null) reveal.cancel();
        if (focus != null) focus.cancel();
        if (items.size() >= 2) {
            focusX = x[current];
            focusY = y[current];
        }
        super.onDetachedFromWindow();
    }

    @Override protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight) {
        int n = items.size();
        if (n < 2) return;
        float w = width - 18 * dp, h = height - 19 * dp;
        long min = Long.MAX_VALUE, max = 0;
        for (Pay pay : items) {
            min = Math.min(min, pay.cents());
            max = Math.max(max, pay.cents());
        }
        Pay first = items.get(n - 1);
        long span = ChronoUnit.MONTHS.between(first.month(), items.get(0).month());
        line.reset();
        for (int i = n - 1; i >= 0; i--) {
            Pay p = items.get(i);
            x[i] = 9 * dp + w * ChronoUnit.MONTHS.between(first.month(), p.month()) / span;
            y[i] = 9 * dp + (max == min ? h / 2 : h * (max - p.cents()) / (max - min));
            if (i == n - 1) line.moveTo(x[i], y[i]);
            else {
                float mid = (x[i] + x[i + 1]) / 2f;
                line.cubicTo(mid, y[i + 1], mid, y[i], x[i], y[i]);
            }
        }
        fill.set(line);
        fill.lineTo(x[0], height);
        fill.lineTo(x[n - 1], height);
        fill.close();
        gradient = new LinearGradient(0, 0, 0, height, 0x8d71eaff, 0x0071eaff, Shader.TileMode.CLAMP);
        focusX = x[current];
        focusY = y[current];
    }

    void highlight(int index) {
        if (index == current) return;
        current = index;
        if (focus != null) focus.cancel();
        float startX = focusX, startY = focusY;
        if (!Motion.enabled()) {
            focusX = x[index];
            focusY = y[index];
            invalidate();
            return;
        }
        focus = ValueAnimator.ofFloat(0f, 1f);
        focus.setInterpolator(Motion.EASE);
        focus.setDuration(165);
        focus.addUpdateListener(a -> {
            float t = (float) a.getAnimatedValue();
            focusX = startX + t * (x[index] - startX);
            focusY = startY + t * (y[index] - startY);
            invalidate();
        });
        focus.start();
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
            case MotionEvent.ACTION_MOVE:
            case MotionEvent.ACTION_UP:
                int best = 0;
                for (int i=1; i<x.length; i++)
                    if (Math.abs(event.getX()-x[i]) < Math.abs(event.getX()-x[best])) best = i;
                if (best != current) { highlight(best); select.accept(best); }
                if (event.getActionMasked() == MotionEvent.ACTION_UP) performClick();
                return true;
            default: return super.onTouchEvent(event);
        }
    }

    @Override public boolean performClick() {
        super.performClick();
        return true;
    }

    @Override protected void onDraw(Canvas canvas) {
        if (items.size() < 2) return;
        canvas.save();
        canvas.clipRect(0, 0, getWidth() * shown, getHeight());
        pen.setStyle(Paint.Style.FILL);
        pen.setShader(gradient);
        canvas.drawPath(fill, pen);
        pen.setShader(null);
        pen.setColor(0xff9aeeff);
        pen.setStrokeWidth(dp * 2.3f);
        pen.setStyle(Paint.Style.STROKE);
        canvas.drawPath(line, pen);
        pen.setStyle(Paint.Style.FILL);
        for (int i = 0; i < x.length; i++) canvas.drawCircle(x[i], y[i], dp * 2.8f, pen);
        pen.setColor(0x48ffffff);
        canvas.drawCircle(focusX, focusY, 9 * dp, pen);
        pen.setColor(Color.WHITE);
        canvas.drawCircle(focusX, focusY, 5 * dp, pen);
        pen.setColor(0xff2465df);
        canvas.drawCircle(focusX, focusY, 2.5f * dp, pen);
        canvas.restore();
    }
}
