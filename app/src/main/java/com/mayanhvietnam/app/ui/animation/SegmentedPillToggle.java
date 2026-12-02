package com.mayanhvietnam.app.ui.animation;

import android.animation.ArgbEvaluator;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.interpolator.view.animation.FastOutSlowInInterpolator;

import com.mayanhvietnam.app.R;

/**
 * Pure-Java 2-option sliding pill segmented toggle.
 */
public class SegmentedPillToggle extends FrameLayout {

    public interface OnOptionSelectedListener {
        void onOptionSelected(int index);
    }

    private final View thumbView;
    private final TextView tvLeft;
    private final TextView tvRight;
    private final ArgbEvaluator argbEvaluator = new ArgbEvaluator();
    private ValueAnimator colorAnimator;
    private OnOptionSelectedListener listener;
    private int selectedIndex = 0;
    private int lastInnerWidth = -1;
    private final int colorSelectedText;
    private final int colorUnselectedText;

    public SegmentedPillToggle(@NonNull Context context) {
        this(context, null);
    }

    public SegmentedPillToggle(@NonNull Context context, @Nullable AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public SegmentedPillToggle(@NonNull Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        float d = context.getResources().getDisplayMetrics().density;
        int pad = Math.round(3 * d);
        setPadding(pad, pad, pad, pad);

        colorSelectedText = ContextCompat.getColor(context, R.color.text_on_primary);
        colorUnselectedText = ContextCompat.getColor(context, R.color.text_secondary);

        GradientDrawable trackBg = new GradientDrawable();
        trackBg.setColor(ContextCompat.getColor(context, R.color.surface_subtle));
        trackBg.setCornerRadius(20 * d);
        setBackground(trackBg);

        thumbView = new View(context);
        GradientDrawable thumbBg = new GradientDrawable();
        thumbBg.setColor(ContextCompat.getColor(context, R.color.brand_orange));
        thumbBg.setCornerRadius(17 * d);
        thumbView.setBackground(thumbBg);
        thumbView.setElevation(2 * d);
        addView(thumbView, new LayoutParams(0, LayoutParams.MATCH_PARENT));

        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setElevation(4 * d);
        addView(row, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        tvLeft = createLabel(context, context.getString(R.string.tab_new_goods), true);
        tvRight = createLabel(context, context.getString(R.string.tab_used_goods), false);

        LinearLayout.LayoutParams leftLp = new LinearLayout.LayoutParams(0, LayoutParams.MATCH_PARENT, 1f);
        LinearLayout.LayoutParams rightLp = new LinearLayout.LayoutParams(0, LayoutParams.MATCH_PARENT, 1f);
        row.addView(tvLeft, leftLp);
        row.addView(tvRight, rightLp);

        tvLeft.setOnClickListener(v -> selectFromUser(0));
        tvRight.setOnClickListener(v -> selectFromUser(1));
    }

    private TextView createLabel(Context context, String text, boolean selected) {
        TextView tv = new TextView(context);
        tv.setText(text);
        tv.setGravity(Gravity.CENTER);
        tv.setTextSize(12.5f);
        tv.setTypeface(null, Typeface.BOLD);
        tv.setTextColor(selected ? colorSelectedText : colorUnselectedText);
        return tv;
    }

    public void setOptions(@NonNull String leftLabel, @NonNull String rightLabel) {
        tvLeft.setText(leftLabel);
        tvRight.setText(rightLabel);
    }

    public void setOnOptionSelectedListener(@Nullable OnOptionSelectedListener listener) {
        this.listener = listener;
    }

    public int getSelectedIndex() {
        return selectedIndex;
    }

    public void setSelectedIndex(int index, boolean animate) {
        int clamped = index == 1 ? 1 : 0;
        selectedIndex = clamped;
        updateVisualState(animate);
    }

    private void selectFromUser(int index) {
        if (selectedIndex == index) return;
        selectedIndex = index;
        updateVisualState(true);
        if (listener != null) {
            listener.onOptionSelected(index);
        }
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int measuredW = MeasureSpec.getSize(widthMeasureSpec);
        if (measuredW > 0) {
            int innerW = Math.max(0, measuredW - getPaddingLeft() - getPaddingRight());
            int halfW = innerW / 2;
            LayoutParams lp = (LayoutParams) thumbView.getLayoutParams();
            if (lp.width != halfW) {
                lp.width = halfW;
            }
        }
        super.onMeasure(widthMeasureSpec, heightMeasureSpec);
    }

    @Override
    protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        super.onLayout(changed, left, top, right, bottom);
        int innerW = Math.max(0, (right - left) - getPaddingLeft() - getPaddingRight());
        int halfW = innerW / 2;
        if (innerW != lastInnerWidth) {
            lastInnerWidth = innerW;
            thumbView.setTranslationX(selectedIndex == 1 ? halfW : 0f);
        }
    }

    private void updateVisualState(boolean animate) {
        int innerW = Math.max(0, getWidth() - getPaddingLeft() - getPaddingRight());
        float targetX = selectedIndex == 1 ? (innerW / 2f) : 0f;

        if (!animate || !MotionKit.isMotionEnabled() || getWidth() == 0) {
            if (colorAnimator != null) {
                colorAnimator.cancel();
                colorAnimator = null;
            }
            thumbView.animate().cancel();
            thumbView.setTranslationX(targetX);
            tvLeft.setTextColor(selectedIndex == 0 ? colorSelectedText : colorUnselectedText);
            tvRight.setTextColor(selectedIndex == 1 ? colorSelectedText : colorUnselectedText);
            return;
        }

        thumbView.animate().cancel();
        thumbView.animate()
                .translationX(targetX)
                .setDuration(220L)
                .setInterpolator(new FastOutSlowInInterpolator())
                .start();

        if (colorAnimator != null) {
            colorAnimator.cancel();
        }
        colorAnimator = ValueAnimator.ofFloat(0f, 1f);
        colorAnimator.setDuration(200L);
        int leftStart = tvLeft.getCurrentTextColor();
        int rightStart = tvRight.getCurrentTextColor();
        int leftEnd = selectedIndex == 0 ? colorSelectedText : colorUnselectedText;
        int rightEnd = selectedIndex == 1 ? colorSelectedText : colorUnselectedText;
        colorAnimator.addUpdateListener(anim -> {
            float f = (float) anim.getAnimatedValue();
            tvLeft.setTextColor((int) argbEvaluator.evaluate(f, leftStart, leftEnd));
            tvRight.setTextColor((int) argbEvaluator.evaluate(f, rightStart, rightEnd));
        });
        colorAnimator.start();
    }

    @Override
    protected void onDetachedFromWindow() {
        thumbView.animate().cancel();
        if (colorAnimator != null) {
            colorAnimator.cancel();
            colorAnimator = null;
        }
        super.onDetachedFromWindow();
    }
}
