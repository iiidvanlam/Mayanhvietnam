package com.mayanhvietnam.app.ui.detail;

import android.app.Dialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Paint;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.viewpager2.widget.ViewPager2;
import com.google.android.material.tabs.TabLayout;
import com.mayanhvietnam.app.R;
import com.mayanhvietnam.app.data.local.SessionManager;
import com.mayanhvietnam.app.data.model.CartItem;
import com.mayanhvietnam.app.data.model.Product;
import com.mayanhvietnam.app.data.model.ProductVariant;
import com.mayanhvietnam.app.data.model.UsedUnit;
import com.mayanhvietnam.app.data.remote.ResultCallback;
import com.mayanhvietnam.app.data.repository.ProductRepository;
import com.mayanhvietnam.app.databinding.ActivityProductDetailBinding;
import com.mayanhvietnam.app.databinding.DialogImageZoomBinding;
import com.mayanhvietnam.app.ui.animation.CartFlyAnimator;
import com.mayanhvietnam.app.ui.animation.MotionKit;
import com.mayanhvietnam.app.ui.animation.SheenButtonHelper;
import com.mayanhvietnam.app.ui.cart.CheckoutActivity;
import com.mayanhvietnam.app.ui.common.CompareBottomSheetDialog;
import com.mayanhvietnam.app.ui.common.EdgeToEdgeHelper;
import com.mayanhvietnam.app.ui.common.NavConstants;
import com.mayanhvietnam.app.util.CurrencyFormatter;
import com.mayanhvietnam.app.util.DateCountdownUtil;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class ProductDetailActivity extends AppCompatActivity {

    private ActivityProductDetailBinding binding;
    private ProductRepository productRepository;
    private SessionManager sessionManager;

    private long productId = -1L;
    private Product currentProduct;
    private final List<String> galleryUrls = new ArrayList<>();
    private final List<ProductVariant> variants = new ArrayList<>();
    private final List<UsedUnit> usedUnits = new ArrayList<>();

    private ImageGalleryAdapter galleryAdapter;
    private VariantAdapter variantAdapter;
    private UsedUnitAdapter usedUnitAdapter;
    private SpecRowAdapter specRowAdapter;

    private static final long COUNTDOWN_TICK_MS = 15_000L;

    private String pricingTier = "official";
    private ProductVariant selectedVariant;
    private UsedUnit selectedUsedUnit;
    private int selectedConditionTab = 0; // 0 = NEW, 1 = USED
    private int selectedDetailTab = 0; // 0 = Overview, 1 = Specs, 2 = InBox
    private Dialog zoomDialog;
    private final Handler countdownHandler = new Handler(Looper.getMainLooper());

    private final Runnable countdownRunnable = new Runnable() {
        @Override
        public void run() {
            if (isFinishing() || isDestroyed() || binding == null) return;
            updateCountdowns();
            if (hasActiveCountdown()) {
                countdownHandler.postDelayed(this, COUNTDOWN_TICK_MS);
            }
        }
    };

    private final SessionManager.CartChangeListener cartChangeListener = items ->
            runOnUiThread(() -> {
                if (!isFinishing() && !isDestroyed() && binding != null) {
                    updateCartBadge();
                }
            });

    private final ViewPager2.OnPageChangeCallback galleryPageCallback = new ViewPager2.OnPageChangeCallback() {
        @Override
        public void onPageSelected(int position) {
            updateGalleryCounter(position);
        }
    };

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        MotionKit.applyActivitySlideEnter(this);
        EdgeToEdgeHelper.enable(this, true, true);
        binding = ActivityProductDetailBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        EdgeToEdgeHelper.applyStatusBarSpacerInsets(binding.statusBarSpacer);
        EdgeToEdgeHelper.applyHorizontalCutoutInsets(binding.toolbarDetail);
        EdgeToEdgeHelper.applyBottomOverlayInsets(binding.layoutBottomBar, binding.scrollContent);

        productId = getIntent().getLongExtra(NavConstants.EXTRA_PRODUCT_ID, -1L);
        if (productId <= 0) {
            Toast.makeText(this, "Không tìm thấy thông tin sản phẩm.", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        productRepository = new ProductRepository(this);
        sessionManager = SessionManager.getInstance(this);
        getSupportFragmentManager().setFragmentResultListener(
                CompareBottomSheetDialog.REQUEST_KEY_CHANGED, this, (k, b) -> updateCompareButtonState());

        setupToolbar();
        setupRecyclerViewsAndPagers();
        setupTabsAndTierSelectors();
        setupBottomBar();

        binding.btnRetry.setOnClickListener(v -> loadProductData());
        loadProductData();
    }

    @Override
    protected void onStart() {
        super.onStart();
        sessionManager.addCartChangeListener(cartChangeListener);
        updateCartBadge();
        startCountdownTicker();
    }

    @Override
    protected void onStop() {
        stopCountdownTicker();
        sessionManager.removeCartChangeListener(cartChangeListener);
        super.onStop();
    }

    @Override
    protected void onDestroy() {
        stopCountdownTicker();
        if (zoomDialog != null) {
            if (zoomDialog.isShowing()) {
                zoomDialog.dismiss();
            }
            zoomDialog = null;
        }
        if (binding != null) {
            binding.vpGallery.unregisterOnPageChangeCallback(galleryPageCallback);
        }
        super.onDestroy();
    }

    private void setupToolbar() {
        binding.btnBack.setOnClickListener(v -> MotionKit.finishWithSlide(this));
        updateWishlistIcon();
        updateCompareButtonState();

        binding.btnWishlist.setOnClickListener(v -> {
            boolean added = productRepository.toggleWishlistWithCloudSync(productId);
            updateWishlistIcon();
            binding.btnWishlist.playBurst(added);
            Toast.makeText(this,
                    added ? "Đã thêm vào yêu thích" : "Đã xóa khỏi yêu thích",
                    Toast.LENGTH_SHORT).show();
        });

        binding.btnShareToolbar.setOnClickListener(v -> shareCurrentProduct());

        binding.btnCompareProduct.setOnClickListener(v -> {
            int result = sessionManager.toggleCompareProduct(productId);
            if (result == SessionManager.COMPARE_LIMIT_REACHED) {
                Toast.makeText(this,
                        getString(R.string.compare_limit_toast, SessionManager.MAX_COMPARE_ITEMS),
                        Toast.LENGTH_SHORT).show();
                CompareBottomSheetDialog.show(getSupportFragmentManager(), this::updateCompareButtonState);
                return;
            }
            updateCompareButtonState();
            int currentCount = sessionManager.getCompareProductIds().size();
            if (result == SessionManager.COMPARE_ADDED) {
                Toast.makeText(this,
                        getString(R.string.compare_added_toast, currentCount, SessionManager.MAX_COMPARE_ITEMS),
                        Toast.LENGTH_SHORT).show();
                if (currentCount >= 2) {
                    CompareBottomSheetDialog.show(getSupportFragmentManager(), this::updateCompareButtonState);
                }
            } else {
                Toast.makeText(this, R.string.compare_removed_toast, Toast.LENGTH_SHORT).show();
            }
        });

        binding.btnCart.setOnClickListener(v -> openCartTab());
    }

    private void updateCompareButtonState() {
        if (binding == null || sessionManager == null) return;
        boolean compared = sessionManager.isCompared(productId);
        int count = sessionManager.getCompareProductIds().size();
        if (compared) {
            binding.btnCompareProduct.setText(getString(R.string.btn_compared_active) + " (" + count + ")");
            binding.btnCompareProduct.setBackgroundTintList(
                    ContextCompat.getColorStateList(this, R.color.brand_orange));
            binding.btnCompareProduct.setTextColor(ContextCompat.getColor(this, R.color.text_on_primary));
            binding.btnCompareProduct.setIconTint(
                    ContextCompat.getColorStateList(this, R.color.text_on_primary));
        } else {
            binding.btnCompareProduct.setText(R.string.btn_compare);
            binding.btnCompareProduct.setBackgroundTintList(
                    ContextCompat.getColorStateList(this, R.color.card_surface));
            binding.btnCompareProduct.setTextColor(ContextCompat.getColor(this, R.color.brand_orange));
            binding.btnCompareProduct.setIconTint(
                    ContextCompat.getColorStateList(this, R.color.brand_orange));
        }
    }

    private void shareCurrentProduct() {
        if (currentProduct == null) return;
        StringBuilder sb = new StringBuilder();
        sb.append(currentProduct.getName()).append("\n");
        sb.append("Giá chính hãng: ")
                .append(CurrencyFormatter.formatVnd(currentProduct.getFinalOfficialPrice())).append("\n");
        if (currentProduct.getImportPrice() > 0L) {
            sb.append("Giá tốt / Nhập khẩu: ")
                    .append(CurrencyFormatter.formatVnd(currentProduct.getFinalImportPrice())).append("\n");
        }
        String src = currentProduct.getSourceUrl().trim();
        if (!src.isEmpty()) {
            sb.append("Xem tại Máy Ảnh Việt Nam: ").append(src);
        } else {
            sb.append("Máy Ảnh Việt Nam • Hotline: ").append(getString(R.string.hotline_display));
        }
        Intent shareIntent = new Intent(Intent.ACTION_SEND);
        shareIntent.setType("text/plain");
        shareIntent.putExtra(Intent.EXTRA_SUBJECT, currentProduct.getName());
        shareIntent.putExtra(Intent.EXTRA_TEXT, sb.toString());
        startActivity(Intent.createChooser(shareIntent, getString(R.string.btn_share_product)));
    }

    private void setupRecyclerViewsAndPagers() {
        galleryAdapter = new ImageGalleryAdapter(galleryUrls, true, this::openZoomDialog);
        binding.vpGallery.setAdapter(galleryAdapter);
        binding.vpGallery.registerOnPageChangeCallback(galleryPageCallback);

        variantAdapter = new VariantAdapter(variants, variant -> {
            selectedVariant = variant;
            updatePricingDisplay();
            updateActionButtons();
        });
        binding.rvVariants.setLayoutManager(
                new LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false));
        binding.rvVariants.setAdapter(variantAdapter);

        usedUnitAdapter = new UsedUnitAdapter(usedUnits, new UsedUnitAdapter.OnUsedUnitActionListener() {
            @Override
            public void onSelectUnit(UsedUnit unit) {
                selectedUsedUnit = unit;
                updateActionButtons();
            }

            @Override
            public void onBuyUnit(UsedUnit unit) {
                if (currentProduct == null || !currentProduct.isActive() || unit == null || !unit.isAvailable()) {
                    return;
                }
                selectedUsedUnit = unit;
                sessionManager.addUsedUnitToCart(currentProduct, unit);
                CartFlyAnimator.flyToCart(
                        ProductDetailActivity.this,
                        binding.vpGallery,
                        binding.btnAddToCart,
                        getCurrentGalleryDrawable(),
                        binding.btnCart,
                        () -> MotionKit.pulseBadge(binding.tvCartBadge));
                Toast.makeText(ProductDetailActivity.this, "Đã thêm vào giỏ hàng", Toast.LENGTH_SHORT).show();
                updateActionButtons();
            }
        });
        binding.rvUsedUnits.setLayoutManager(new LinearLayoutManager(this));
        binding.rvUsedUnits.setAdapter(usedUnitAdapter);

        specRowAdapter = new SpecRowAdapter(null);
        binding.rvSpecsTable.setLayoutManager(new LinearLayoutManager(this));
        binding.rvSpecsTable.setAdapter(specRowAdapter);
    }

    private void setupTabsAndTierSelectors() {
        binding.cardOfficialTier.setOnClickListener(v -> {
            pricingTier = "official";
            updatePricingDisplay();
            updateActionButtons();
        });

        binding.cardImportTier.setOnClickListener(v -> {
            if (currentProduct != null && currentProduct.getImportPrice() > 0) {
                pricingTier = "import";
                updatePricingDisplay();
                updateActionButtons();
            }
        });

        binding.tabCondition.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(TabLayout.Tab tab) {
                selectedConditionTab = tab.getPosition();
                boolean showUsed = selectedConditionTab == 1;
                binding.layoutNewCondition.setVisibility(showUsed ? View.GONE : View.VISIBLE);
                binding.layoutUsedCondition.setVisibility(showUsed ? View.VISIBLE : View.GONE);
                updateUsedUnitsPanelVisibility();
                updateActionButtons();
            }

            @Override
            public void onTabUnselected(TabLayout.Tab tab) {}

            @Override
            public void onTabReselected(TabLayout.Tab tab) {}
        });

        binding.tabDetails.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(TabLayout.Tab tab) {
                selectedDetailTab = tab.getPosition();
                renderDetailTab();
            }

            @Override
            public void onTabUnselected(TabLayout.Tab tab) {}

            @Override
            public void onTabReselected(TabLayout.Tab tab) {}
        });
    }

    private void setupBottomBar() {
        SheenButtonHelper.attach(binding.btnBuyNow);
        MotionKit.attachSpringPress(binding.btnCallNow, binding.btnAddToCart, binding.btnBuyNow);
        binding.btnCallNow.setOnClickListener(v -> dialHotline());
        binding.btnAddToCart.setOnClickListener(v -> handlePurchaseAction(false));
        binding.btnBuyNow.setOnClickListener(v -> handlePurchaseAction(true));
    }

    private void loadProductData() {
        binding.shimmerDetail.setVisibility(View.VISIBLE);
        binding.layoutError.setVisibility(View.GONE);
        binding.scrollContent.setVisibility(View.GONE);
        binding.layoutBottomBar.setVisibility(View.GONE);

        productRepository.getProductDetail(productId, new ResultCallback<Product>() {
            @Override
            public void onSuccess(Product data) {
                if (isFinishing() || isDestroyed()) return;
                currentProduct = data;
                binding.layoutError.setVisibility(View.GONE);
                MotionKit.crossFade(binding.shimmerDetail, binding.scrollContent, 240L);
                binding.layoutBottomBar.setVisibility(View.VISIBLE);
                bindProduct(data);
            }

            @Override
            public void onError(String errorMessage) {
                if (isFinishing() || isDestroyed()) return;
                binding.shimmerDetail.setVisibility(View.GONE);
                binding.scrollContent.setVisibility(View.GONE);
                binding.layoutBottomBar.setVisibility(View.GONE);
                binding.layoutError.setVisibility(View.VISIBLE);
                binding.tvErrorMessage.setText(errorMessage);
            }
        });

        productRepository.getProductVariants(productId, new ResultCallback<List<ProductVariant>>() {
            @Override
            public void onSuccess(List<ProductVariant> data) {
                if (isFinishing() || isDestroyed()) return;
                variants.clear();
                if (data != null) {
                    variants.addAll(data);
                }
                variantAdapter.submitList(variants);
                selectedVariant = variantAdapter.getSelectedVariant();
                binding.layoutVariantsSection.setVisibility(variants.isEmpty() ? View.GONE : View.VISIBLE);
                if (currentProduct != null) {
                    updatePricingDisplay();
                    updateActionButtons();
                }
            }

            @Override
            public void onError(String errorMessage) {
                if (isFinishing() || isDestroyed()) return;
                binding.layoutVariantsSection.setVisibility(View.GONE);
            }
        });

        productRepository.getAvailableUsedUnits(productId, new ResultCallback<List<UsedUnit>>() {
            @Override
            public void onSuccess(List<UsedUnit> data) {
                if (isFinishing() || isDestroyed()) return;
                usedUnits.clear();
                if (data != null) {
                    usedUnits.addAll(data);
                }
                usedUnitAdapter.submitList(usedUnits);
                selectedUsedUnit = usedUnitAdapter.getSelectedUsedUnit();
                updateUsedTabTitle(usedUnits.size());
                updateUsedUnitsPanelVisibility();
                if (currentProduct != null) {
                    updateActionButtons();
                }
            }

            @Override
            public void onError(String errorMessage) {
                if (isFinishing() || isDestroyed()) return;
                updateUsedTabTitle(currentProduct != null ? currentProduct.getUsedCount() : 0);
                updateUsedUnitsPanelVisibility();
            }
        });
    }

    private void bindProduct(Product product) {
        sessionManager.recordRecentlyViewed(product.getId());
        updateCompareButtonState();
        binding.tvToolbarTitle.setText(product.getName());
        binding.tvProductName.setText(product.getName());

        String brand = product.getBrandName().trim();
        String sku = product.getSku().trim();
        StringBuilder brandSku = new StringBuilder();
        if (!brand.isEmpty()) {
            brandSku.append(brand.toUpperCase(Locale.ROOT));
        }
        if (!sku.isEmpty()) {
            if (brandSku.length() > 0) brandSku.append(" • ");
            brandSku.append("SKU: ").append(sku);
        }
        binding.tvBrandSku.setText(brandSku.toString());

        galleryUrls.clear();
        galleryUrls.addAll(product.getGalleryUrls());
        if (galleryUrls.isEmpty()) {
            galleryUrls.add("");
        }
        galleryAdapter.updateImages(galleryUrls);
        updateGalleryCounter(0);

        String promoBadge = product.getPromoBadge().trim();
        if (!promoBadge.isEmpty()) {
            binding.tvPromoBadge.setVisibility(View.VISIBLE);
            binding.tvPromoBadge.setText(promoBadge);
            binding.tvPromoBadge.setBackgroundResource(
                    "QUÀ".equalsIgnoreCase(promoBadge) ? R.drawable.bg_badge_gift : R.drawable.bg_badge_hot);
        } else {
            binding.tvPromoBadge.setVisibility(View.GONE);
        }

        String promoEndAt = product.getPromoEndAt();
        if (product.isFlashSale() && promoEndAt != null && !promoEndAt.trim().isEmpty()) {
            binding.tvFlashSaleCountdown.setVisibility(View.VISIBLE);
            binding.tvFlashSaleCountdown.setText("GIỜ VÀNG GIÁ SỐC • "
                    + DateCountdownUtil.formatRemainingCountdown(promoEndAt));
        } else {
            binding.tvFlashSaleCountdown.setVisibility(View.GONE);
        }

        String reviewUrl = product.getVideoReviewUrl().trim();
        if (!reviewUrl.isEmpty()) {
            binding.btnWatchReview.setVisibility(View.VISIBLE);
            binding.btnWatchReview.setOnClickListener(v -> {
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(reviewUrl)));
                } catch (ActivityNotFoundException e) {
                    Toast.makeText(this, "Không thể mở video đánh giá", Toast.LENGTH_SHORT).show();
                }
            });
        } else {
            binding.btnWatchReview.setVisibility(View.GONE);
        }

        if (product.getImportPrice() <= 0) {
            pricingTier = "official";
            binding.cardImportTier.setVisibility(View.GONE);
        } else {
            binding.cardImportTier.setVisibility(View.VISIBLE);
        }

        int warranty = product.getWarrantyMonths();
        binding.tvWarrantyVat.setText("Bảo hành chính hãng " + warranty + " tháng • " + getString(R.string.vat_note));

        bindPromoGifts(product);
        bindHighlightSpecs(product);
        specRowAdapter.updateSpecs(product.getSpecsJson());
        renderDetailTab();

        if (usedUnits.isEmpty() && product.getUsedCount() > 0) {
            updateUsedTabTitle(product.getUsedCount());
        } else {
            updateUsedTabTitle(usedUnits.size());
        }

        updateCountdowns();
        startCountdownTicker();
        updatePricingDisplay();
        updateActionButtons();
    }

    private boolean hasActiveCountdown() {
        return currentProduct != null
                && DateCountdownUtil.isFutureTimestamp(currentProduct.getPromoEndAt())
                && (currentProduct.isFlashSale() || !currentProduct.getPromoGifts().isEmpty());
    }

    private void startCountdownTicker() {
        countdownHandler.removeCallbacks(countdownRunnable);
        if (hasActiveCountdown()) {
            countdownHandler.postDelayed(countdownRunnable, COUNTDOWN_TICK_MS);
        }
    }

    private void stopCountdownTicker() {
        countdownHandler.removeCallbacks(countdownRunnable);
    }

    private void updateCountdowns() {
        if (currentProduct == null || binding == null) return;
        String promoEndAt = currentProduct.getPromoEndAt();
        if (promoEndAt == null || promoEndAt.trim().isEmpty()) {
            binding.tvFlashSaleCountdown.setVisibility(View.GONE);
            binding.tvPromoEndAt.setVisibility(View.GONE);
            return;
        }
        boolean isFuture = DateCountdownUtil.isFutureTimestamp(promoEndAt);
        String remaining = DateCountdownUtil.formatRemainingCountdown(promoEndAt);
        if (currentProduct.isFlashSale()) {
            binding.tvFlashSaleCountdown.setVisibility(View.VISIBLE);
            binding.tvFlashSaleCountdown.setText("GIỜ VÀNG GIÁ SỐC • " + remaining);
        } else {
            binding.tvFlashSaleCountdown.setVisibility(View.GONE);
        }
        if (!currentProduct.getPromoGifts().isEmpty()) {
            binding.tvPromoEndAt.setVisibility(View.VISIBLE);
            if (isFuture) {
                binding.tvPromoEndAt.setText("Áp dụng đến: "
                        + DateCountdownUtil.formatVietnameseDate(promoEndAt)
                        + " (" + remaining + ")");
            } else {
                binding.tvPromoEndAt.setText("Ưu đãi quà tặng đang áp dụng khi đặt mua trực tiếp");
            }
        }
    }

    private void bindPromoGifts(Product product) {
        List<String> gifts = product.getPromoGifts();
        binding.layoutGiftsList.removeAllViews();
        if (gifts.isEmpty()) {
            binding.layoutPromoGifts.setVisibility(View.GONE);
            return;
        }
        binding.layoutPromoGifts.setVisibility(View.VISIBLE);

        String promoEndAt = product.getPromoEndAt();
        if (promoEndAt != null && !promoEndAt.trim().isEmpty()) {
            binding.tvPromoEndAt.setVisibility(View.VISIBLE);
            if (DateCountdownUtil.isFutureTimestamp(promoEndAt)) {
                binding.tvPromoEndAt.setText("Áp dụng đến: " + DateCountdownUtil.formatVietnameseDate(promoEndAt)
                        + " (" + DateCountdownUtil.formatRemainingCountdown(promoEndAt) + ")");
            } else {
                binding.tvPromoEndAt.setText("Ưu đãi quà tặng đang áp dụng khi đặt mua trực tiếp");
            }
        } else {
            binding.tvPromoEndAt.setVisibility(View.GONE);
        }

        for (String gift : gifts) {
            if (gift == null || gift.trim().isEmpty()) continue;
            TextView tv = new TextView(this);
            tv.setText("• " + gift.trim());
            tv.setTextColor(ContextCompat.getColor(this, R.color.text_primary));
            tv.setTextSize(13f);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.topMargin = 4;
            tv.setLayoutParams(lp);
            binding.layoutGiftsList.addView(tv);
        }
    }

    private void bindHighlightSpecs(Product product) {
        List<String> highlights = product.getHighlightSpecs();
        binding.layoutHighlightList.removeAllViews();
        if (highlights.isEmpty()) {
            binding.layoutHighlightSpecs.setVisibility(View.GONE);
            return;
        }
        binding.layoutHighlightSpecs.setVisibility(View.VISIBLE);
        for (String spec : highlights) {
            if (spec == null || spec.trim().isEmpty()) continue;
            TextView tv = new TextView(this);
            tv.setText("✓  " + spec.trim());
            tv.setTextColor(ContextCompat.getColor(this, R.color.text_primary));
            tv.setTextSize(13f);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.topMargin = 6;
            tv.setLayoutParams(lp);
            binding.layoutHighlightList.addView(tv);
        }
    }

    private void renderDetailTab() {
        if (currentProduct == null) return;
        binding.tvOverviewDescription.setVisibility(View.GONE);
        binding.rvSpecsTable.setVisibility(View.GONE);
        binding.layoutInBox.setVisibility(View.GONE);
        binding.tvEmptyTabContent.setVisibility(View.GONE);

        if (selectedDetailTab == 0) {
            String desc = currentProduct.getDescription().trim();
            if (!desc.isEmpty()) {
                binding.tvOverviewDescription.setVisibility(View.VISIBLE);
                binding.tvOverviewDescription.setText(desc);
            } else {
                binding.tvEmptyTabContent.setVisibility(View.VISIBLE);
                binding.tvEmptyTabContent.setText("Đang cập nhật mô tả chi tiết sản phẩm");
            }
        } else if (selectedDetailTab == 1) {
            Map<String, String> specs = currentProduct.getSpecsJson();
            if (!specs.isEmpty()) {
                binding.rvSpecsTable.setVisibility(View.VISIBLE);
            } else {
                binding.tvEmptyTabContent.setVisibility(View.VISIBLE);
                binding.tvEmptyTabContent.setText("Đang cập nhật thông số kỹ thuật");
            }
        } else {
            List<String> inBox = currentProduct.getInTheBox();
            binding.layoutInBox.removeAllViews();
            if (!inBox.isEmpty()) {
                binding.layoutInBox.setVisibility(View.VISIBLE);
                for (String item : inBox) {
                    if (item == null || item.trim().isEmpty()) continue;
                    TextView tv = new TextView(this);
                    tv.setText("• " + item.trim());
                    tv.setTextColor(ContextCompat.getColor(this, R.color.text_primary));
                    tv.setTextSize(14f);
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                    lp.bottomMargin = 6;
                    tv.setLayoutParams(lp);
                    binding.layoutInBox.addView(tv);
                }
            } else {
                binding.tvEmptyTabContent.setVisibility(View.VISIBLE);
                binding.tvEmptyTabContent.setText("Đang cập nhật phụ kiện trong hộp");
            }
        }
    }

    private void updatePricingDisplay() {
        if (currentProduct == null) return;

        boolean hasVariantOverride = hasCustomVariantOverride();
        boolean hasImport = currentProduct.getImportPrice() > 0 && !hasVariantOverride;
        if (!hasImport) {
            pricingTier = "official";
            binding.cardImportTier.setVisibility(View.GONE);
        } else {
            binding.cardImportTier.setVisibility(View.VISIBLE);
        }

        binding.cardOfficialTier.setSelected("official".equals(pricingTier));
        binding.cardImportTier.setSelected("import".equals(pricingTier));

        long cashDiscount = Math.max(0L, currentProduct.getCashDiscount());

        long officialDisplayPrice;
        if (hasVariantOverride) {
            officialDisplayPrice = selectedVariant.getPriceOverride();
        } else {
            officialDisplayPrice = currentProduct.getOfficialPrice() <= 0
                    ? 0L
                    : currentProduct.getFinalOfficialPrice();
        }
        binding.tvOfficialTierPrice.setText(CurrencyFormatter.formatVnd(officialDisplayPrice));

        if (officialDisplayPrice > 0 && currentProduct.getOriginalPrice() > officialDisplayPrice) {
            binding.tvOriginalPrice.setVisibility(View.VISIBLE);
            binding.tvOriginalPrice.setText(CurrencyFormatter.formatVnd(currentProduct.getOriginalPrice()));
            binding.tvOriginalPrice.setPaintFlags(
                    binding.tvOriginalPrice.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);

            int discountPct = CurrencyFormatter.calculateDiscountPercent(
                    currentProduct.getOriginalPrice(), officialDisplayPrice);
            if (discountPct > 0) {
                binding.tvDiscountPercent.setVisibility(View.VISIBLE);
                binding.tvDiscountPercent.setText("-" + discountPct + "%");
            } else {
                binding.tvDiscountPercent.setVisibility(View.GONE);
            }
        } else {
            binding.tvOriginalPrice.setVisibility(View.GONE);
            binding.tvDiscountPercent.setVisibility(View.GONE);
        }

        if (hasImport) {
            long importFinalPrice = currentProduct.getFinalImportPrice();
            binding.tvImportTierPrice.setText(CurrencyFormatter.formatVnd(importFinalPrice));
        }

        boolean activeTierUsesCashDiscount = "import".equals(pricingTier)
                ? hasImport
                : (!hasVariantOverride && currentProduct.getOfficialPrice() > 0);

        if (activeTierUsesCashDiscount && cashDiscount > 0) {
            binding.tvCashDiscount.setVisibility(View.VISIBLE);
            binding.tvCashDiscount.setText("Giảm ngay " + CurrencyFormatter.formatVndAllowZero(cashDiscount) + " tiền mặt");
        } else {
            binding.tvCashDiscount.setVisibility(View.GONE);
        }
    }

    private boolean hasCustomVariantOverride() {
        return currentProduct != null
                && selectedVariant != null
                && selectedVariant.getPriceOverride() > 0
                && selectedVariant.getPriceOverride() != currentProduct.getOfficialPrice();
    }

    private long getEffectiveNewPrice() {
        if (currentProduct == null) return 0L;
        if ("import".equals(pricingTier) && currentProduct.getImportPrice() > 0) {
            return currentProduct.getFinalImportPrice();
        }
        if (hasCustomVariantOverride()) {
            return selectedVariant.getPriceOverride();
        }
        return currentProduct.getOfficialPrice() <= 0 ? 0L : currentProduct.getFinalOfficialPrice();
    }

    private void updateUsedTabTitle(int count) {
        TabLayout.Tab usedTab = binding.tabCondition.getTabAt(1);
        if (usedTab != null) {
            usedTab.setText("HÀNG CŨ (" + count + ")");
        }
    }

    private void updateUsedUnitsPanelVisibility() {
        boolean empty = usedUnits.isEmpty();
        binding.rvUsedUnits.setVisibility(empty ? View.GONE : View.VISIBLE);
        binding.tvEmptyUsedUnits.setVisibility(empty ? View.VISIBLE : View.GONE);
    }

    private void updateActionButtons() {
        if (currentProduct == null) return;

        if (!currentProduct.isActive()) {
            binding.tvStockStatus.setText("Ngừng kinh doanh");
            binding.tvStockStatus.setBackgroundResource(R.drawable.bg_badge_hot);
            binding.btnAddToCart.setEnabled(false);
            binding.btnBuyNow.setEnabled(false);
            return;
        }

        if (selectedConditionTab == 1) {
            boolean hasAvailableUsed = selectedUsedUnit != null && selectedUsedUnit.isAvailable();
            binding.tvStockStatus.setText(hasAvailableUsed ? getString(R.string.stock_in_stock) : getString(R.string.stock_out_of_stock));
            binding.tvStockStatus.setBackgroundResource(
                    hasAvailableUsed ? R.drawable.bg_badge_used : R.drawable.bg_badge_hot);
            binding.btnBuyNow.setText(R.string.btn_buy_now);
            binding.btnAddToCart.setEnabled(hasAvailableUsed);
            binding.btnBuyNow.setEnabled(hasAvailableUsed);
        } else {
            boolean variantInStock = selectedVariant == null || selectedVariant.getStockQuantity() > 0;
            boolean inStock = currentProduct.getStockQuantity() > 0 && variantInStock;
            long effectivePrice = getEffectiveNewPrice();

            binding.tvStockStatus.setText(inStock ? getString(R.string.stock_in_stock) : getString(R.string.stock_out_of_stock));
            binding.tvStockStatus.setBackgroundResource(inStock ? R.drawable.bg_badge_used : R.drawable.bg_badge_hot);

            if (inStock && effectivePrice <= 0) {
                binding.btnAddToCart.setEnabled(false);
                binding.btnBuyNow.setEnabled(true);
                binding.btnBuyNow.setText(R.string.btn_call_quote);
            } else {
                binding.btnBuyNow.setText(R.string.btn_buy_now);
                binding.btnAddToCart.setEnabled(inStock && effectivePrice > 0);
                binding.btnBuyNow.setEnabled(inStock);
            }
        }
    }

    private void handlePurchaseAction(boolean goToCheckout) {
        if (currentProduct == null || !currentProduct.isActive()) {
            Toast.makeText(this, "Sản phẩm hiện ngừng kinh doanh", Toast.LENGTH_SHORT).show();
            return;
        }

        if (selectedConditionTab == 1) {
            if (selectedUsedUnit == null || !selectedUsedUnit.isAvailable()) {
                Toast.makeText(this, "Hiện chưa có máy cũ khả dụng", Toast.LENGTH_SHORT).show();
                return;
            }
            sessionManager.addUsedUnitToCart(currentProduct, selectedUsedUnit);
        } else {
            boolean variantInStock = selectedVariant == null || selectedVariant.getStockQuantity() > 0;
            if (currentProduct.getStockQuantity() <= 0 || !variantInStock) {
                Toast.makeText(this, getString(R.string.stock_out_of_stock), Toast.LENGTH_SHORT).show();
                return;
            }
            long effectivePrice = getEffectiveNewPrice();
            if (effectivePrice <= 0) {
                if (goToCheckout) {
                    dialHotline();
                } else {
                    Toast.makeText(this, "Vui lòng gọi " + getString(R.string.hotline_display) + " để đặt hàng", Toast.LENGTH_SHORT).show();
                }
                return;
            }

            long customPrice;
            if ("import".equals(pricingTier)
                    || selectedVariant == null
                    || selectedVariant.getPriceOverride() <= 0
                    || selectedVariant.getPriceOverride() == currentProduct.getOfficialPrice()) {
                customPrice = 0L;
            } else {
                customPrice = selectedVariant.getPriceOverride();
            }

            Long variantId = selectedVariant != null ? selectedVariant.getId() : null;
            String variantLabel = selectedVariant != null ? selectedVariant.getLabel() : null;
            int variantStock = selectedVariant != null ? selectedVariant.getStockQuantity() : 0;
            sessionManager.addNewProductToCart(
                    currentProduct, pricingTier, variantId, variantLabel, customPrice, variantStock);
        }

        if (goToCheckout) {
            MotionKit.startActivityWithSlide(this, new Intent(this, CheckoutActivity.class));
        } else {
            CartFlyAnimator.flyToCart(
                    this,
                    binding.vpGallery,
                    binding.btnAddToCart,
                    getCurrentGalleryDrawable(),
                    binding.btnCart,
                    () -> MotionKit.popBadge(binding.tvCartBadge));
            CartFlyAnimator.morphButtonAdded(binding.btnAddToCart, getString(R.string.btn_add_to_cart));
        }
    }

    @Nullable
    private Drawable getCurrentGalleryDrawable() {
        if (binding == null || binding.vpGallery.getChildCount() == 0) return null;
        View child = binding.vpGallery.getChildAt(0);
        if (child instanceof RecyclerView) {
            RecyclerView rv = (RecyclerView) child;
            RecyclerView.ViewHolder vh = rv.findViewHolderForAdapterPosition(binding.vpGallery.getCurrentItem());
            if (vh != null) {
                return findImageDrawableInView(vh.itemView);
            }
        }
        return findImageDrawableInView(binding.vpGallery);
    }

    @Nullable
    private Drawable findImageDrawableInView(@Nullable View view) {
        if (view instanceof ImageView) {
            return ((ImageView) view).getDrawable();
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                Drawable d = findImageDrawableInView(group.getChildAt(i));
                if (d != null) return d;
            }
        }
        return null;
    }

    private void openZoomDialog(int startPosition) {
        if (galleryUrls.isEmpty() || isFinishing() || isDestroyed()) return;
        if (zoomDialog != null && zoomDialog.isShowing()) {
            zoomDialog.dismiss();
        }
        Dialog dialog = new Dialog(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        zoomDialog = dialog;
        DialogImageZoomBinding zoomBinding = DialogImageZoomBinding.inflate(getLayoutInflater());
        dialog.setContentView(zoomBinding.getRoot());
        EdgeToEdgeHelper.applyDialogInsets(dialog, zoomBinding.getRoot(), null, true);

        ImageGalleryAdapter zoomAdapter = new ImageGalleryAdapter(galleryUrls, true, pos -> {});
        zoomBinding.vpZoomGallery.setAdapter(zoomAdapter);
        int safePos = Math.max(0, Math.min(startPosition, galleryUrls.size() - 1));
        zoomBinding.vpZoomGallery.setCurrentItem(safePos, false);
        zoomBinding.tvZoomCounter.setText((safePos + 1) + " / " + galleryUrls.size());

        ViewPager2.OnPageChangeCallback zoomPageCallback = new ViewPager2.OnPageChangeCallback() {
            @Override
            public void onPageSelected(int position) {
                zoomBinding.tvZoomCounter.setText((position + 1) + " / " + galleryUrls.size());
            }
        };
        zoomBinding.vpZoomGallery.registerOnPageChangeCallback(zoomPageCallback);
        dialog.setOnDismissListener(d -> {
            zoomBinding.vpZoomGallery.unregisterOnPageChangeCallback(zoomPageCallback);
            if (zoomDialog == dialog) {
                zoomDialog = null;
            }
        });
        zoomBinding.btnCloseZoom.setOnClickListener(v -> dialog.dismiss());
        dialog.show();
    }

    private void updateGalleryCounter(int position) {
        int total = Math.max(1, galleryUrls.size());
        binding.tvImageCounter.setText((position + 1) + " / " + total);
    }

    private void updateWishlistIcon() {
        boolean wishlisted = sessionManager.isWishlisted(productId);
        binding.btnWishlist.setImageResource(
                wishlisted ? R.drawable.ic_heart_filled : R.drawable.ic_heart_outline);
    }

    private void updateCartBadge() {
        int count = sessionManager.getTotalCartCount();
        if (count > 0) {
            binding.tvCartBadge.setVisibility(View.VISIBLE);
            binding.tvCartBadge.setText(count > 99 ? "99+" : String.valueOf(count));
        } else {
            binding.tvCartBadge.setVisibility(View.GONE);
        }
    }

    private void dialHotline() {
        Intent dialIntent = new Intent(Intent.ACTION_DIAL,
                Uri.parse("tel:" + getString(R.string.hotline_phone)));
        try {
            startActivity(dialIntent);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, "Không tìm thấy ứng dụng gọi điện", Toast.LENGTH_SHORT).show();
        }
    }

    private void openCartTab() {
        Intent intent = new Intent();
        intent.setClassName(this, NavConstants.CLASS_MAIN);
        intent.putExtra(NavConstants.EXTRA_OPEN_TAB, NavConstants.TAB_CART);
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        try {
            startActivity(intent);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, "Màn hình giỏ hàng chưa sẵn sàng", Toast.LENGTH_SHORT).show();
        }
    }
}
