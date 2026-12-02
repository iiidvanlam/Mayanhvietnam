package com.mayanhvietnam.app.ui.animation;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.HapticFeedbackConstants;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.AppCompatImageButton;
import androidx.core.content.ContextCompat;

import com.mayanhvietnam.app.R;

/**
 * Animated wishlist heart button with scale spring + 6-dot particle ring burst.
 */
public class FavoriteBurstButton extends AppCompatImageButton {

    private static final int PARTICLE_COUNT = 6;
    private final Paint ringPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int crimsonColor;
    private int orangeColor;
    private float density;
    private ValueAnimator burstAnimator;
    private float burstProgress = 0f;
    private boolean showParticles = false;

    public FavoriteBurstButton(@NonNull Context context) {
        super(context);
        init();
    }

    public FavoriteBurstButton(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public FavoriteBurstButton(@NonNull Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        density = getResources().getDisplayMetrics().density;
        crimsonColor = ContextCompat.getColor(getContext(), R.color.brand_orange_dark);
        orangeColor = ContextCompat.getColor(getContext(), R.color.brand_orange_light);
        ringPaint.setStyle(Paint.Style.STROKE);
        ringPaint.setColor(crimsonColor);
        dotPaint.setStyle(Paint.Style.FILL);
    }

    public void playBurst(boolean liked) {
        performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK);
        if (!MotionKit.isMotionEnabled()) {
            return;
        }

        animate().cancel();
        setScaleX(0.72f);
        setScaleY(0.72f);
        animate()
                .scaleX(1.0f)
                .scaleY(1.0f)
                .setDuration(liked ? 320L : 200L)
                .setInterpolator(new OvershootInterpolator(liked ? 2.8f : 1.6f))
                .start();

        if (!liked) {
            stopBurstAnimator();
            return;
        }

        stopBurstAnimator();
        showParticles = true;
        burstAnimator = ValueAnimator.ofFloat(0f, 1f);
        burstAnimator.setDuration(380L);
        burstAnimator.setInterpolator(new DecelerateInterpolator());
        burstAnimator.addUpdateListener(anim -> {
            burstProgress = (float) anim.getAnimatedValue();
            invalidate();
        });
        burstAnimator.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(@NonNull Animator animation) {
                showParticles = false;
                burstProgress = 0f;
                invalidate();
            }

            @Override
            public void onAnimationCancel(@NonNull Animator animation) {
                showParticles = false;
                burstProgress = 0f;
            }
        });
        burstAnimator.start();
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        if (showParticles && burstProgress > 0f) {
            float cx = getWidth() * 0.5f;
            float cy = getHeight() * 0.5f;
            float maxR = Math.min(getWidth(), getHeight()) * 0.48f;
            float alphaFactor = Math.max(0f, 1f - burstProgress);

            int ringAlpha = Math.round(alphaFactor * 160);
            ringPaint.setAlpha(ringAlpha);
            ringPaint.setStrokeWidth(Math.max(1.5f, (1f - burstProgress) * 4f));
            canvas.drawCircle(cx, cy, maxR * (0.35f + 0.6f * burstProgress), ringPaint);

            float dotRadius = Math.max(1.2f, (1f - burstProgress * 0.7f) * (density * 2.2f));
            float travelR = maxR * (0.45f + 0.52f * burstProgress);

            for (int i = 0; i < PARTICLE_COUNT; i++) {
                double angle = Math.toRadians((360.0 / PARTICLE_COUNT) * i - 30.0);
                float px = cx + (float) Math.cos(angle) * travelR;
                float py = cy + (float) Math.sin(angle) * travelR;
                dotPaint.setColor(i % 2 == 0 ? crimsonColor : orangeColor);
                dotPaint.setAlpha(Math.round(alphaFactor * 255));
                canvas.drawCircle(px, py, dotRadius, dotPaint);
            }
        }
        super.onDraw(canvas);
    }

    @Override
    protected void onDetachedFromWindow() {
        animate().cancel();
        stopBurstAnimator();
        super.onDetachedFromWindow();
    }

    private void stopBurstAnimator() {
        if (burstAnimator != null) {
            burstAnimator.cancel();
            burstAnimator = null;
        }
        showParticles = false;
    }
}
