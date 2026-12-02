package com.mayanhvietnam.app.ui.common;

import android.app.Dialog;
import android.graphics.Color;
import android.os.Build;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.mayanhvietnam.app.R;

/**
 * Centralized Edge-to-Edge and WindowInsets helper for API 24–36.
 * Never consumes insets globally so sibling headers, scrollables, and bottom bars
 * each receive accurate systemBars, displayCutout, and IME insets.
 */
public final class EdgeToEdgeHelper {

    private static final int SCRIM_NAV_BAR_PRE_O = 0x66000000;

    private EdgeToEdgeHelper() {}

    /**
     * Enables edge-to-edge layout on an Activity with light-surface dark system bar icons.
     */
    public static void enable(@NonNull AppCompatActivity activity) {
        enable(activity, true, true);
    }

    /**
     * Enables edge-to-edge layout on an Activity with explicit status and navigation bar icon contrast.
     */
    public static void enable(
            @NonNull AppCompatActivity activity,
            boolean lightStatusBarIcons,
            boolean lightNavBarIcons
    ) {
        configureWindow(activity.getWindow(), lightStatusBarIcons, lightNavBarIcons);
    }

    /**
     * Configures transparent system bars and contrast flags for an Activity or Dialog window.
     */
    public static void configureWindow(
            @Nullable Window window,
            boolean lightStatusBarIcons,
            boolean lightNavBarIcons
    ) {
        if (window == null) return;
        WindowCompat.setDecorFitsSystemWindows(window, false);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P
                && Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            WindowManager.LayoutParams lp = window.getAttributes();
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                lp.layoutInDisplayCutoutMode =
                        WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
            } else {
                lp.layoutInDisplayCutoutMode =
                        WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            }
            window.setAttributes(lp);
        }

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            applyLegacyBarColors(window, lightNavBarIcons);
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) {
                disableLegacyStatusBarContrast(window);
            }
            window.setNavigationBarContrastEnforced(false);
        }

        WindowInsetsControllerCompat controller =
                WindowCompat.getInsetsController(window, window.getDecorView());
        if (controller != null) {
            controller.setAppearanceLightStatusBars(lightStatusBarIcons);
            controller.setAppearanceLightNavigationBars(lightNavBarIcons);
        }
    }

    @SuppressWarnings("deprecation")
    private static void disableLegacyStatusBarContrast(@NonNull Window window) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.setStatusBarContrastEnforced(false);
        }
    }

    @SuppressWarnings("deprecation")
    private static void applyLegacyBarColors(@NonNull Window window, boolean lightNavBarIcons) {
        window.setStatusBarColor(Color.TRANSPARENT);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            window.setNavigationBarColor(Color.TRANSPARENT);
        } else {
            window.setNavigationBarColor(lightNavBarIcons ? SCRIM_NAV_BAR_PRE_O : Color.TRANSPARENT);
        }
    }

    /**
     * Sizes a dedicated top status-bar scrim/spacer view to the exact top systemBar/cutout inset.
     * Ideal above a CoordinatorLayout with a collapsible AppBarLayout so scrolling children
     * clip cleanly beneath the status bar without bleeding behind status bar icons.
     */
    public static void applyStatusBarSpacerInsets(@Nullable View spacerView) {
        if (spacerView == null) return;
        ViewCompat.setOnApplyWindowInsetsListener(spacerView, (v, windowInsets) -> {
            Insets insets = windowInsets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout()
            );
            ViewGroup.LayoutParams lp = v.getLayoutParams();
            if (lp != null && lp.height != insets.top) {
                lp.height = insets.top;
                v.setLayoutParams(lp);
            }
            return windowInsets;
        });
        requestApplyInsetsWhenAttached(spacerView);
    }

    /**
     * Reserves the status bar/cutout area above a header without shrinking its controls.
     * Fixed-height headers grow by the top inset; wrap-content headers grow through padding.
     */
    public static void applyHeaderInsets(@Nullable View headerView) {
        if (headerView == null) return;
        final int[] initial = getOrRecordInitialPadding(headerView);
        final int initialHeight = getOrRecordInitialHeight(headerView);
        ViewCompat.setOnApplyWindowInsetsListener(headerView, (v, windowInsets) -> {
            Insets insets = windowInsets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout()
            );
            v.setPadding(
                    initial[0] + insets.left,
                    initial[1] + insets.top,
                    initial[2] + insets.right,
                    initial[3]
            );
            ViewGroup.LayoutParams layoutParams = v.getLayoutParams();
            if (initialHeight > 0 && layoutParams != null
                    && layoutParams.height == initialHeight + insets.top) {
                return windowInsets;
            }
            if (initialHeight > 0 && layoutParams != null) {
                layoutParams.height = initialHeight + insets.top;
                v.setLayoutParams(layoutParams);
            }
            return windowInsets;
        });
        requestApplyInsetsWhenAttached(headerView);
    }

    /**
     * Extends bottom/horizontal padding of a bottom navigation bar or sticky CTA bar
     * while preserving its initial XML padding.
     */
    public static void applyBottomBarInsets(@Nullable View bottomView) {
        if (bottomView == null) return;
        final int[] initial = getOrRecordInitialPadding(bottomView);
        ViewCompat.setOnApplyWindowInsetsListener(bottomView, (v, windowInsets) -> {
            Insets insets = windowInsets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout()
            );
            v.setPadding(
                    initial[0] + insets.left,
                    initial[1],
                    initial[2] + insets.right,
                    initial[3] + insets.bottom
            );
            return windowInsets;
        });
        requestApplyInsetsWhenAttached(bottomView);
    }

    /**
     * Extends bottom/horizontal margins of a floating view above the navigation bar.
     */
    public static void applyBottomMarginInsets(@Nullable View view) {
        if (view == null) return;
        if (!(view.getLayoutParams() instanceof ViewGroup.MarginLayoutParams)) {
            applyBottomBarInsets(view);
            return;
        }
        final int[] initial = getOrRecordInitialMargin(view);
        ViewCompat.setOnApplyWindowInsetsListener(view, (v, windowInsets) -> {
            Insets insets = windowInsets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout()
            );
            ViewGroup.LayoutParams rawLp = v.getLayoutParams();
            if (rawLp instanceof ViewGroup.MarginLayoutParams) {
                ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) rawLp;
                lp.leftMargin = initial[0] + insets.left;
                lp.topMargin = initial[1];
                lp.rightMargin = initial[2] + insets.right;
                lp.bottomMargin = initial[3] + insets.bottom;
                v.setLayoutParams(lp);
            }
            return windowInsets;
        });
        requestApplyInsetsWhenAttached(view);
    }

    /**
     * Extends bottom/horizontal padding of a bottom overlay so its background fills behind the
     * gesture/navigation bar, and reserves equivalent space + horizontal cutout padding on contentView.
     */
    public static void applyBottomOverlayInsets(
            @Nullable View overlay,
            @Nullable View contentView
    ) {
        applyBottomBarInsets(overlay);
        if (contentView == null) {
            return;
        }
        final int[] initialPadding = getOrRecordInitialPadding(contentView);
        final boolean hasMargins = contentView.getLayoutParams() instanceof ViewGroup.MarginLayoutParams;
        final int[] initialMargin = hasMargins ? getOrRecordInitialMargin(contentView) : null;
        if (contentView instanceof ViewGroup) {
            ((ViewGroup) contentView).setClipToPadding(false);
        }
        ViewCompat.setOnApplyWindowInsetsListener(contentView, (v, windowInsets) -> {
            Insets insets = windowInsets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout()
            );
            v.setPadding(
                    initialPadding[0] + insets.left,
                    initialPadding[1],
                    initialPadding[2] + insets.right,
                    initialPadding[3]
            );
            if (initialMargin != null && v.getLayoutParams() instanceof ViewGroup.MarginLayoutParams) {
                ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) v.getLayoutParams();
                int targetBottom = initialMargin[3] + insets.bottom;
                if (lp.bottomMargin != targetBottom) {
                    lp.bottomMargin = targetBottom;
                    v.setLayoutParams(lp);
                }
            }
            return windowInsets;
        });
        requestApplyInsetsWhenAttached(contentView);
    }

    /**
     * Applies horizontal system-bar & display-cutout padding (useful in landscape for tab Fragments).
     */
    public static void applyHorizontalCutoutInsets(@Nullable View view) {
        if (view == null) return;
        if (view instanceof ViewGroup) {
            ((ViewGroup) view).setClipToPadding(false);
        }
        final int[] initial = getOrRecordInitialPadding(view);
        ViewCompat.setOnApplyWindowInsetsListener(view, (v, windowInsets) -> {
            Insets insets = windowInsets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout()
            );
            v.setPadding(
                    initial[0] + insets.left,
                    initial[1],
                    initial[2] + insets.right,
                    initial[3]
            );
            return windowInsets;
        });
        requestApplyInsetsWhenAttached(view);
    }

    /**
     * Applies horizontal cutout insets + extra IME bottom padding above a sibling sticky bottom bar
     * (avoids double bottom spacing when IME is closed while keeping inputs scrollable above IME).
     */
    public static void applyScrollableAboveBottomBarInsets(@Nullable View scrollView) {
        if (scrollView == null) return;
        if (scrollView instanceof ViewGroup) {
            ((ViewGroup) scrollView).setClipToPadding(false);
        }
        final int[] initial = getOrRecordInitialPadding(scrollView);
        ViewCompat.setOnApplyWindowInsetsListener(scrollView, (v, windowInsets) -> {
            Insets bars = windowInsets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout()
            );
            Insets ime = windowInsets.getInsets(WindowInsetsCompat.Type.ime());
            int extraImeBottom = Math.max(0, ime.bottom - bars.bottom);
            v.setPadding(
                    initial[0] + bars.left,
                    initial[1],
                    initial[2] + bars.right,
                    initial[3] + extraImeBottom
            );
            return windowInsets;
        });
        requestApplyInsetsWhenAttached(scrollView);
    }

    /**
     * Applies non-clipping bottom & horizontal system bar/cutout padding to a scrollable container.
     */
    public static void applyScrollableInsets(@Nullable View scrollOrRecyclerView) {
        applyScrollableInsets(scrollOrRecyclerView, false);
    }

    /**
     * Applies non-clipping bottom & horizontal insets (optionally including IME) to a scrollable container.
     */
    public static void applyScrollableInsets(@Nullable View scrollOrRecyclerView, boolean includeIme) {
        if (scrollOrRecyclerView == null) return;
        if (scrollOrRecyclerView instanceof ViewGroup) {
            ((ViewGroup) scrollOrRecyclerView).setClipToPadding(false);
        }
        final int[] initial = getOrRecordInitialPadding(scrollOrRecyclerView);
        ViewCompat.setOnApplyWindowInsetsListener(scrollOrRecyclerView, (v, windowInsets) -> {
            int mask = WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout();
            if (includeIme) {
                mask |= WindowInsetsCompat.Type.ime();
            }
            Insets insets = windowInsets.getInsets(mask);
            v.setPadding(
                    initial[0] + insets.left,
                    initial[1],
                    initial[2] + insets.right,
                    initial[3] + insets.bottom
            );
            return windowInsets;
        });
        requestApplyInsetsWhenAttached(scrollOrRecyclerView);
    }

    /**
     * Applies safe insets on a root view (top/horizontal and optionally bottom/IME).
     */
    public static void applyRootSafeInsets(
            @Nullable View rootView,
            boolean includeBottom,
            boolean includeIme
    ) {
        if (rootView == null) return;
        final int[] initial = getOrRecordInitialPadding(rootView);
        ViewCompat.setOnApplyWindowInsetsListener(rootView, (v, windowInsets) -> {
            int mask = WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout();
            if (includeIme) {
                mask |= WindowInsetsCompat.Type.ime();
            }
            Insets insets = windowInsets.getInsets(mask);
            v.setPadding(
                    initial[0] + insets.left,
                    initial[1] + insets.top,
                    initial[2] + insets.right,
                    includeBottom ? (initial[3] + insets.bottom) : initial[3]
            );
            return windowInsets;
        });
        requestApplyInsetsWhenAttached(rootView);
    }

    /**
     * Applies edge-to-edge and system bar/IME insets on a Dialog or BottomSheetDialog.
     */
    public static void applyDialogInsets(
            @Nullable Dialog dialog,
            @Nullable View rootView,
            @Nullable View scrollableOrBottomView
    ) {
        applyDialogInsets(dialog, rootView, scrollableOrBottomView, false);
    }

    /**
     * Applies edge-to-edge and system bar/IME insets on a Dialog or BottomSheetDialog,
     * supporting light or fullscreen-dark bar icons.
     */
    public static void applyDialogInsets(
            @Nullable Dialog dialog,
            @Nullable View rootView,
            @Nullable View scrollableOrBottomView,
            boolean isFullscreenDark
    ) {
        if (dialog == null) return;
        boolean isBottomSheet = dialog instanceof BottomSheetDialog;
        configureWindow(dialog.getWindow(), !isFullscreenDark, !isFullscreenDark);

        if (isBottomSheet) {
            if (scrollableOrBottomView != null) {
                applyScrollableInsets(scrollableOrBottomView, true);
            }
            if (rootView != null && rootView != scrollableOrBottomView) {
                final int[] initial = getOrRecordInitialPadding(rootView);
                final boolean handleBottomOnRoot = (scrollableOrBottomView == null);
                ViewCompat.setOnApplyWindowInsetsListener(rootView, (v, windowInsets) -> {
                    int mask = WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout();
                    if (handleBottomOnRoot) {
                        mask |= WindowInsetsCompat.Type.ime();
                    }
                    Insets insets = windowInsets.getInsets(mask);
                    v.setPadding(
                            initial[0] + insets.left,
                            initial[1],
                            initial[2] + insets.right,
                            handleBottomOnRoot ? (initial[3] + insets.bottom) : initial[3]
                    );
                    return windowInsets;
                });
                requestApplyInsetsWhenAttached(rootView);
            }
        } else {
            if (rootView != null) {
                boolean handleBottomOnRoot = (scrollableOrBottomView == null || rootView == scrollableOrBottomView);
                applyRootSafeInsets(rootView, handleBottomOnRoot, handleBottomOnRoot);
            }
            if (scrollableOrBottomView != null && scrollableOrBottomView != rootView) {
                applyScrollableInsets(scrollableOrBottomView, true);
            }
        }
    }

    private static int[] getOrRecordInitialPadding(@NonNull View view) {
        Object tag = view.getTag(R.id.tag_insets_initial_padding);
        if (tag instanceof int[] && ((int[]) tag).length == 4) {
            return (int[]) tag;
        }
        int left = view.getPaddingLeft();
        int right = view.getPaddingRight();
        if (left == 0 && right == 0) {
            int start = view.getPaddingStart();
            int end = view.getPaddingEnd();
            if (start != 0 || end != 0) {
                boolean isRtl = view.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL;
                left = isRtl ? end : start;
                right = isRtl ? start : end;
            }
        }
        int[] initial = new int[]{
                left,
                view.getPaddingTop(),
                right,
                view.getPaddingBottom()
        };
        view.setTag(R.id.tag_insets_initial_padding, initial);
        return initial;
    }

    private static int[] getOrRecordInitialMargin(@NonNull View view) {
        Object tag = view.getTag(R.id.tag_insets_initial_margin);
        if (tag instanceof int[] && ((int[]) tag).length == 4) {
            return (int[]) tag;
        }
        ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) view.getLayoutParams();
        int[] initial = new int[]{
                lp.leftMargin,
                lp.topMargin,
                lp.rightMargin,
                lp.bottomMargin
        };
        view.setTag(R.id.tag_insets_initial_margin, initial);
        return initial;
    }

    private static int getOrRecordInitialHeight(@NonNull View view) {
        Object tag = view.getTag(R.id.tag_insets_initial_height);
        if (tag instanceof Integer) return (Integer) tag;
        ViewGroup.LayoutParams layoutParams = view.getLayoutParams();
        int initialHeight = layoutParams != null ? layoutParams.height : ViewGroup.LayoutParams.WRAP_CONTENT;
        view.setTag(R.id.tag_insets_initial_height, initialHeight);
        return initialHeight;
    }

    private static void requestApplyInsetsWhenAttached(@NonNull View view) {
        if (view.isAttachedToWindow()) {
            ViewCompat.requestApplyInsets(view);
        } else {
            view.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
                @Override
                public void onViewAttachedToWindow(@NonNull View v) {
                    v.removeOnAttachStateChangeListener(this);
                    ViewCompat.requestApplyInsets(v);
                }

                @Override
                public void onViewDetachedFromWindow(@NonNull View v) {
                }
            });
        }
    }
}
