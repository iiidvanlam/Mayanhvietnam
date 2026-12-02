package com.mayanhvietnam.app.ui.animation;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.AccelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.google.android.material.button.MaterialButton;
import com.mayanhvietnam.app.R;

/**
 * Quadratic Bézier fly-to-cart thumbnail animation + morphing Add-to-Cart confirmation state.
 * Extracts real product thumbnails and falls back gracefully when the gallery is scrolled off-screen.
 */
public final class CartFlyAnimator {

    private CartFlyAnimator() {}

    public static void flyToCart(
            @Nullable Activity activity,
            @Nullable View startView,
            @Nullable Drawable snapshotDrawable,
            @Nullable View targetCartView,
            @Nullable Runnable onLand
    ) {
        flyToCart(activity, startView, null, snapshotDrawable, targetCartView, onLand);
    }

    public static void flyToCart(
            @Nullable Activity activity,
            @Nullable View primaryStartView,
            @Nullable View fallbackStartView,
            @Nullable Drawable snapshotDrawable,
            @Nullable View targetCartView,
            @Nullable Runnable onLand
    ) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()
                || targetCartView == null || !MotionKit.isMotionEnabled()) {
            if (onLand != null) onLand.run();
            return;
        }

        ViewGroup root = activity.findViewById(android.R.id.content);
        if (root == null) {
            if (onLand != null) onLand.run();
            return;
        }

        View effectiveStart = pickVisibleStartView(primaryStartView, fallbackStartView);
        if (effectiveStart == null) {
            if (onLand != null) onLand.run();
            return;
        }

        Drawable resolvedDrawable = snapshotDrawable != null
                ? snapshotDrawable
                : findFirstImageDrawable(primaryStartView);

        int[] rootLoc = new int[2];
        int[] startLoc = new int[2];
        int[] targetLoc = new int[2];
        root.getLocationOnScreen(rootLoc);
        effectiveStart.getLocationOnScreen(startLoc);
        targetCartView.getLocationOnScreen(targetLoc);

        float density = activity.getResources().getDisplayMetrics().density;
        int sizePx = Math.round(52 * density);

        float startX = (startLoc[0] - rootLoc[0]) + effectiveStart.getWidth() * 0.5f - sizePx * 0.5f;
        float startY = (startLoc[1] - rootLoc[1]) + effectiveStart.getHeight() * 0.5f - sizePx * 0.5f;
        float endX = (targetLoc[0] - rootLoc[0]) + targetCartView.getWidth() * 0.5f - sizePx * 0.5f;
        float endY = (targetLoc[1] - rootLoc[1]) + targetCartView.getHeight() * 0.5f - sizePx * 0.5f;
        float ctrlX = (startX + endX) * 0.5f;
        float ctrlY = Math.max(0f, Math.min(startY, endY) - 96f * density);

        ImageView flyer = new ImageView(activity);
        flyer.setScaleType(ImageView.ScaleType.FIT_CENTER);
        flyer.setBackgroundResource(R.drawable.bg_card_rounded);
        int pad = Math.round(4 * density);
        flyer.setPadding(pad, pad, pad, pad);
        flyer.setElevation(12 * density);
        if (resolvedDrawable != null) {
            flyer.setImageDrawable(resolvedDrawable.getConstantState() != null
                    ? resolvedDrawable.getConstantState().newDrawable(activity.getResources()).mutate()
                    : resolvedDrawable);
        } else {
            flyer.setImageResource(R.drawable.ic_cart);
        }

        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(sizePx, sizePx);
        root.addView(flyer, lp);
        flyer.setX(startX);
        flyer.setY(startY);

        ValueAnimator animator = ValueAnimator.ofFloat(0f, 1f);
        animator.setDuration(480L);
        animator.setInterpolator(new AccelerateInterpolator(1.25f));
        animator.addUpdateListener(anim -> {
            if (activity.isFinishing() || activity.isDestroyed() || !flyer.isAttachedToWindow()) {
                anim.cancel();
                return;
            }
            float t = (float) anim.getAnimatedValue();
            float oneMinusT = 1f - t;
            float x = oneMinusT * oneMinusT * startX + 2f * oneMinusT * t * ctrlX + t * t * endX;
            float y = oneMinusT * oneMinusT * startY + 2f * oneMinusT * t * ctrlY + t * t * endY;
            flyer.setX(x);
            flyer.setY(y);
            float scale = 1f - 0.68f * t;
            flyer.setScaleX(scale);
            flyer.setScaleY(scale);
            flyer.setAlpha(t > 0.75f ? Math.max(0f, 1f - (t - 0.75f) * 3.5f) : 1f);
        });
        animator.addListener(new AnimatorListenerAdapter() {
            private boolean cancelled = false;

            @Override
            public void onAnimationCancel(@NonNull Animator animation) {
                cancelled = true;
                root.removeView(flyer);
            }

            @Override
            public void onAnimationEnd(@NonNull Animator animation) {
                root.removeView(flyer);
                if (!cancelled && !activity.isFinishing() && !activity.isDestroyed() && onLand != null) {
                    onLand.run();
                }
            }
        });
        animator.start();
    }

    @Nullable
    private static View pickVisibleStartView(@Nullable View primary, @Nullable View fallback) {
        if (isMeaningfullyVisible(primary)) {
            return primary;
        }
        if (isMeaningfullyVisible(fallback)) {
            return fallback;
        }
        return primary != null ? primary : fallback;
    }

    private static boolean isMeaningfullyVisible(@Nullable View view) {
        if (view == null || !view.isShown() || view.getWidth() <= 0 || view.getHeight() <= 0) {
            return false;
        }
        Rect visibleRect = new Rect();
        if (!view.getGlobalVisibleRect(visibleRect)) {
            return false;
        }
        return visibleRect.height() >= Math.min(view.getHeight() / 3, 24)
                && visibleRect.width() > 0;
    }

    @Nullable
    private static Drawable findFirstImageDrawable(@Nullable View view) {
        if (view == null) return null;
        if (view instanceof ImageView) {
            return ((ImageView) view).getDrawable();
        }
        if (view instanceof ViewGroup) {
            ViewGroup vg = (ViewGroup) view;
            for (int i = 0; i < vg.getChildCount(); i++) {
                Drawable found = findFirstImageDrawable(vg.getChildAt(i));
                if (found != null) return found;
            }
        }
        return null;
    }

    /**
     * Temporarily morphs an Outlined Add-to-Cart button into a green "✓ Đã thêm" confirmation
     * for 1 second, safely handling rapid double-taps and detach without losing original styling.
     */
    public static void morphButtonAdded(@Nullable MaterialButton button, @NonNull CharSequence originalText) {
        if (button == null || !button.isAttachedToWindow()) return;
        int green = ContextCompat.getColor(button.getContext(), R.color.success_green);
        int white = ContextCompat.getColor(button.getContext(), R.color.text_on_primary);
        int orange = ContextCompat.getColor(button.getContext(), R.color.brand_orange);

        Object prevRunnable = button.getTag(R.id.tag_cart_morph_runnable);
        if (prevRunnable instanceof Runnable) {
            button.removeCallbacks((Runnable) prevRunnable);
        }

        MorphOrigin origin;
        Object originTag = button.getTag(R.id.tag_cart_morph_origin);
        if (originTag instanceof MorphOrigin) {
            origin = (MorphOrigin) originTag;
            origin.originalText = originalText;
        } else {
            origin = new MorphOrigin(
                    button.getBackgroundTintList(),
                    button.getStrokeColor(),
                    button.getTextColors(),
                    originalText
            );
            button.setTag(R.id.tag_cart_morph_origin, origin);
        }

        ensureMorphDetachCleanup(button, orange);

        button.setText(button.getContext().getString(R.string.added_to_cart_badge));
        button.setBackgroundTintList(ColorStateList.valueOf(green));
        button.setStrokeColor(ColorStateList.valueOf(green));
        button.setTextColor(white);

        Runnable revertRunnable = new Runnable() {
            @Override
            public void run() {
                if (button.getTag(R.id.tag_cart_morph_runnable) == this) {
                    button.setTag(R.id.tag_cart_morph_runnable, null);
                }
                restoreOrigin(button, origin, orange);
            }
        };
        button.setTag(R.id.tag_cart_morph_runnable, revertRunnable);
        button.postDelayed(revertRunnable, 1050L);
    }

    private static void restoreOrigin(
            @NonNull MaterialButton button,
            @NonNull MorphOrigin origin,
            int fallbackOrange
    ) {
        button.setTag(R.id.tag_cart_morph_origin, null);
        button.setText(origin.originalText);
        if (origin.bgTint != null) {
            button.setBackgroundTintList(origin.bgTint);
        } else {
            button.setBackgroundTintList(ColorStateList.valueOf(Color.TRANSPARENT));
        }
        if (origin.strokeColor != null) {
            button.setStrokeColor(origin.strokeColor);
        } else {
            button.setStrokeColor(ColorStateList.valueOf(fallbackOrange));
        }
        if (origin.textColors != null) {
            button.setTextColor(origin.textColors);
        } else {
            button.setTextColor(fallbackOrange);
        }
    }

    private static void ensureMorphDetachCleanup(
            @NonNull MaterialButton button,
            int fallbackOrange
    ) {
        if (Boolean.TRUE.equals(button.getTag(R.id.tag_cart_morph_detach_listener))) {
            return;
        }
        button.setTag(R.id.tag_cart_morph_detach_listener, Boolean.TRUE);
        button.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override
            public void onViewAttachedToWindow(@NonNull View v) {
            }

            @Override
            public void onViewDetachedFromWindow(@NonNull View v) {
                Object runnableTag = v.getTag(R.id.tag_cart_morph_runnable);
                if (runnableTag instanceof Runnable) {
                    v.removeCallbacks((Runnable) runnableTag);
                    v.setTag(R.id.tag_cart_morph_runnable, null);
                }
                Object originTag = v.getTag(R.id.tag_cart_morph_origin);
                if (originTag instanceof MorphOrigin && v instanceof MaterialButton) {
                    restoreOrigin((MaterialButton) v, (MorphOrigin) originTag, fallbackOrange);
                }
            }
        });
    }

    private static final class MorphOrigin {
        @Nullable final ColorStateList bgTint;
        @Nullable final ColorStateList strokeColor;
        @Nullable final ColorStateList textColors;
        @NonNull CharSequence originalText;

        MorphOrigin(
                @Nullable ColorStateList bgTint,
                @Nullable ColorStateList strokeColor,
                @Nullable ColorStateList textColors,
                @NonNull CharSequence originalText
        ) {
            this.bgTint = bgTint;
            this.strokeColor = strokeColor;
            this.textColors = textColors;
            this.originalText = originalText;
        }
    }
}
