package com.mayanhvietnam.app.ui.animation;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.animation.AccelerateDecelerateInterpolator;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.material.button.MaterialButton;
import com.mayanhvietnam.app.R;

/**
 * Adds a subtle diagonal light-sheen sweep across primary CTA buttons,
 * respecting MaterialButton insets & corner radius and pausing when hidden/detached.
 */
public final class SheenButtonHelper {

    private SheenButtonHelper() {}

    public static void attach(@Nullable View button) {
        if (button == null || !MotionKit.isMotionEnabled()) return;
        Object existing = button.getTag(R.id.tag_sheen_controller);
        if (existing instanceof SheenController) return;

        SheenController controller = new SheenController(button);
        button.setTag(R.id.tag_sheen_controller, controller);
        button.addOnAttachStateChangeListener(controller);
        if (button.isAttachedToWindow()) {
            controller.start();
        }
    }

    public static void setPaused(@Nullable View button, boolean paused) {
        if (button == null) return;
        Object existing = button.getTag(R.id.tag_sheen_controller);
        if (existing instanceof SheenController) {
            SheenController controller = (SheenController) existing;
            if (paused) {
                controller.pause();
            } else {
                controller.resume();
            }
        }
    }

    private static final class SheenController implements View.OnAttachStateChangeListener {
        private final View target;
        private final Handler handler = new Handler(Looper.getMainLooper());
        private final SheenDrawable sheenDrawable = new SheenDrawable();
        private ValueAnimator animator;
        private boolean running = false;
        private boolean paused = false;

        private final Runnable sweepRunnable = new Runnable() {
            @Override
            public void run() {
                if (!running || paused || !target.isAttachedToWindow()) return;
                if (target.getWindowVisibility() == View.VISIBLE
                        && target.isShown()
                        && target.isEnabled()
                        && target.getWidth() > 0
                        && MotionKit.isMotionEnabled()) {
                    playSweep();
                }
                handler.postDelayed(this, 3600L);
            }
        };

        SheenController(View target) {
            this.target = target;
            target.getOverlay().add(sheenDrawable);
        }

        void start() {
            if (running || paused) return;
            running = true;
            syncBounds();
            handler.removeCallbacksAndMessages(null);
            handler.postDelayed(sweepRunnable, 900L);
        }

        void pause() {
            paused = true;
            stop();
        }

        void resume() {
            paused = false;
            if (target.isAttachedToWindow()) {
                start();
            }
        }

        void stop() {
            running = false;
            handler.removeCallbacksAndMessages(null);
            if (animator != null) {
                animator.cancel();
                animator = null;
            }
            sheenDrawable.setProgress(-1f);
            target.invalidate();
        }

        private void syncBounds() {
            int left = 0;
            int top = 0;
            int right = target.getWidth();
            int bottom = target.getHeight();
            float cornerRadius = Math.min((bottom - top) * 0.25f, 24f);

            if (target instanceof MaterialButton) {
                MaterialButton mb = (MaterialButton) target;
                top = Math.max(0, mb.getInsetTop());
                bottom = Math.max(top, bottom - Math.max(0, mb.getInsetBottom()));
                if (mb.getCornerRadius() >= 0) {
                    cornerRadius = mb.getCornerRadius();
                }
            }
            sheenDrawable.setCornerRadius(cornerRadius);
            sheenDrawable.setBounds(left, top, right, bottom);
        }

        private void playSweep() {
            syncBounds();
            if (animator != null) {
                animator.cancel();
            }
            animator = ValueAnimator.ofFloat(0f, 1f);
            animator.setDuration(750L);
            animator.setInterpolator(new AccelerateDecelerateInterpolator());
            animator.addUpdateListener(anim -> {
                sheenDrawable.setProgress((float) anim.getAnimatedValue());
                target.invalidate();
            });
            animator.addListener(new AnimatorListenerAdapter() {
                @Override
                public void onAnimationEnd(@NonNull Animator animation) {
                    sheenDrawable.setProgress(-1f);
                    target.invalidate();
                }

                @Override
                public void onAnimationCancel(@NonNull Animator animation) {
                    sheenDrawable.setProgress(-1f);
                    target.invalidate();
                }
            });
            animator.start();
        }

        @Override
        public void onViewAttachedToWindow(@NonNull View v) {
            if (!paused) {
                start();
            }
        }

        @Override
        public void onViewDetachedFromWindow(@NonNull View v) {
            stop();
        }
    }

    private static final class SheenDrawable extends Drawable {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Matrix matrix = new Matrix();
        private final RectF clipRect = new RectF();
        private LinearGradient gradient;
        private float progress = -1f;
        private float cornerRadius = 16f;
        private int cachedW = 0;

        void setCornerRadius(float radius) {
            this.cornerRadius = Math.max(0f, radius);
        }

        void setProgress(float progress) {
            this.progress = progress;
            invalidateSelf();
        }

        @Override
        public void draw(@NonNull Canvas canvas) {
            if (progress < 0f || progress >= 1f) return;
            Rect b = getBounds();
            if (b.isEmpty()) return;

            int w = b.width();
            int h = b.height();
            float bandW = Math.max(w * 0.35f, 70f);
            if (gradient == null || w != cachedW) {
                cachedW = w;
                gradient = new LinearGradient(
                        0f, 0f, bandW, bandW * 0.45f,
                        new int[]{0x00FFFFFF, 0x44FFFFFF, 0x00FFFFFF},
                        new float[]{0f, 0.5f, 1f},
                        Shader.TileMode.CLAMP
                );
                paint.setShader(gradient);
            }

            float dx = b.left - bandW + (w + bandW * 1.8f) * progress;
            matrix.setTranslate(dx, b.top);
            gradient.setLocalMatrix(matrix);

            clipRect.set(b);
            float radius = Math.min(cornerRadius, h * 0.5f);
            canvas.save();
            canvas.drawRoundRect(clipRect, radius, radius, paint);
            canvas.restore();
        }

        @Override
        public void setAlpha(int alpha) {
            paint.setAlpha(alpha);
        }

        @Override
        public void setColorFilter(@Nullable ColorFilter colorFilter) {
            paint.setColorFilter(colorFilter);
        }

        @Override
        @SuppressWarnings("deprecation")
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }
}
