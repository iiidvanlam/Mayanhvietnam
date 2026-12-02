package com.mayanhvietnam.app.ui.animation;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.ActivityOptions;
import android.content.Intent;
import android.os.Build;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.AnimationUtils;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.Interpolator;
import android.view.animation.LayoutAnimationController;
import android.view.animation.OvershootInterpolator;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.RecyclerView;

import com.mayanhvietnam.app.R;

/**
 * Shared Pure-Java micro-interaction and screen transition utilities.
 * Respects system reduced-motion settings safely across API 24–36.
 */
public final class MotionKit {

    private static final Interpolator SPRING_RELEASE_INTERPOLATOR = new OvershootInterpolator(2.0f);
    private static final Interpolator BADGE_POP_INTERPOLATOR = new OvershootInterpolator(2.8f);
    private static final Interpolator ICON_BOUNCE_INTERPOLATOR = new OvershootInterpolator(2.2f);
    private static final Interpolator LIST_ENTRANCE_INTERPOLATOR = new DecelerateInterpolator();
    private static final int MAX_LIST_ENTRANCE_CHILDREN = 12;

    private MotionKit() {}

    public static boolean isMotionEnabled() {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.O || ValueAnimator.areAnimatorsEnabled();
    }

    /**
     * Attaches a subtle spring press scale effect without consuming clicks or duplicating listeners.
     */
    public static void attachSpringPress(@Nullable View... views) {
        if (views == null) return;
        for (View view : views) {
            if (view == null) continue;
            if (Boolean.TRUE.equals(view.getTag(R.id.tag_spring_press_attached))) {
                continue;
            }
            view.setTag(R.id.tag_spring_press_attached, Boolean.TRUE);
            view.setOnTouchListener((v, event) -> {
                int action = event.getActionMasked();
                if (!v.isEnabled() || !isMotionEnabled()) {
                    if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                        v.setScaleX(1f);
                        v.setScaleY(1f);
                    }
                    return false;
                }
                if (action == MotionEvent.ACTION_DOWN) {
                    v.animate().cancel();
                    v.animate()
                            .scaleX(0.955f)
                            .scaleY(0.955f)
                            .setDuration(90L)
                            .start();
                } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                    v.animate().cancel();
                    v.animate()
                            .scaleX(1f)
                            .scaleY(1f)
                            .setDuration(220L)
                            .setInterpolator(SPRING_RELEASE_INTERPOLATOR)
                            .start();
                    if (action == MotionEvent.ACTION_UP && !v.isClickable() && !v.isLongClickable()) {
                        v.performClick();
                    }
                }
                return false;
            });
        }
    }

    /**
     * Crisp spring pop for cart / wishlist count badges when values update.
     */
    public static void popBadge(@Nullable View badge) {
        if (badge == null || badge.getVisibility() != View.VISIBLE || !isMotionEnabled()) {
            return;
        }
        badge.animate().cancel();
        badge.setScaleX(0.75f);
        badge.setScaleY(0.75f);
        badge.animate()
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(300L)
                .setInterpolator(BADGE_POP_INTERPOLATOR)
                .start();
    }

    /**
     * Gentle pulse emphasis for notification/count badges without resetting to a tiny initial scale.
     */
    public static void pulseBadge(@Nullable View badge) {
        if (badge == null || badge.getVisibility() != View.VISIBLE || !isMotionEnabled()) {
            return;
        }
        badge.animate().cancel();
        badge.animate()
                .scaleX(1.18f)
                .scaleY(1.18f)
                .setDuration(130L)
                .withEndAction(() -> badge.animate()
                        .scaleX(1f)
                        .scaleY(1f)
                        .setDuration(210L)
                        .setInterpolator(BADGE_POP_INTERPOLATOR)
                        .start())
                .start();
    }

    /**
     * Subtle icon bounce used on bottom navigation selection and tab taps.
     */
    public static void bounceIcon(@Nullable View icon) {
        if (icon == null || !isMotionEnabled()) {
            return;
        }
        icon.animate().cancel();
        icon.animate()
                .scaleX(1.16f)
                .scaleY(1.16f)
                .setDuration(120L)
                .withEndAction(() -> icon.animate()
                        .scaleX(1f)
                        .scaleY(1f)
                        .setDuration(200L)
                        .setInterpolator(ICON_BOUNCE_INTERPOLATOR)
                        .start())
                .start();
    }

    /**
     * Smoothly cross-fades from a skeleton / loading container into real content.
     */
    public static void crossFade(@Nullable View fromView, @Nullable View toView, long durationMs) {
        if (toView != null) {
            toView.animate().cancel();
            if (!isMotionEnabled()) {
                toView.setAlpha(1f);
                toView.setVisibility(View.VISIBLE);
            } else {
                toView.setAlpha(0f);
                toView.setVisibility(View.VISIBLE);
                toView.animate()
                        .alpha(1f)
                        .setDuration(durationMs)
                        .setListener(null)
                        .start();
            }
        }
        if (fromView != null && fromView.getVisibility() == View.VISIBLE) {
            fromView.animate().cancel();
            if (!isMotionEnabled()) {
                fromView.setVisibility(View.GONE);
                fromView.setAlpha(1f);
            } else {
                fromView.animate()
                        .alpha(0f)
                        .setDuration(Math.max(120L, durationMs - 40L))
                        .setListener(new AnimatorListenerAdapter() {
                            private boolean cancelled = false;

                            @Override
                            public void onAnimationCancel(@NonNull Animator animation) {
                                cancelled = true;
                                fromView.animate().setListener(null);
                            }

                            @Override
                            public void onAnimationEnd(@NonNull Animator animation) {
                                fromView.animate().setListener(null);
                                if (!cancelled) {
                                    fromView.setVisibility(View.GONE);
                                    fromView.setAlpha(1f);
                                }
                            }
                        })
                        .start();
            }
        }
    }

    /**
     * Plays a staggered entrance layout animation on a RecyclerView after fresh data load.
     */
    public static void runStaggeredEntrance(@Nullable RecyclerView recyclerView) {
        if (recyclerView == null) {
            return;
        }
        if (!isMotionEnabled()) {
            recyclerView.setLayoutAnimation(null);
            return;
        }
        LayoutAnimationController controller = AnimationUtils.loadLayoutAnimation(
                recyclerView.getContext(), R.anim.layout_anim_grid_stagger);
        recyclerView.setLayoutAnimation(controller);
        recyclerView.scheduleLayoutAnimation();
    }

    /**
     * Animates a gentle staggered fade-and-rise entrance on direct non-GONE children of a ViewGroup.
     */
    public static void animateListEntrance(@Nullable ViewGroup container) {
        if (container == null) return;
        float offsetPx = 14f * container.getResources().getDisplayMetrics().density;
        int animatedIndex = 0;
        int count = container.getChildCount();
        for (int i = 0; i < count; i++) {
            View child = container.getChildAt(i);
            if (child == null || child.getVisibility() == View.GONE) continue;
            child.animate().cancel();
            if (!isMotionEnabled() || animatedIndex >= MAX_LIST_ENTRANCE_CHILDREN) {
                child.setAlpha(1f);
                child.setTranslationY(0f);
                continue;
            }
            child.setAlpha(0f);
            child.setTranslationY(offsetPx);
            child.animate()
                    .alpha(1f)
                    .translationY(0f)
                    .setDuration(240L)
                    .setStartDelay(animatedIndex * 32L)
                    .setInterpolator(LIST_ENTRANCE_INTERPOLATOR)
                    .setListener(null)
                    .start();
            animatedIndex++;
        }
    }

    /**
     * Applies forward horizontal slide-in transition when an Activity opens (API 24–36 safe).
     */
    public static void applyActivitySlideEnter(@Nullable Activity activity) {
        if (activity == null || !isMotionEnabled()) return;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            activity.overrideActivityTransition(
                    Activity.OVERRIDE_TRANSITION_OPEN,
                    R.anim.slide_in_right,
                    R.anim.slide_out_left
            );
            activity.overrideActivityTransition(
                    Activity.OVERRIDE_TRANSITION_CLOSE,
                    R.anim.slide_in_left,
                    R.anim.slide_out_right
            );
        } else {
            applyLegacyTransition(activity, R.anim.slide_in_right, R.anim.slide_out_left);
        }
    }

    /**
     * Applies backward horizontal slide-out transition when an Activity closes (API 24–36 safe).
     */
    public static void applyActivitySlideExit(@Nullable Activity activity) {
        if (activity == null || !isMotionEnabled()) return;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            activity.overrideActivityTransition(
                    Activity.OVERRIDE_TRANSITION_CLOSE,
                    R.anim.slide_in_left,
                    R.anim.slide_out_right
            );
        } else {
            applyLegacyTransition(activity, R.anim.slide_in_left, R.anim.slide_out_right);
        }
    }

    /**
     * Finishes an Activity with a smooth slide-out transition.
     */
    public static void finishWithSlide(@Nullable Activity activity) {
        if (activity == null) return;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE && isMotionEnabled()) {
            activity.overrideActivityTransition(
                    Activity.OVERRIDE_TRANSITION_CLOSE,
                    R.anim.slide_in_left,
                    R.anim.slide_out_right
            );
        }
        activity.finish();
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE && isMotionEnabled()) {
            applyLegacyTransition(activity, R.anim.slide_in_left, R.anim.slide_out_right);
        }
    }

    /**
     * Starts an Activity with a smooth horizontal slide-in transition.
     */
    public static void startActivityWithSlide(@Nullable Activity activity, @Nullable Intent intent) {
        if (activity == null || intent == null) return;
        if (!isMotionEnabled()) {
            activity.startActivity(intent);
            return;
        }
        ActivityOptions options = ActivityOptions.makeCustomAnimation(
                activity, R.anim.slide_in_right, R.anim.slide_out_left);
        activity.startActivity(intent, options.toBundle());
    }

    @SuppressWarnings("deprecation")
    private static void applyLegacyTransition(@NonNull Activity activity, int enterAnim, int exitAnim) {
        activity.overridePendingTransition(enterAnim, exitAnim);
    }
}
