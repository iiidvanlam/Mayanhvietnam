package com.mayanhvietnam.app.ui.animation;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.mayanhvietnam.app.R;
import com.mayanhvietnam.app.util.CurrencyFormatter;

/**
 * Smooth roll-up numeric & VND counter for KPIs, revenue stats, and cart totals.
 * Interpolates from the last displayed value instead of resetting to 0 on every update.
 */
public final class AnimatedCounterUtil {

    private AnimatedCounterUtil() {}

    public static void animateInt(@Nullable TextView tv, int targetValue) {
        if (tv == null) return;
        cancelExisting(tv);
        int safeTarget = Math.max(0, targetValue);
        int fromValue = readLastIntValue(tv);
        if (!MotionKit.isMotionEnabled() || fromValue == safeTarget) {
            tv.setTag(R.id.tag_counter_last_value, (long) safeTarget);
            tv.setText(String.valueOf(safeTarget));
            return;
        }
        ensureDetachCleanup(tv);
        ValueAnimator animator = ValueAnimator.ofInt(fromValue, safeTarget);
        animator.setDuration(480L);
        animator.setInterpolator(new DecelerateInterpolator());
        animator.addUpdateListener(a -> {
            int val = (int) a.getAnimatedValue();
            tv.setTag(R.id.tag_counter_last_value, (long) val);
            tv.setText(String.valueOf(val));
        });
        animator.addListener(new AnimatorListenerAdapter() {
            private boolean cancelled = false;

            @Override
            public void onAnimationCancel(@NonNull Animator animation) {
                cancelled = true;
                clearIfCurrent(tv, animation);
            }

            @Override
            public void onAnimationEnd(@NonNull Animator animation) {
                clearIfCurrent(tv, animation);
                if (!cancelled) {
                    tv.setTag(R.id.tag_counter_last_value, (long) safeTarget);
                    tv.setText(String.valueOf(safeTarget));
                }
            }
        });
        tv.setTag(R.id.tag_counter_animator, animator);
        animator.start();
    }

    public static void animateVnd(@Nullable TextView tv, long targetAmount) {
        if (tv == null) return;
        cancelExisting(tv);
        long safeTarget = Math.max(0L, targetAmount);
        long fromValue = readLastLongValue(tv);
        if (!MotionKit.isMotionEnabled() || fromValue == safeTarget) {
            tv.setTag(R.id.tag_counter_last_value, safeTarget);
            tv.setText(CurrencyFormatter.formatVndAllowZero(safeTarget));
            return;
        }
        ensureDetachCleanup(tv);
        final long startVal = fromValue;
        final long delta = safeTarget - startVal;
        ValueAnimator animator = ValueAnimator.ofFloat(0f, 1f);
        animator.setDuration(460L);
        animator.setInterpolator(new DecelerateInterpolator());
        animator.addUpdateListener(a -> {
            double fraction = ((Float) a.getAnimatedValue()).doubleValue();
            long current = startVal + Math.round((double) delta * fraction);
            tv.setTag(R.id.tag_counter_last_value, current);
            tv.setText(CurrencyFormatter.formatVndAllowZero(current));
        });
        animator.addListener(new AnimatorListenerAdapter() {
            private boolean cancelled = false;

            @Override
            public void onAnimationCancel(@NonNull Animator animation) {
                cancelled = true;
                clearIfCurrent(tv, animation);
            }

            @Override
            public void onAnimationEnd(@NonNull Animator animation) {
                clearIfCurrent(tv, animation);
                if (!cancelled) {
                    tv.setTag(R.id.tag_counter_last_value, safeTarget);
                    tv.setText(CurrencyFormatter.formatVndAllowZero(safeTarget));
                }
            }
        });
        tv.setTag(R.id.tag_counter_animator, animator);
        animator.start();
    }

    private static long readLastLongValue(@NonNull TextView tv) {
        Object tag = tv.getTag(R.id.tag_counter_last_value);
        if (tag instanceof Long) {
            return Math.max(0L, (Long) tag);
        }
        return 0L;
    }

    private static int readLastIntValue(@NonNull TextView tv) {
        long val = readLastLongValue(tv);
        return (int) Math.min(Integer.MAX_VALUE, Math.max(0L, val));
    }

    private static void cancelExisting(@NonNull TextView tv) {
        Object tag = tv.getTag(R.id.tag_counter_animator);
        if (tag instanceof ValueAnimator) {
            ((ValueAnimator) tag).cancel();
        }
        tv.setTag(R.id.tag_counter_animator, null);
    }

    private static void clearIfCurrent(@NonNull TextView tv, @NonNull Animator animation) {
        if (tv.getTag(R.id.tag_counter_animator) == animation) {
            tv.setTag(R.id.tag_counter_animator, null);
        }
    }

    private static void ensureDetachCleanup(@NonNull TextView tv) {
        if (Boolean.TRUE.equals(tv.getTag(R.id.tag_counter_detach_listener))) {
            return;
        }
        tv.setTag(R.id.tag_counter_detach_listener, Boolean.TRUE);
        tv.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override
            public void onViewAttachedToWindow(@NonNull View v) {
            }

            @Override
            public void onViewDetachedFromWindow(@NonNull View v) {
                Object tag = v.getTag(R.id.tag_counter_animator);
                if (tag instanceof ValueAnimator) {
                    ((ValueAnimator) tag).cancel();
                }
                v.setTag(R.id.tag_counter_animator, null);
            }
        });
    }
}
