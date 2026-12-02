package com.mayanhvietnam.app.ui.common;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.FragmentManager;

import com.bumptech.glide.Glide;
import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.mayanhvietnam.app.R;
import com.mayanhvietnam.app.data.local.SessionManager;
import com.mayanhvietnam.app.data.model.Product;
import com.mayanhvietnam.app.data.remote.ResultCallback;
import com.mayanhvietnam.app.data.repository.ProductRepository;
import com.mayanhvietnam.app.databinding.BottomSheetCompareBinding;
import com.mayanhvietnam.app.ui.animation.MotionKit;
import com.mayanhvietnam.app.ui.detail.ProductDetailActivity;
import com.mayanhvietnam.app.util.CurrencyFormatter;
import com.mayanhvietnam.app.util.DepositPolicyCalculator;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Side-by-side comparison bottom sheet for cameras, lenses, drones & studio gear.
 */
public class CompareBottomSheetDialog extends BottomSheetDialogFragment {

    public static final String REQUEST_KEY_CHANGED = "compare_sheet_changed";
    private static final String TAG = "CompareBottomSheetDialog";

    private BottomSheetCompareBinding binding;
    private SessionManager sessionManager;
    private ProductRepository productRepository;
    private Runnable onChangedListener;

    public static void show(@NonNull FragmentManager fm, @Nullable Runnable onChangedListener) {
        if (fm.isStateSaved()) return;
        CompareBottomSheetDialog sheet = new CompareBottomSheetDialog();
        sheet.onChangedListener = onChangedListener;
        sheet.show(fm, TAG);
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = BottomSheetCompareBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        sessionManager = SessionManager.getInstance(requireContext());
        productRepository = new ProductRepository(requireContext());

        if (getDialog() instanceof BottomSheetDialog) {
            BottomSheetBehavior<?> behavior = ((BottomSheetDialog) getDialog()).getBehavior();
            behavior.setState(BottomSheetBehavior.STATE_EXPANDED);
            behavior.setSkipCollapsed(true);
        }
        EdgeToEdgeHelper.applyDialogInsets(getDialog(), binding.getRoot(), binding.scrollCompareVertical);

        binding.btnCloseCompare.setOnClickListener(v -> dismissAllowingStateLoss());
        binding.btnClearAllCompare.setOnClickListener(v -> {
            sessionManager.clearCompareProducts();
            notifyCompareChanged();
            renderEmptyState();
        });

        loadComparedProducts();
    }

    private void loadComparedProducts() {
        if (binding == null) return;
        List<Long> ids = sessionManager.getCompareProductIds();
        binding.tvCompareTitle.setText(getString(
                R.string.compare_sheet_title, ids.size(), SessionManager.MAX_COMPARE_ITEMS));
        if (ids.isEmpty()) {
            renderEmptyState();
            return;
        }
        binding.btnClearAllCompare.setVisibility(View.VISIBLE);
        binding.tvCompareEmpty.setVisibility(View.GONE);
        binding.scrollCompareVertical.setVisibility(View.GONE);
        binding.progressCompare.setVisibility(View.VISIBLE);

        productRepository.getProductsByOrderedIds(ids, new ResultCallback<List<Product>>() {
            @Override
            public void onSuccess(List<Product> data) {
                if (!isAdded() || binding == null) return;
                binding.progressCompare.setVisibility(View.GONE);
                if (data == null || data.isEmpty()) {
                    renderEmptyState();
                    return;
                }
                renderColumns(data);
            }

            @Override
            public void onError(String message) {
                if (!isAdded() || binding == null) return;
                binding.progressCompare.setVisibility(View.GONE);
                binding.tvCompareEmpty.setText(message != null ? message : getString(R.string.home_load_error_title));
                binding.tvCompareEmpty.setVisibility(View.VISIBLE);
            }
        });
    }

    private void renderEmptyState() {
        if (binding == null) return;
        binding.tvCompareTitle.setText(getString(
                R.string.compare_sheet_title, 0, SessionManager.MAX_COMPARE_ITEMS));
        binding.btnClearAllCompare.setVisibility(View.GONE);
        binding.progressCompare.setVisibility(View.GONE);
        binding.scrollCompareVertical.setVisibility(View.GONE);
        binding.tvCompareEmpty.setText(R.string.compare_empty_message);
        binding.tvCompareEmpty.setVisibility(View.VISIBLE);
    }

    private void renderColumns(@NonNull List<Product> products) {
        Context ctx = requireContext();
        binding.containerCompareColumns.removeAllViews();
        binding.scrollCompareVertical.setVisibility(View.VISIBLE);
        binding.tvCompareEmpty.setVisibility(View.GONE);
        binding.tvCompareTitle.setText(getString(
                R.string.compare_sheet_title, products.size(), SessionManager.MAX_COMPARE_ITEMS));

        Set<String> allSpecKeys = new LinkedHashSet<>();
        for (Product p : products) {
            Map<String, String> specs = p.getSpecsJson();
            if (specs != null) {
                int added = 0;
                for (String key : specs.keySet()) {
                    if (key != null && !key.trim().isEmpty()) {
                        allSpecKeys.add(key.trim());
                        if (++added >= 8) break;
                    }
                }
            }
        }
        List<String> specKeyList = new ArrayList<>(allSpecKeys);
        if (specKeyList.size() > 8) {
            specKeyList = specKeyList.subList(0, 8);
        }

        int colWidth = dp(ctx, 184);
        int marginEnd = dp(ctx, 10);

        for (int i = 0; i < products.size(); i++) {
            Product product = products.get(i);
            MaterialCardView card = new MaterialCardView(ctx);
            LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(
                    colWidth, ViewGroup.LayoutParams.WRAP_CONTENT);
            if (i < products.size() - 1) {
                cardLp.setMarginEnd(marginEnd);
            }
            card.setLayoutParams(cardLp);
            card.setRadius(dp(ctx, 12));
            card.setCardElevation(0f);
            card.setStrokeWidth(dp(ctx, 1));
            card.setStrokeColor(ContextCompat.getColor(ctx, R.color.divider));
            card.setCardBackgroundColor(ContextCompat.getColor(ctx, R.color.card_surface));

            LinearLayout col = new LinearLayout(ctx);
            col.setOrientation(LinearLayout.VERTICAL);
            col.setPadding(dp(ctx, 10), dp(ctx, 10), dp(ctx, 10), dp(ctx, 12));

            // Top image + remove button
            FrameLayout topFrame = new FrameLayout(ctx);
            topFrame.setLayoutParams(new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(ctx, 120)));

            ImageView ivThumb = new ImageView(ctx);
            ivThumb.setLayoutParams(new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            ivThumb.setScaleType(ImageView.ScaleType.FIT_CENTER);
            Glide.with(ctx)
                    .load(product.getThumbnailUrl())
                    .placeholder(R.drawable.ic_image_placeholder)
                    .error(R.drawable.ic_image_placeholder)
                    .into(ivThumb);
            topFrame.addView(ivThumb);

            TextView btnRemove = new TextView(ctx);
            FrameLayout.LayoutParams remLp = new FrameLayout.LayoutParams(dp(ctx, 28), dp(ctx, 28));
            remLp.gravity = Gravity.TOP | Gravity.END;
            btnRemove.setLayoutParams(remLp);
            btnRemove.setGravity(Gravity.CENTER);
            btnRemove.setText("✕");
            btnRemove.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            btnRemove.setTypeface(null, Typeface.BOLD);
            btnRemove.setTextColor(ContextCompat.getColor(ctx, R.color.text_secondary));
            btnRemove.setBackgroundResource(R.drawable.bg_search_pill);
            btnRemove.setOnClickListener(v -> {
                sessionManager.removeCompareProduct(product.getId());
                notifyCompareChanged();
                loadComparedProducts();
            });
            topFrame.addView(btnRemove);
            col.addView(topFrame);

            // Brand + Title
            TextView tvBrand = new TextView(ctx);
            tvBrand.setText(product.getBrandName().isEmpty()
                    ? "CHÍNH HÃNG" : product.getBrandName().toUpperCase(Locale.ROOT));
            tvBrand.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
            tvBrand.setTypeface(null, Typeface.BOLD);
            tvBrand.setTextColor(ContextCompat.getColor(ctx, R.color.brand_orange));
            tvBrand.setPadding(0, dp(ctx, 8), 0, 0);
            col.addView(tvBrand);

            TextView tvName = new TextView(ctx);
            tvName.setText(product.getName());
            tvName.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
            tvName.setTypeface(null, Typeface.BOLD);
            tvName.setTextColor(ContextCompat.getColor(ctx, R.color.text_primary));
            tvName.setMaxLines(2);
            tvName.setMinLines(2);
            tvName.setEllipsize(TextUtils.TruncateAt.END);
            tvName.setPadding(0, dp(ctx, 2), 0, dp(ctx, 6));
            col.addView(tvName);

            Runnable openProduct = () -> {
                Intent intent = new Intent(ctx, ProductDetailActivity.class);
                intent.putExtra(NavConstants.EXTRA_PRODUCT_ID, product.getId());
                dismissAllowingStateLoss();
                if (ctx instanceof Activity) {
                    MotionKit.startActivityWithSlide((Activity) ctx, intent);
                } else {
                    ctx.startActivity(intent);
                }
            };
            ivThumb.setOnClickListener(v -> openProduct.run());
            tvName.setOnClickListener(v -> openProduct.run());

            long finalOfficial = product.getFinalOfficialPrice();

            addMetricBlock(col, ctx, "Giá chính hãng",
                    CurrencyFormatter.formatVnd(finalOfficial),
                    ContextCompat.getColor(ctx, R.color.brand_orange_dark), true);

            String importStr = product.getImportPrice() > 0L
                    ? CurrencyFormatter.formatVnd(product.getFinalImportPrice())
                    : "—";
            addMetricBlock(col, ctx, "Giá tốt / Nhập khẩu",
                    importStr, ContextCompat.getColor(ctx, R.color.text_primary), false);

            String usedStr = (product.getUsedCount() > 0 && product.getMinUsedPrice() > 0L)
                    ? ("Từ " + CurrencyFormatter.formatVnd(product.getMinUsedPrice())
                    + " (" + product.getUsedCount() + " máy)")
                    : "Tạm hết máy cũ";
            addMetricBlock(col, ctx, "Máy cũ tại shop",
                    usedStr, ContextCompat.getColor(ctx, R.color.text_primary), false);

            if (finalOfficial > 0L) {
                DepositPolicyCalculator.DepositBreakdown depositBreakdown =
                        DepositPolicyCalculator.calculate(finalOfficial);
                addMetricBlock(col, ctx, "Tiền cọc bắt buộc",
                        CurrencyFormatter.formatVnd(depositBreakdown.depositAmount),
                        ContextCompat.getColor(ctx, R.color.promo_crimson), true);
            } else {
                addMetricBlock(col, ctx, "Tiền cọc bắt buộc",
                        "Theo báo giá",
                        ContextCompat.getColor(ctx, R.color.text_secondary), false);
            }

            String stockText = product.getStockQuantity() > 0
                    ? ("Còn hàng (" + product.getStockQuantity() + ") • BH " + product.getWarrantyMonths() + "T")
                    : ("Hết mới • BH " + product.getWarrantyMonths() + "T");
            addMetricBlock(col, ctx, "Tồn kho & Bảo hành",
                    stockText,
                    ContextCompat.getColor(ctx, product.getStockQuantity() > 0
                            ? R.color.success_green : R.color.text_secondary),
                    false);

            Map<String, String> specs = product.getSpecsJson();
            for (String specKey : specKeyList) {
                String val = "—";
                if (specs != null && specs.get(specKey) != null && !specs.get(specKey).trim().isEmpty()) {
                    val = specs.get(specKey).trim();
                }
                addMetricBlock(col, ctx, specKey, val,
                        ContextCompat.getColor(ctx, R.color.text_primary), false);
            }

            MaterialButton btnAction = new MaterialButton(ctx, null, com.google.android.material.R.attr.materialButtonStyle);
            LinearLayout.LayoutParams btnLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(ctx, 40));
            btnLp.topMargin = dp(ctx, 10);
            btnAction.setLayoutParams(btnLp);
            btnAction.setInsetTop(0);
            btnAction.setInsetBottom(0);
            btnAction.setCornerRadius(dp(ctx, 8));
            btnAction.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
            btnAction.setAllCaps(false);
            btnAction.setBackgroundTintList(ContextCompat.getColorStateList(ctx, R.color.brand_orange));
            btnAction.setTextColor(ContextCompat.getColor(ctx, R.color.text_on_primary));

            if (product.getStockQuantity() > 0 && finalOfficial > 0L) {
                btnAction.setText(R.string.btn_add_to_cart);
                btnAction.setOnClickListener(v -> {
                    sessionManager.addNewProductToCart(product, "official", null, "", product.getOfficialPrice());
                    Toast.makeText(ctx, "Đã thêm " + product.getName() + " vào giỏ hàng", Toast.LENGTH_SHORT).show();
                });
            } else {
                btnAction.setText(R.string.btn_view_now);
                btnAction.setOnClickListener(v -> openProduct.run());
            }
            col.addView(btnAction);

            card.addView(col);
            binding.containerCompareColumns.addView(card);
        }
    }

    private void notifyCompareChanged() {
        if (onChangedListener != null) {
            onChangedListener.run();
        }
        if (isAdded()) {
            getParentFragmentManager().setFragmentResult(REQUEST_KEY_CHANGED, new Bundle());
        }
    }

    private void addMetricBlock(LinearLayout parent, Context ctx, String label, String value,
                                int valueColor, boolean boldValue) {
        View divider = new View(ctx);
        LinearLayout.LayoutParams divLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(ctx, 1));
        divLp.topMargin = dp(ctx, 6);
        divLp.bottomMargin = dp(ctx, 5);
        divider.setLayoutParams(divLp);
        divider.setBackgroundColor(ContextCompat.getColor(ctx, R.color.surface_subtle));
        parent.addView(divider);

        TextView tvLabel = new TextView(ctx);
        tvLabel.setText(label);
        tvLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
        tvLabel.setTextColor(ContextCompat.getColor(ctx, R.color.text_tertiary));
        parent.addView(tvLabel);

        TextView tvVal = new TextView(ctx);
        tvVal.setText(value);
        tvVal.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        tvVal.setTextColor(valueColor);
        tvVal.setTypeface(null, boldValue ? Typeface.BOLD : Typeface.NORMAL);
        tvVal.setMaxLines(2);
        tvVal.setEllipsize(TextUtils.TruncateAt.END);
        parent.addView(tvVal);
    }

    private static int dp(Context context, int dp) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, dp, context.getResources().getDisplayMetrics()));
    }

    @Override
    public void onDestroyView() {
        binding = null;
        super.onDestroyView();
    }
}
