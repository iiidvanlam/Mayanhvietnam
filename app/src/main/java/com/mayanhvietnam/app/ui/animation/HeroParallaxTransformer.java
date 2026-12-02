package com.mayanhvietnam.app.ui.animation;

import android.view.View;

import androidx.annotation.NonNull;
import androidx.viewpager2.widget.ViewPager2;

import com.mayanhvietnam.app.R;

/**
 * Depth scale + product-cutout parallax transformer for ViewPager2 Hero Banner.
 */
public class HeroParallaxTransformer implements ViewPager2.PageTransformer {

    @Override
    public void transformPage(@NonNull View page, float position) {
        View heroImg = page.findViewById(R.id.iv_hero_product);
        if (position < -1f || position > 1f) {
            page.setAlpha(0.82f);
            page.setScaleY(0.93f);
            if (heroImg != null) {
                heroImg.setTranslationX(0f);
            }
            return;
        }
        float absPos = Math.abs(position);
        float scale = 1f - 0.06f * absPos;
        page.setScaleY(scale);
        page.setAlpha(1f - 0.18f * absPos);

        if (heroImg != null) {
            float parallaxPx = position * (-24f * page.getResources().getDisplayMetrics().density);
            heroImg.setTranslationX(parallaxPx);
        }
    }
}
