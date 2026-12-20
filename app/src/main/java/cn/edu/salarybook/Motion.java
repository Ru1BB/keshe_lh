// Motion.java  统一处理转场、按压反馈和系统动画开关。
package cn.edu.salarybook;

import android.animation.ObjectAnimator;
import android.animation.PropertyValuesHolder;
import android.animation.StateListAnimator;
import android.animation.ValueAnimator;
import android.view.View;
import android.view.animation.PathInterpolator;

final class Motion {
    static final PathInterpolator EASE = new PathInterpolator(.2f, .78f, .2f, 1);
    static final PathInterpolator SPRING = new PathInterpolator(.18f, .9f, .28f, 1.12f);

    static boolean enabled() { return ValueAnimator.areAnimatorsEnabled(); }

    static void enter(View view, int dx, int dy) {
        view.animate().cancel();
        float density = view.getResources().getDisplayMetrics().density;
        view.setTranslationX(enabled() ? dx * density : 0);
        view.setTranslationY(enabled() ? dy * density : 0);
        view.setAlpha(enabled() ? .45f : 1f);
        if (enabled()) view.animate().translationX(0).translationY(0).alpha(1f)
                .setDuration(290).setInterpolator(EASE).start();
    }

    static void press(View view) {
        if (!enabled()) return;
        StateListAnimator states = new StateListAnimator();
        states.addState(new int[]{android.R.attr.state_pressed}, scale(view, .965f, 85));
        states.addState(new int[]{}, scale(view, 1f, 230));
        view.setStateListAnimator(states);
    }

    private static ObjectAnimator scale(View view, float value, int duration) {
        ObjectAnimator a = ObjectAnimator.ofPropertyValuesHolder(view,
                PropertyValuesHolder.ofFloat(View.SCALE_X, value),
                PropertyValuesHolder.ofFloat(View.SCALE_Y, value));
        a.setDuration(duration);
        a.setInterpolator(value == 1 ? SPRING : EASE);
        return a;
    }

    static void appear(View icon) {
        if (!enabled()) return;
        icon.setScaleX(.84f);
        icon.setScaleY(.84f);
        scale(icon, 1f, 340).start();
    }
}
