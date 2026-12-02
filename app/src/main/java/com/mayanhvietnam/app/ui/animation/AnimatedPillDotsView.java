package com.mayanhvietnam.app.ui.animation;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.interpolator.view.animation.FastOutSlowInInterpolator;

import com.mayanhvietnam.app.R;

/**
 * Animated pill-dot pager indicator.
 */
public class AnimatedPillDotsView extends View {

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private int count = 0;
    private float animatedIndex = 0f;
    private ValueAnimator animator;
    private final int activeColor;
    private final int inactiveColor;
    private final float dotSize;
    private final float pillWidth;
    private final float spacing;
    private final float verticalPadPx;

    public AnimatedPillDotsView(@NonNull Context context) {
        this(context, null);
    }

    public AnimatedPillDotsView(@NonNull Context context, @Nullable AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public AnimatedPillDotsView(@NonNull Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        float d = context.getResources().getDisplayMetrics().density;
        dotSize = 6f * d;
        pillWidth = 20f * d;
        spacing = 6f * d;
        verticalPadPx = 4f * d;
        activeColor = ContextCompat.getColor(context, R.color.brand_orange);
        inactiveColor = ContextCompat.getColor(context, R.color.border_light);
    }

    public void setCount(int count) {
        this.count = Math.max(0, count);
        if (animatedIndex >= this.count) {
            animatedIndex = Math.max(0f, this.count - 1f);
        }
        setVisibility(this.count > 1 ? VISIBLE : GONE);
        requestLayout();
        invalidate();
    }

    public void setSelectedIndex(int index) {
        if (count <= 0) return;
        float target = Math.max(0, Math.min(index, count - 1));
        if (animator != null) {
            animator.cancel();
            animator = null;
        }
        if (!MotionKit.isMotionEnabled()) {
            animatedIndex = target;
            invalidate();
            return;
        }
        animator = ValueAnimator.ofFloat(animatedIndex, target);
        animator.setDuration(220L);
        animator.setInterpolator(new FastOutSlowInInterpolator());
        animator.addUpdateListener(anim -> {
            animatedIndex = (float) anim.getAnimatedValue();
            invalidate();
        });
        animator.start();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int desiredW = count <= 0 ? 0 : Math.round(pillWidth + (count - 1) * (dotSize + spacing) + getPaddingLeft() + getPaddingRight());
        int desiredH = Math.round(dotSize + verticalPadPx + getPaddingTop() + getPaddingBottom());
        setMeasuredDimension(resolveSize(desiredW, widthMeasureSpec), resolveSize(desiredH, heightMeasureSpec));
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        super.onDraw(canvas);
        if (count <= 1) return;

        float totalW = pillWidth + (count - 1) * (dotSize + spacing);
        float contentW = Math.max(0f, getWidth() - getPaddingLeft() - getPaddingRight());
        float contentH = Math.max(0f, getHeight() - getPaddingTop() - getPaddingBottom());
        float x = getPaddingLeft() + (contentW - totalW) * 0.5f;
        float cy = getPaddingTop() + contentH * 0.5f;
        float radius = dotSize * 0.5f;

        for (int i = 0; i < count; i++) {
            float dist = Math.min(1f, Math.abs(animatedIndex - i));
            float w = dotSize + (pillWidth - dotSize) * (1f - dist);
            paint.setColor(dist < 0.5f ? activeColor : inactiveColor);
            rect.set(x, cy - radius, x + w, cy + radius);
            canvas.drawRoundRect(rect, radius, radius, paint);
            x += w + spacing;
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        if (animator != null) {
            animator.cancel();
            animator = null;
        }
        super.onDetachedFromWindow();
    }
}
