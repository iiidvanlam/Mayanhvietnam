package com.mayanhvietnam.app.ui.animation;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PathMeasure;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.mayanhvietnam.app.R;

/**
 * Pure-Java status & celebration badge:
 * - PENDING: brand orange circle + clock hands (awaiting deposit)
 * - SUCCESS: green circle + progressive checkmark draw + brand-orange radial confetti burst
 * - REVIEW: amber circle + exclamation mark (reconciliation required)
 * - CANCELLED: muted red circle + cross mark (cancelled / failed)
 * Respects MotionKit.isMotionEnabled() cleanly.
 */
public class SuccessCelebrationView extends View {

    public enum State {
        PENDING,
        SUCCESS,
        REVIEW,
        CANCELLED
    }

    private static final int CONFETTI_COUNT = 20;
    private final Paint circlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glyphPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint confettiPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path fullCheckPath = new Path();
    private final Path drawnCheckPath = new Path();
    private final PathMeasure pathMeasure = new PathMeasure();
    private final int[] confettiColors;
    private final float density;
    private final int colorSuccess;
    private final int colorPending;
    private final int colorReview;
    private final int colorCancelled;

    private State currentState = State.PENDING;
    private ValueAnimator animator;
    private float progress = 1f;

    public SuccessCelebrationView(@NonNull Context context) {
        this(context, null);
    }

    public SuccessCelebrationView(@NonNull Context context, @Nullable AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public SuccessCelebrationView(@NonNull Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        density = context.getResources().getDisplayMetrics().density;

        colorSuccess = ContextCompat.getColor(context, R.color.success_green);
        colorPending = ContextCompat.getColor(context, R.color.brand_orange);
        colorReview = ContextCompat.getColor(context, R.color.warning_amber_dark);
        colorCancelled = ContextCompat.getColor(context, R.color.error_red);

        circlePaint.setColor(colorPending);
        circlePaint.setStyle(Paint.Style.FILL);

        int white = ContextCompat.getColor(context, R.color.text_on_primary);
        glyphPaint.setColor(white);
        glyphPaint.setStyle(Paint.Style.STROKE);
        glyphPaint.setStrokeWidth(4.5f * density);
        glyphPaint.setStrokeCap(Paint.Cap.ROUND);
        glyphPaint.setStrokeJoin(Paint.Join.ROUND);

        dotPaint.setColor(white);
        dotPaint.setStyle(Paint.Style.FILL);

        confettiColors = new int[]{
                ContextCompat.getColor(context, R.color.brand_orange),
                ContextCompat.getColor(context, R.color.brand_orange_light),
                ContextCompat.getColor(context, R.color.brand_orange_dark),
                ContextCompat.getColor(context, R.color.success_green)
        };
    }

    public void setState(@NonNull State state) {
        if (this.currentState == state) return;
        this.currentState = state;
        cancelAnimator();
        switch (state) {
            case SUCCESS:
                circlePaint.setColor(colorSuccess);
                break;
            case REVIEW:
                circlePaint.setColor(colorReview);
                break;
            case CANCELLED:
                circlePaint.setColor(colorCancelled);
                break;
            case PENDING:
            default:
                circlePaint.setColor(colorPending);
                break;
        }
        progress = 1f;
        invalidate();
    }

    public void play() {
        currentState = State.SUCCESS;
        circlePaint.setColor(colorSuccess);
        cancelAnimator();
        if (!MotionKit.isMotionEnabled()) {
            progress = 1f;
            invalidate();
            return;
        }
        progress = 0f;
        animator = ValueAnimator.ofFloat(0f, 1f);
        animator.setDuration(850L);
        animator.setInterpolator(new DecelerateInterpolator());
        animator.addUpdateListener(anim -> {
            progress = (float) anim.getAnimatedValue();
            invalidate();
        });
        animator.start();
    }

    private void cancelAnimator() {
        if (animator != null) {
            animator.cancel();
            animator = null;
        }
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        float cx = w * 0.5f;
        float cy = h * 0.5f;
        float r = Math.min(w, h) * 0.30f;

        fullCheckPath.reset();
        fullCheckPath.moveTo(cx - r * 0.45f, cy + r * 0.04f);
        fullCheckPath.lineTo(cx - r * 0.10f, cy + r * 0.38f);
        fullCheckPath.lineTo(cx + r * 0.48f, cy - r * 0.30f);
        pathMeasure.setPath(fullCheckPath, false);
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        super.onDraw(canvas);
        float cx = getWidth() * 0.5f;
        float cy = getHeight() * 0.5f;
        float baseR = Math.min(getWidth(), getHeight()) * 0.30f;

        if (currentState != State.SUCCESS) {
            canvas.drawCircle(cx, cy, baseR, circlePaint);
            if (currentState == State.PENDING) {
                // Clock hands indicating pending deposit confirmation
                canvas.drawLine(cx, cy - baseR * 0.44f, cx, cy, glyphPaint);
                canvas.drawLine(cx, cy, cx + baseR * 0.34f, cy + baseR * 0.22f, glyphPaint);
            } else if (currentState == State.REVIEW) {
                // Exclamation mark indicating reconciliation required
                canvas.drawLine(cx, cy - baseR * 0.42f, cx, cy + baseR * 0.10f, glyphPaint);
                canvas.drawCircle(cx, cy + baseR * 0.40f, 3.0f * density, dotPaint);
            } else {
                // Cross mark indicating cancelled/failed
                float d = baseR * 0.36f;
                canvas.drawLine(cx - d, cy - d, cx + d, cy + d, glyphPaint);
                canvas.drawLine(cx + d, cy - d, cx - d, cy + d, glyphPaint);
            }
            return;
        }

        float circleScale = Math.min(1f, progress / 0.35f);
        if (circleScale > 0f) {
            canvas.drawCircle(cx, cy, baseR * circleScale, circlePaint);
        }

        if (progress > 0.25f) {
            float checkT = Math.min(1f, (progress - 0.25f) / 0.4f);
            drawnCheckPath.reset();
            pathMeasure.getSegment(0f, pathMeasure.getLength() * checkT, drawnCheckPath, true);
            canvas.drawPath(drawnCheckPath, glyphPaint);
        }

        if (MotionKit.isMotionEnabled() && progress > 0.3f && progress < 0.98f) {
            float burstT = (progress - 0.3f) / 0.68f;
            float alpha = Math.max(0f, 1f - burstT);
            float maxTravel = Math.min(getWidth(), getHeight()) * 0.48f;
            float dist = baseR * 0.95f + (maxTravel - baseR * 0.95f) * burstT;
            float dotR = Math.max(1.5f, (1f - burstT * 0.55f) * (2.6f * density));

            for (int i = 0; i < CONFETTI_COUNT; i++) {
                double angle = Math.toRadians((360.0 / CONFETTI_COUNT) * i + (i % 2 == 0 ? 6 : -6));
                float px = cx + (float) Math.cos(angle) * dist * (i % 3 == 0 ? 1.0f : 0.85f);
                float py = cy + (float) Math.sin(angle) * dist * (i % 3 == 0 ? 1.0f : 0.85f);
                confettiPaint.setColor(confettiColors[i % confettiColors.length]);
                confettiPaint.setAlpha(Math.round(alpha * 255));
                canvas.drawCircle(px, py, dotR, confettiPaint);
            }
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        cancelAnimator();
        super.onDetachedFromWindow();
    }
}
