package com.mayanhvietnam.app.ui.main;

import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.os.Looper;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.fragment.app.FragmentTransaction;
import com.google.android.material.badge.BadgeDrawable;
import com.mayanhvietnam.app.R;
import com.mayanhvietnam.app.data.local.SessionManager;
import com.mayanhvietnam.app.data.model.CartItem;
import com.mayanhvietnam.app.data.repository.ProductRepository;
import com.mayanhvietnam.app.databinding.ActivityMainBinding;
import com.mayanhvietnam.app.ui.account.AccountFragment;
import com.mayanhvietnam.app.ui.animation.MotionKit;
import com.mayanhvietnam.app.ui.cart.CartFragment;
import com.mayanhvietnam.app.ui.catalog.CatalogFragment;
import com.mayanhvietnam.app.ui.common.CompareBottomSheetDialog;
import com.mayanhvietnam.app.ui.common.MainNavigationHost;
import com.mayanhvietnam.app.ui.common.NavConstants;
import com.mayanhvietnam.app.ui.common.EdgeToEdgeHelper;
import com.mayanhvietnam.app.ui.home.HomeFragment;
import java.util.List;

public class MainActivity extends AppCompatActivity implements MainNavigationHost {

    private static final String STATE_ACTIVE_TAB = "state_active_tab";
    private static final String TAG_HOME = "tab_0";
    private static final String TAG_CATALOG = "tab_1";
    private static final String TAG_CART = "tab_2";
    private static final String TAG_ACCOUNT = "tab_3";

    private ActivityMainBinding binding;
    private SessionManager sessionManager;

    private HomeFragment homeFragment;
    private CatalogFragment catalogFragment;
    private CartFragment cartFragment;
    private AccountFragment accountFragment;

    private int activeTab = NavConstants.TAB_HOME;
    private boolean suppressNavListener = false;
    private ProductRepository productRepository;

    private final OnBackPressedCallback nonHomeBackCallback = new OnBackPressedCallback(false) {
        @Override
        public void handleOnBackPressed() {
            selectTab(NavConstants.TAB_HOME);
        }
    };

    private final SessionManager.CartChangeListener cartChangeListener = items -> {
        if (isFinishing() || isDestroyed()) return;
        if (Looper.myLooper() == Looper.getMainLooper()) {
            updateCartBadge(items);
        } else {
            runOnUiThread(() -> {
                if (!isFinishing() && !isDestroyed()) {
                    updateCartBadge(items);
                }
            });
        }
    };

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        setTheme(R.style.Theme_MayAnhVietNam);
        super.onCreate(savedInstanceState);
        EdgeToEdgeHelper.enable(this, false, true);
        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        EdgeToEdgeHelper.applyBottomBarInsets(binding.bottomNav);

        sessionManager = SessionManager.getInstance(this);
        productRepository = new ProductRepository(this);
        getOnBackPressedDispatcher().addCallback(this, nonHomeBackCallback);
        getSupportFragmentManager().setFragmentResultListener(
                CompareBottomSheetDialog.REQUEST_KEY_CHANGED, this, (k, b) -> refreshCompareBar());
        setupBottomNavColors();
        setupCompareBarActions();

        if (savedInstanceState != null) {
            activeTab = savedInstanceState.getInt(STATE_ACTIVE_TAB, NavConstants.TAB_HOME);
        }

        initFragments(savedInstanceState == null);
        nonHomeBackCallback.setEnabled(activeTab != NavConstants.TAB_HOME);
        setupBottomNavigation();
        handleOpenTabIntent(getIntent());
    }

    private void setupCompareBarActions() {
        View.OnClickListener openCompare = v ->
                CompareBottomSheetDialog.show(getSupportFragmentManager(), this::refreshCompareBar);
        binding.cardCompareBar.setOnClickListener(openCompare);
        binding.btnOpenCompareBar.setOnClickListener(openCompare);
        binding.btnDismissCompareBar.setOnClickListener(v -> {
            sessionManager.clearCompareProducts();
            refreshCompareBar();
        });
    }

    public void refreshCompareBar() {
        if (binding == null || sessionManager == null) return;
        List<Long> compareIds = sessionManager.getCompareProductIds();
        if (compareIds.isEmpty() || activeTab == NavConstants.TAB_CART) {
            binding.cardCompareBar.setVisibility(View.GONE);
        } else {
            binding.tvCompareBarSummary.setText(getString(
                    R.string.compare_bar_summary, compareIds.size(), SessionManager.MAX_COMPARE_ITEMS));
            binding.cardCompareBar.setVisibility(View.VISIBLE);
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleOpenTabIntent(intent);
    }

    @Override
    protected void onStart() {
        super.onStart();
        sessionManager.addCartChangeListener(cartChangeListener);
        updateCartBadge(sessionManager.getCartItems());
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshCompareBar();
        if (sessionManager.isLoggedIn() && productRepository != null) {
            productRepository.syncCloudWishlist(null);
        }
    }

    @Override
    protected void onStop() {
        sessionManager.removeCartChangeListener(cartChangeListener);
        super.onStop();
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(STATE_ACTIVE_TAB, activeTab);
    }

    private void setupBottomNavColors() {
        int[][] states = new int[][]{
                new int[]{android.R.attr.state_checked},
                new int[]{}
        };
        int[] colors = new int[]{
                ContextCompat.getColor(this, R.color.brand_orange),
                ContextCompat.getColor(this, R.color.text_secondary)
        };
        ColorStateList tint = new ColorStateList(states, colors);
        binding.bottomNav.setItemIconTintList(tint);
        binding.bottomNav.setItemTextColor(tint);
    }

    private void initFragments(boolean freshCreate) {
        FragmentManager fm = getSupportFragmentManager();
        if (freshCreate) {
            homeFragment = new HomeFragment();
            catalogFragment = new CatalogFragment();
            cartFragment = new CartFragment();
            accountFragment = new AccountFragment();

            fm.beginTransaction()
                    .add(R.id.fragment_container, homeFragment, TAG_HOME)
                    .add(R.id.fragment_container, catalogFragment, TAG_CATALOG)
                    .hide(catalogFragment)
                    .add(R.id.fragment_container, cartFragment, TAG_CART)
                    .hide(cartFragment)
                    .add(R.id.fragment_container, accountFragment, TAG_ACCOUNT)
                    .hide(accountFragment)
                    .commitNow();
        } else {
            Fragment f0 = fm.findFragmentByTag(TAG_HOME);
            Fragment f1 = fm.findFragmentByTag(TAG_CATALOG);
            Fragment f2 = fm.findFragmentByTag(TAG_CART);
            Fragment f3 = fm.findFragmentByTag(TAG_ACCOUNT);

            homeFragment = f0 instanceof HomeFragment ? (HomeFragment) f0 : new HomeFragment();
            catalogFragment = f1 instanceof CatalogFragment ? (CatalogFragment) f1 : new CatalogFragment();
            cartFragment = f2 instanceof CartFragment ? (CartFragment) f2 : new CartFragment();
            accountFragment = f3 instanceof AccountFragment ? (AccountFragment) f3 : new AccountFragment();

            FragmentTransaction ft = fm.beginTransaction();
            if (f0 == null) ft.add(R.id.fragment_container, homeFragment, TAG_HOME);
            if (f1 == null) ft.add(R.id.fragment_container, catalogFragment, TAG_CATALOG);
            if (f2 == null) ft.add(R.id.fragment_container, cartFragment, TAG_CART);
            if (f3 == null) ft.add(R.id.fragment_container, accountFragment, TAG_ACCOUNT);
            ft.commitNow();

            showTab(activeTab);
        }
    }

    private void setupBottomNavigation() {
        binding.bottomNav.setOnItemSelectedListener(item -> {
            if (suppressNavListener) return true;
            int id = item.getItemId();
            if (id == R.id.nav_home) {
                MotionKit.bounceIcon(binding.bottomNav.findViewById(R.id.nav_home));
                showTab(NavConstants.TAB_HOME);
                return true;
            } else if (id == R.id.nav_catalog) {
                MotionKit.bounceIcon(binding.bottomNav.findViewById(R.id.nav_catalog));
                showTab(NavConstants.TAB_CATALOG);
                return true;
            } else if (id == R.id.nav_cart) {
                MotionKit.bounceIcon(binding.bottomNav.findViewById(R.id.nav_cart));
                showTab(NavConstants.TAB_CART);
                return true;
            } else if (id == R.id.nav_account) {
                MotionKit.bounceIcon(binding.bottomNav.findViewById(R.id.nav_account));
                showTab(NavConstants.TAB_ACCOUNT);
                return true;
            }
            return false;
        });
    }

    private void handleOpenTabIntent(Intent intent) {
        if (intent == null || !intent.hasExtra(NavConstants.EXTRA_OPEN_TAB)) return;
        int requestedTab = intent.getIntExtra(NavConstants.EXTRA_OPEN_TAB, NavConstants.TAB_HOME);
        intent.removeExtra(NavConstants.EXTRA_OPEN_TAB);
        selectTab(requestedTab);
    }

    private void selectTab(int tab) {
        int clampedTab = (tab >= NavConstants.TAB_HOME && tab <= NavConstants.TAB_ACCOUNT)
                ? tab
                : NavConstants.TAB_HOME;
        showTab(clampedTab);

        int menuId;
        switch (clampedTab) {
            case NavConstants.TAB_CATALOG:
                menuId = R.id.nav_catalog;
                break;
            case NavConstants.TAB_CART:
                menuId = R.id.nav_cart;
                break;
            case NavConstants.TAB_ACCOUNT:
                menuId = R.id.nav_account;
                break;
            case NavConstants.TAB_HOME:
            default:
                menuId = R.id.nav_home;
                break;
        }
        if (binding.bottomNav.getSelectedItemId() != menuId) {
            suppressNavListener = true;
            binding.bottomNav.setSelectedItemId(menuId);
            suppressNavListener = false;
        }
    }

    private void showTab(int tab) {
        if (activeTab != tab) {
            hideSoftKeyboard();
        }
        activeTab = tab;
        nonHomeBackCallback.setEnabled(activeTab != NavConstants.TAB_HOME);
        Fragment target = getFragmentForTab(tab);
        FragmentTransaction ft = getSupportFragmentManager().beginTransaction();
        if (MotionKit.isMotionEnabled()) {
            ft.setCustomAnimations(R.anim.fade_in_fast, R.anim.fade_out_fast);
        }
        if (homeFragment != null) {
            if (homeFragment == target) ft.show(homeFragment);
            else ft.hide(homeFragment);
        }
        if (catalogFragment != null) {
            if (catalogFragment == target) ft.show(catalogFragment);
            else ft.hide(catalogFragment);
        }
        if (cartFragment != null) {
            if (cartFragment == target) ft.show(cartFragment);
            else ft.hide(cartFragment);
        }
        if (accountFragment != null) {
            if (accountFragment == target) ft.show(accountFragment);
            else ft.hide(accountFragment);
        }
        ft.commitAllowingStateLoss();
        refreshCompareBar();
    }

    private void hideSoftKeyboard() {
        View focused = getCurrentFocus();
        if (focused != null) {
            InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) {
                imm.hideSoftInputFromWindow(focused.getWindowToken(), 0);
            }
            focused.clearFocus();
        }
    }

    private Fragment getFragmentForTab(int tab) {
        switch (tab) {
            case NavConstants.TAB_CATALOG:
                return catalogFragment;
            case NavConstants.TAB_CART:
                return cartFragment;
            case NavConstants.TAB_ACCOUNT:
                return accountFragment;
            case NavConstants.TAB_HOME:
            default:
                return homeFragment;
        }
    }

    private void updateCartBadge(List<CartItem> items) {
        if (binding == null) return;
        int count = 0;
        if (items != null) {
            for (CartItem item : items) {
                count += item.getQuantity();
            }
        }
        if (count > 0) {
            BadgeDrawable existing = binding.bottomNav.getBadge(R.id.nav_cart);
            int prev = existing != null && existing.hasNumber() ? existing.getNumber() : 0;
            BadgeDrawable badge = binding.bottomNav.getOrCreateBadge(R.id.nav_cart);
            badge.setVisible(true);
            badge.setNumber(count);
            badge.setBackgroundColor(ContextCompat.getColor(this, R.color.brand_orange_dark));
            badge.setBadgeTextColor(ContextCompat.getColor(this, R.color.text_on_primary));
            if (prev != count && prev > 0) {
                MotionKit.pulseBadge(binding.bottomNav.findViewById(R.id.nav_cart));
            }
        } else {
            binding.bottomNav.removeBadge(R.id.nav_cart);
        }
    }

    @Override
    public void navigateToCatalog(String productType, String searchKeyword, boolean usedOnly) {
        selectTab(NavConstants.TAB_CATALOG);
        if (catalogFragment != null) {
            catalogFragment.applyExternalFilter(productType, searchKeyword, usedOnly);
        }
    }

    @Override
    public void navigateToCart() {
        selectTab(NavConstants.TAB_CART);
    }

    @Override
    public void navigateToHome() {
        selectTab(NavConstants.TAB_HOME);
    }
}
