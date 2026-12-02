package com.mayanhvietnam.app.ui.home;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.viewpager2.widget.ViewPager2;
import com.mayanhvietnam.app.R;
import com.mayanhvietnam.app.data.local.SessionManager;
import com.mayanhvietnam.app.data.model.CartItem;
import com.mayanhvietnam.app.data.model.Product;
import com.mayanhvietnam.app.data.remote.ResultCallback;
import com.mayanhvietnam.app.data.repository.ProductRepository;
import com.mayanhvietnam.app.databinding.FragmentHomeBinding;
import com.mayanhvietnam.app.ui.animation.HeroParallaxTransformer;
import com.mayanhvietnam.app.ui.animation.MotionKit;
import com.mayanhvietnam.app.ui.common.EdgeToEdgeHelper;
import com.mayanhvietnam.app.ui.common.MainNavigationHost;
import com.mayanhvietnam.app.ui.common.ProductCardAdapter;
import com.mayanhvietnam.app.util.DateCountdownUtil;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class HomeFragment extends Fragment {

    private static final long HERO_AUTO_SCROLL_MS = 4500L;
    private static final long COUNTDOWN_TICK_MS = 15_000L;

    private FragmentHomeBinding binding;
    private ProductRepository productRepository;
    private SessionManager sessionManager;

    private HeroBannerAdapter heroAdapter;
    private ProductCardAdapter flashSaleAdapter;
    private ProductCardAdapter cameraAdapter;
    private ProductCardAdapter lensAdapter;
    private ProductCardAdapter flycamActionAdapter;
    private ProductCardAdapter studioGimbalAdapter;
    private ProductCardAdapter accessoryAdapter;
    private ProductCardAdapter recentlyViewedAdapter;

    private final List<Product> allCatalogProducts = new ArrayList<>();
    private final Map<Long, Product> productById = new HashMap<>();
    private final List<Product> allCameras = new ArrayList<>();
    private final List<Product> allLenses = new ArrayList<>();
    private final List<Product> allFlycams = new ArrayList<>();
    private final List<Product> allActionCams = new ArrayList<>();
    private final List<Product> allStudioGear = new ArrayList<>();

    private boolean showUsedCameras = false;
    private boolean showUsedLenses = false;
    private boolean showActionCamInsteadOfFlycam = false;
    private boolean showGimbalInsteadOfStudio = false;
    private boolean hasShownInitialContent = false;
    private String earliestFlashEnd = null;
    private int loadSessionId = 0;

    private final Handler uiHandler = new Handler(Looper.getMainLooper());
    private boolean isHeroDragging = false;

    private final Runnable heroAutoScrollRunnable = new Runnable() {
        @Override
        public void run() {
            if (!isAdded() || binding == null) return;
            int total = heroAdapter.getItemCount();
            if (total > 1 && !isHeroDragging && !isHidden()) {
                int next = (binding.vpHeroBanner.getCurrentItem() + 1) % total;
                binding.vpHeroBanner.setCurrentItem(next, true);
            }
            uiHandler.postDelayed(this, HERO_AUTO_SCROLL_MS);
        }
    };

    private final Runnable countdownRunnable = new Runnable() {
        @Override
        public void run() {
            if (!isAdded() || binding == null) return;
            if (earliestFlashEnd != null && binding.layoutFlashSale.getVisibility() == View.VISIBLE) {
                binding.tvFlashCountdown.setText(DateCountdownUtil.formatRemainingCountdown(earliestFlashEnd));
                if (DateCountdownUtil.isFutureTimestamp(earliestFlashEnd)) {
                    uiHandler.postDelayed(this, COUNTDOWN_TICK_MS);
                }
            }
        }
    };

    private final ViewPager2.OnPageChangeCallback heroPageCallback = new ViewPager2.OnPageChangeCallback() {
        @Override
        public void onPageSelected(int position) {
            updateHeroIndicator(position);
        }

        @Override
        public void onPageScrollStateChanged(int state) {
            isHeroDragging = (state == ViewPager2.SCROLL_STATE_DRAGGING);
        }
    };

    private final SessionManager.CartChangeListener cartChangeListener = items -> {
        if (!isAdded() || binding == null) return;
        if (Looper.myLooper() == Looper.getMainLooper()) {
            updateHeaderCartBadge(items);
        } else {
            requireActivity().runOnUiThread(() -> {
                if (isAdded() && binding != null) {
                    updateHeaderCartBadge(items);
                }
            });
        }
    };

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentHomeBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        EdgeToEdgeHelper.applyStatusBarSpacerInsets(binding.statusBarSpacer);
        EdgeToEdgeHelper.applyHorizontalCutoutInsets(binding.homeBrandBar);
        EdgeToEdgeHelper.applyHorizontalCutoutInsets(binding.homeSearchBarContainer);
        EdgeToEdgeHelper.applyHorizontalCutoutInsets(binding.scrollHomeContent);
        productRepository = new ProductRepository(requireContext());
        sessionManager = SessionManager.getInstance(requireContext());

        setupHeaderActions();
        setupQuickCategories();
        setupHeroSlider();
        setupSectionAdapters();
        setupToggles();

        binding.appBarHome.addOnOffsetChangedListener((appBarLayout, verticalOffset) -> {
            if (binding != null) {
                binding.swipeRefresh.setEnabled(verticalOffset == 0);
            }
        });
        binding.btnRetryHome.setOnClickListener(v -> loadHomeData());
        MotionKit.attachSpringPress(binding.btnRetryHome);

        binding.swipeRefresh.setColorSchemeResources(R.color.brand_orange);
        binding.swipeRefresh.setOnRefreshListener(this::loadHomeData);

        loadHomeData();
    }

    @Override
    public void onStart() {
        super.onStart();
        sessionManager.addCartChangeListener(cartChangeListener);
        updateHeaderCartBadge(sessionManager.getCartItems());
        startTimers();
    }

    @Override
    public void onResume() {
        super.onResume();
        renderRecentlyViewedSection();
        refreshVisibleAdapterWishlistStates();
    }

    @Override
    public void onHiddenChanged(boolean hidden) {
        super.onHiddenChanged(hidden);
        if (!hidden && isAdded() && binding != null) {
            renderRecentlyViewedSection();
            refreshVisibleAdapterWishlistStates();
            updateHeaderCartBadge(sessionManager.getCartItems());
            startTimers();
        } else {
            stopTimers();
        }
    }

    @Override
    public void onStop() {
        stopTimers();
        sessionManager.removeCartChangeListener(cartChangeListener);
        super.onStop();
    }

    @Override
    public void onDestroyView() {
        stopTimers();
        if (sessionManager != null) {
            sessionManager.removeCartChangeListener(cartChangeListener);
        }
        if (binding != null) {
            binding.vpHeroBanner.unregisterOnPageChangeCallback(heroPageCallback);
        }
        binding = null;
        super.onDestroyView();
    }

    private void startTimers() {
        uiHandler.removeCallbacks(heroAutoScrollRunnable);
        uiHandler.postDelayed(heroAutoScrollRunnable, HERO_AUTO_SCROLL_MS);
        uiHandler.removeCallbacks(countdownRunnable);
        if (earliestFlashEnd != null && DateCountdownUtil.isFutureTimestamp(earliestFlashEnd)) {
            uiHandler.postDelayed(countdownRunnable, COUNTDOWN_TICK_MS);
        }
    }

    private void stopTimers() {
        uiHandler.removeCallbacks(heroAutoScrollRunnable);
        uiHandler.removeCallbacks(countdownRunnable);
    }

    private void setupHeaderActions() {
        MotionKit.attachSpringPress(binding.btnSearchBar, binding.btnHeaderCart);

        binding.btnSearchBar.setOnClickListener(v -> {
            if (getActivity() instanceof MainNavigationHost) {
                ((MainNavigationHost) getActivity()).navigateToCatalog(null, "", false);
            }
        });

        binding.btnHeaderCart.setOnClickListener(v -> {
            if (getActivity() instanceof MainNavigationHost) {
                ((MainNavigationHost) getActivity()).navigateToCart();
            }
        });
    }

    private void setupQuickCategories() {
        MotionKit.attachSpringPress(
                binding.catCamera, binding.catLens, binding.catVideo, binding.catAction,
                binding.catFlycam, binding.catStudio, binding.catAccessory, binding.catUsed
        );

        binding.catCamera.setOnClickListener(v -> openCatalog("camera", false));
        binding.catLens.setOnClickListener(v -> openCatalog("lens", false));
        binding.catVideo.setOnClickListener(v -> openCatalog("video_camera", false));
        binding.catAction.setOnClickListener(v -> openCatalog("action_camera", false));
        binding.catFlycam.setOnClickListener(v -> openCatalog("flycam", false));
        binding.catStudio.setOnClickListener(v -> openCatalog("studio", false));
        binding.catAccessory.setOnClickListener(v -> openCatalog("accessory", false));
        binding.catUsed.setOnClickListener(v -> openCatalog(null, true));

        binding.btnMoreCameras.setOnClickListener(v -> openCatalog("camera", showUsedCameras));
        binding.btnMoreLenses.setOnClickListener(v -> openCatalog("lens", showUsedLenses));
        binding.btnMoreFlycamAction.setOnClickListener(v ->
                openCatalog(showActionCamInsteadOfFlycam ? "action_camera" : "flycam", false));
        binding.btnMoreStudio.setOnClickListener(v -> openCatalog("studio", false));
        binding.btnMoreAccessories.setOnClickListener(v -> openCatalog("accessory", false));

        binding.btnClearRecent.setOnClickListener(v -> {
            sessionManager.clearRecentlyViewed();
            renderRecentlyViewedSection();
        });
    }

    private void openCatalog(String productType, boolean usedOnly) {
        if (getActivity() instanceof MainNavigationHost) {
            ((MainNavigationHost) getActivity()).navigateToCatalog(productType, null, usedOnly);
        }
    }

    private void setupHeroSlider() {
        heroAdapter = new HeroBannerAdapter();
        binding.vpHeroBanner.setAdapter(heroAdapter);
        binding.vpHeroBanner.setPageTransformer(new HeroParallaxTransformer());
        binding.vpHeroBanner.registerOnPageChangeCallback(heroPageCallback);
    }

    private void setupSectionAdapters() {
        flashSaleAdapter = new ProductCardAdapter(true, false);
        binding.rvFlashSale.setLayoutManager(
                new LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false));
        binding.rvFlashSale.setAdapter(flashSaleAdapter);

        cameraAdapter = new ProductCardAdapter(false, false);
        binding.rvTopCameras.setLayoutManager(new GridLayoutManager(requireContext(), 2));
        binding.rvTopCameras.setAdapter(cameraAdapter);

        lensAdapter = new ProductCardAdapter(false, false);
        binding.rvTopLenses.setLayoutManager(new GridLayoutManager(requireContext(), 2));
        binding.rvTopLenses.setAdapter(lensAdapter);

        flycamActionAdapter = new ProductCardAdapter(false, false);
        binding.rvFlycamAction.setLayoutManager(new GridLayoutManager(requireContext(), 2));
        binding.rvFlycamAction.setAdapter(flycamActionAdapter);

        studioGimbalAdapter = new ProductCardAdapter(false, false);
        binding.rvStudioGimbal.setLayoutManager(new GridLayoutManager(requireContext(), 2));
        binding.rvStudioGimbal.setAdapter(studioGimbalAdapter);

        accessoryAdapter = new ProductCardAdapter(false, false);
        binding.rvFeaturedAccessories.setLayoutManager(new GridLayoutManager(requireContext(), 2));
        binding.rvFeaturedAccessories.setAdapter(accessoryAdapter);

        recentlyViewedAdapter = new ProductCardAdapter(true, false);
        binding.rvRecentlyViewed.setLayoutManager(
                new LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false));
        binding.rvRecentlyViewed.setAdapter(recentlyViewedAdapter);
    }

    private void setupToggles() {
        binding.toggleCameras.setOptions(getString(R.string.tab_new_goods), getString(R.string.tab_used_goods));
        binding.toggleCameras.setSelectedIndex(0, false);
        binding.toggleCameras.setOnOptionSelectedListener(idx -> {
            showUsedCameras = (idx == 1);
            renderCamerasSection();
        });

        binding.toggleLenses.setOptions(getString(R.string.tab_new_goods), getString(R.string.tab_used_goods));
        binding.toggleLenses.setSelectedIndex(0, false);
        binding.toggleLenses.setOnOptionSelectedListener(idx -> {
            showUsedLenses = (idx == 1);
            renderLensesSection();
        });

        binding.toggleFlycamAction.setOptions("Flycam", "Action Cam");
        binding.toggleFlycamAction.setSelectedIndex(0, false);
        binding.toggleFlycamAction.setOnOptionSelectedListener(idx -> {
            showActionCamInsteadOfFlycam = (idx == 1);
            renderFlycamActionSection();
        });

        binding.toggleStudioGimbal.setOptions("Đèn & Micro", "Gimbal");
        binding.toggleStudioGimbal.setSelectedIndex(0, false);
        binding.toggleStudioGimbal.setOnOptionSelectedListener(idx -> {
            showGimbalInsteadOfStudio = (idx == 1);
            renderStudioGimbalSection();
        });
    }

    private void loadHomeData() {
        if (binding == null) return;
        binding.layoutHomeError.setVisibility(View.GONE);
        if (!hasShownInitialContent) {
            binding.shimmerHome.setVisibility(View.VISIBLE);
            binding.scrollHomeContent.setVisibility(View.GONE);
        }

        final int sessionId = ++loadSessionId;
        productRepository.getAllActiveCatalogProducts(new ResultCallback<List<Product>>() {
            @Override
            public void onSuccess(List<Product> data) {
                if (!isAdded() || binding == null || sessionId != loadSessionId) return;
                binding.swipeRefresh.setRefreshing(false);

                List<Product> products = data != null ? data : Collections.emptyList();
                allCatalogProducts.clear();
                productById.clear();
                allCameras.clear();
                allLenses.clear();
                allFlycams.clear();
                allActionCams.clear();
                allStudioGear.clear();

                List<Product> featuredFlagships = new ArrayList<>();
                List<Product> featuredOthers = new ArrayList<>();
                List<Product> flashSales = new ArrayList<>();
                List<Product> accessories = new ArrayList<>();

                for (Product p : products) {
                    if (p == null) continue;
                    allCatalogProducts.add(p);
                    productById.put(p.getId(), p);

                    String type = p.getProductType();
                    if (p.isFeatured()) {
                        if (!"accessory".equalsIgnoreCase(type)) {
                            featuredFlagships.add(p);
                        } else {
                            featuredOthers.add(p);
                        }
                    }
                    if (p.isFlashSale()) {
                        flashSales.add(p);
                    }

                    if ("camera".equalsIgnoreCase(type)) {
                        allCameras.add(p);
                    } else if ("lens".equalsIgnoreCase(type)) {
                        allLenses.add(p);
                    } else if ("flycam".equalsIgnoreCase(type)) {
                        allFlycams.add(p);
                    } else if ("action_camera".equalsIgnoreCase(type)) {
                        allActionCams.add(p);
                    } else if ("studio".equalsIgnoreCase(type)) {
                        allStudioGear.add(p);
                    } else if ("accessory".equalsIgnoreCase(type)) {
                        accessories.add(p);
                    }
                }

                flashSales.sort((a, b) -> Long.compare(b.getOfficialPrice(), a.getOfficialPrice()));

                List<Product> heroItems = new ArrayList<>(limitList(featuredFlagships, 8));
                if (heroItems.isEmpty()) {
                    heroItems.addAll(limitList(allCameras, 5));
                }
                if (heroItems.isEmpty()) {
                    heroItems.addAll(limitList(featuredOthers, 5));
                }
                heroAdapter.submitList(heroItems);
                binding.dotsHero.setCount(heroItems.size());
                updateHeroIndicator(0);

                if (flashSales.isEmpty()) {
                    binding.layoutFlashSale.setVisibility(View.GONE);
                    earliestFlashEnd = null;
                } else {
                    binding.layoutFlashSale.setVisibility(View.VISIBLE);
                    flashSaleAdapter.submitList(flashSales);
                    String earliestFuture = null;
                    String latestAny = null;
                    long nowMs = System.currentTimeMillis();
                    for (Product p : flashSales) {
                        String endAt = p.getPromoEndAt();
                        if (endAt != null && !endAt.trim().isEmpty()) {
                            if (DateCountdownUtil.isFutureTimestamp(endAt, nowMs)) {
                                if (earliestFuture == null || endAt.compareTo(earliestFuture) < 0) {
                                    earliestFuture = endAt;
                                }
                            } else if (latestAny == null || endAt.compareTo(latestAny) > 0) {
                                latestAny = endAt;
                            }
                        }
                    }
                    earliestFlashEnd = earliestFuture != null ? earliestFuture : latestAny;
                    binding.tvFlashCountdown.setText(DateCountdownUtil.formatRemainingCountdown(earliestFlashEnd));
                }

                renderCamerasSection();
                renderLensesSection();
                renderFlycamActionSection();
                renderStudioGimbalSection();
                accessoryAdapter.submitList(limitList(accessories, 6));
                renderRecentlyViewedSection();

                binding.layoutHomeError.setVisibility(View.GONE);
                if (!hasShownInitialContent) {
                    hasShownInitialContent = true;
                    MotionKit.crossFade(binding.shimmerHome, binding.scrollHomeContent, 220L);
                    MotionKit.runStaggeredEntrance(binding.rvTopCameras);
                }
                startTimers();
            }

            @Override
            public void onError(String errorMessage) {
                if (!isAdded() || binding == null || sessionId != loadSessionId) return;
                binding.swipeRefresh.setRefreshing(false);
                if (!hasShownInitialContent) {
                    binding.shimmerHome.setVisibility(View.GONE);
                    binding.scrollHomeContent.setVisibility(View.GONE);
                    binding.tvHomeError.setText(errorMessage != null && !errorMessage.trim().isEmpty()
                            ? errorMessage.trim()
                            : getString(R.string.home_load_error_title));
                    MotionKit.crossFade(null, binding.layoutHomeError, 200L);
                } else {
                    Toast.makeText(requireContext(), errorMessage, Toast.LENGTH_SHORT).show();
                }
            }
        });
    }

    private void renderRecentlyViewedSection() {
        if (binding == null || sessionManager == null) return;
        List<Long> recentIds = sessionManager.getRecentlyViewedIds();
        if (recentIds.isEmpty() || productById.isEmpty()) {
            binding.layoutRecentlyViewed.setVisibility(View.GONE);
            return;
        }
        List<Product> recentProducts = new ArrayList<>();
        for (Long id : recentIds) {
            Product p = productById.get(id);
            if (p != null) {
                recentProducts.add(p);
            }
        }
        if (recentProducts.isEmpty()) {
            binding.layoutRecentlyViewed.setVisibility(View.GONE);
        } else {
            binding.layoutRecentlyViewed.setVisibility(View.VISIBLE);
            recentlyViewedAdapter.submitList(recentProducts);
        }
    }

    private void renderCamerasSection() {
        if (binding == null) return;
        cameraAdapter.setUsedDisplayMode(showUsedCameras);
        cameraAdapter.submitList(filterByCondition(allCameras, showUsedCameras, 6));
    }

    private void renderLensesSection() {
        if (binding == null) return;
        lensAdapter.setUsedDisplayMode(showUsedLenses);
        lensAdapter.submitList(filterByCondition(allLenses, showUsedLenses, 6));
    }

    private void renderFlycamActionSection() {
        if (binding == null) return;
        List<Product> source = showActionCamInsteadOfFlycam ? allActionCams : allFlycams;
        flycamActionAdapter.submitList(limitList(source, 4));
    }

    private void renderStudioGimbalSection() {
        if (binding == null) return;
        List<Product> filtered = new ArrayList<>();
        for (Product p : allStudioGear) {
            boolean isGimbal = "Gimbal".equalsIgnoreCase(p.getSubType());
            if (showGimbalInsteadOfStudio == isGimbal) {
                filtered.add(p);
            }
            if (filtered.size() >= 4) break;
        }
        if (filtered.isEmpty() && !allStudioGear.isEmpty()) {
            filtered.addAll(limitList(allStudioGear, 4));
        }
        studioGimbalAdapter.submitList(filtered);
    }

    private List<Product> filterByCondition(List<Product> source, boolean usedOnly, int limit) {
        List<Product> filtered = new ArrayList<>();
        for (Product p : source) {
            if (usedOnly) {
                if (p.getUsedCount() > 0) filtered.add(p);
            } else {
                if (p.getStockQuantity() > 0 || p.getUsedCount() == 0) filtered.add(p);
            }
            if (filtered.size() >= limit) break;
        }
        return filtered;
    }

    private List<Product> limitList(List<Product> source, int limit) {
        List<Product> out = new ArrayList<>();
        if (source == null) return out;
        for (int i = 0; i < source.size() && i < limit; i++) {
            out.add(source.get(i));
        }
        return out;
    }

    private void updateHeroIndicator(int position) {
        if (binding == null) return;
        binding.dotsHero.setSelectedIndex(position);
    }

    private void updateHeaderCartBadge(List<CartItem> items) {
        if (binding == null) return;
        int count = 0;
        if (items != null) {
            for (CartItem item : items) {
                count += item.getQuantity();
            }
        }
        if (count > 0) {
            boolean changed = !String.valueOf(count).equals(binding.tvHeaderCartBadge.getText().toString())
                    && !("99+".equals(binding.tvHeaderCartBadge.getText().toString()) && count > 99);
            binding.tvHeaderCartBadge.setVisibility(View.VISIBLE);
            binding.tvHeaderCartBadge.setText(count > 99 ? "99+" : String.valueOf(count));
            if (changed) {
                MotionKit.popBadge(binding.tvHeaderCartBadge);
            }
        } else {
            binding.tvHeaderCartBadge.setVisibility(View.GONE);
        }
    }

    private void refreshVisibleAdapterWishlistStates() {
        if (flashSaleAdapter != null) flashSaleAdapter.notifyDataSetChanged();
        if (cameraAdapter != null) cameraAdapter.notifyDataSetChanged();
        if (lensAdapter != null) lensAdapter.notifyDataSetChanged();
        if (flycamActionAdapter != null) flycamActionAdapter.notifyDataSetChanged();
        if (studioGimbalAdapter != null) studioGimbalAdapter.notifyDataSetChanged();
        if (accessoryAdapter != null) accessoryAdapter.notifyDataSetChanged();
        if (recentlyViewedAdapter != null) recentlyViewedAdapter.notifyDataSetChanged();
    }
}
