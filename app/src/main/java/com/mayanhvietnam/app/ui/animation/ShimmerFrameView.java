package com.mayanhvietnam.app.ui.animation;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.LinearInterpolator;
import android.widget.FrameLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/**
 * Pure-Java diagonal light-sheen shimmer container.
 * Automatically starts/stops its ValueAnimator and hardware layer based on own visibility and attachment.
 */
public class ShimmerFrameView extends FrameLayout {

    private final Paint shimmerPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Matrix shaderMatrix = new Matrix();
    private LinearGradient shimmerGradient;
    private ValueAnimator shimmerAnimator;
    private float shimmerFraction = 0f;
    private int lastWidth = 0;
    private int lastHeight = 0;

    public ShimmerFrameView(@NonNull Context context) {
        super(context);
        init();
    }

    public ShimmerFrameView(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public ShimmerFrameView(@NonNull Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        setWillNotDraw(false);
        shimmerPaint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP));
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (w > 0 && h > 0 && (w != lastWidth || h != lastHeight)) {
            lastWidth = w;
            lastHeight = h;
            float span = Math.max(w * 0.65f, 180f);
            shimmerGradient = new LinearGradient(
                    0f, 0f, span, span * 0.35f,
                    new int[]{0x00FFFFFF, 0x99FFFFFF, 0x00FFFFFF},
                    new float[]{0f, 0.5f, 1f},
                    Shader.TileMode.CLAMP
            );
            shimmerPaint.setShader(shimmerGradient);
        }
    }

    @Override
    protected void dispatchDraw(@NonNull Canvas canvas) {
        super.dispatchDraw(canvas);
        if (shimmerGradient != null
                && shimmerAnimator != null
                && shimmerAnimator.isRunning()
                && getVisibility() == VISIBLE
                && MotionKit.isMotionEnabled()) {
            float w = getWidth();
            float dx = -w + (2.4f * w * shimmerFraction);
            shaderMatrix.setTranslate(dx, 0f);
            shimmerGradient.setLocalMatrix(shaderMatrix);
            canvas.drawRect(0f, 0f, getWidth(), getHeight(), shimmerPaint);
        }
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (getVisibility() == VISIBLE && isShown()) {
            startShimmer();
        }
    }

    @Override
    protected void onVisibilityChanged(@NonNull View changedView, int visibility) {
        super.onVisibilityChanged(changedView, visibility);
        if (isAttachedToWindow() && getWindowVisibility() == VISIBLE && getVisibility() == VISIBLE && isShown()) {
            startShimmer();
        } else {
            stopShimmer();
        }
    }

    @Override
    protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        if (visibility == VISIBLE && isAttachedToWindow() && getVisibility() == VISIBLE && isShown()) {
            startShimmer();
        } else {
            stopShimmer();
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        stopShimmer();
        super.onDetachedFromWindow();
    }

    public void startShimmer() {
        if (!MotionKit.isMotionEnabled()) return;
        if (shimmerAnimator != null && shimmerAnimator.isRunning()) return;
        stopShimmer();
        if (getLayerType() != LAYER_TYPE_HARDWARE) {
            setLayerType(LAYER_TYPE_HARDWARE, null);
        }
        shimmerAnimator = ValueAnimator.ofFloat(0f, 1f);
        shimmerAnimator.setDuration(1150L);
        shimmerAnimator.setRepeatCount(ValueAnimator.INFINITE);
        shimmerAnimator.setRepeatMode(ValueAnimator.RESTART);
        shimmerAnimator.setInterpolator(new LinearInterpolator());
        shimmerAnimator.addUpdateListener(anim -> {
            shimmerFraction = (float) anim.getAnimatedValue();
            invalidate();
        });
        shimmerAnimator.start();
    }

    public void stopShimmer() {
        if (shimmerAnimator != null) {
            shimmerAnimator.cancel();
            shimmerAnimator = null;
        }
        if (getLayerType() != LAYER_TYPE_NONE) {
            setLayerType(LAYER_TYPE_NONE, null);
        }
    }
}
