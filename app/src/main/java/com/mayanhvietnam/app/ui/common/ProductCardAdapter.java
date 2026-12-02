package com.mayanhvietnam.app.ui.common;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Paint;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;
import com.bumptech.glide.Glide;
import com.bumptech.glide.load.engine.DiskCacheStrategy;
import com.bumptech.glide.load.resource.drawable.DrawableTransitionOptions;
import com.mayanhvietnam.app.R;
import com.mayanhvietnam.app.data.local.SessionManager;
import com.mayanhvietnam.app.data.model.Product;
import com.mayanhvietnam.app.data.repository.ProductRepository;
import com.mayanhvietnam.app.databinding.ItemProductCardBinding;
import com.mayanhvietnam.app.ui.animation.MotionKit;
import com.mayanhvietnam.app.ui.detail.ProductDetailActivity;
import com.mayanhvietnam.app.util.CurrencyFormatter;
import java.util.ArrayList;
import java.util.List;

public class ProductCardAdapter extends RecyclerView.Adapter<ProductCardAdapter.ProductViewHolder> {

    public interface OnWishlistChangeListener {
        void onWishlistChanged(long productId, boolean isWishlisted);
    }

    private final List<Product> items = new ArrayList<>();
    private final boolean horizontalMode;
    private boolean usedDisplayMode;
    private final OnWishlistChangeListener wishlistChangeListener;

    public ProductCardAdapter() {
        this(false, false, null);
    }

    public ProductCardAdapter(boolean horizontalMode) {
        this(horizontalMode, false, null);
    }

    public ProductCardAdapter(boolean horizontalMode, boolean usedDisplayMode) {
        this(horizontalMode, usedDisplayMode, null);
    }

    public ProductCardAdapter(boolean horizontalMode, boolean usedDisplayMode,
                              OnWishlistChangeListener wishlistChangeListener) {
        this.horizontalMode = horizontalMode;
        this.usedDisplayMode = usedDisplayMode;
        this.wishlistChangeListener = wishlistChangeListener;
    }

    public void setUsedDisplayMode(boolean usedDisplayMode) {
        this.usedDisplayMode = usedDisplayMode;
    }

    public void submitList(List<Product> newItems) {
        items.clear();
        if (newItems != null) {
            for (Product product : newItems) {
                if (product != null) {
                    items.add(product);
                }
            }
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ProductViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemProductCardBinding binding = ItemProductCardBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);

        ViewGroup.LayoutParams rawParams = binding.getRoot().getLayoutParams();
        if (rawParams instanceof ViewGroup.MarginLayoutParams) {
            ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) rawParams;
            lp.width = horizontalMode
                    ? dpToPx(parent.getContext(), 172)
                    : ViewGroup.LayoutParams.MATCH_PARENT;
            binding.getRoot().setLayoutParams(lp);
        }
        return new ProductViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull ProductViewHolder holder, int position) {
        Product product = items.get(position);
        Context context = holder.itemView.getContext();
        ItemProductCardBinding b = holder.binding;

        MotionKit.attachSpringPress(holder.itemView);

        Glide.with(context)
                .load(product.getThumbnailUrl())
                .diskCacheStrategy(DiskCacheStrategy.ALL)
                .transition(DrawableTransitionOptions.withCrossFade(200))
                .placeholder(R.drawable.ic_image_placeholder)
                .error(R.drawable.ic_image_placeholder)
                .into(b.ivThumbnail);

        String promoBadge = product.getPromoBadge().trim();
        if (!promoBadge.isEmpty()) {
            b.tvPromoBadge.setVisibility(View.VISIBLE);
            b.tvPromoBadge.setText(promoBadge);
            b.tvPromoBadge.setBackgroundResource(
                    "HOT".equalsIgnoreCase(promoBadge)
                            ? R.drawable.bg_badge_hot
                            : R.drawable.bg_badge_gift);
        } else {
            b.tvPromoBadge.setVisibility(View.GONE);
        }

        if (product.getUsedCount() > 0) {
            b.tvUsedBadge.setVisibility(View.VISIBLE);
            b.tvUsedBadge.setText("Hàng cũ (" + product.getUsedCount() + ")");
        } else {
            b.tvUsedBadge.setVisibility(View.GONE);
        }

        String brandName = product.getBrandName().trim();
        if (!brandName.isEmpty()) {
            b.tvBrand.setVisibility(View.VISIBLE);
            b.tvBrand.setText(brandName);
        } else {
            b.tvBrand.setVisibility(View.GONE);
        }

        b.tvProductName.setText(product.getName());

        long finalOfficial = product.getFinalOfficialPrice();
        if (usedDisplayMode && product.getUsedCount() > 0 && product.getMinUsedPrice() > 0) {
            b.tvPrimaryPrice.setText("Cũ từ " + CurrencyFormatter.formatVnd(product.getMinUsedPrice()));
            b.tvOriginalPrice.setVisibility(View.GONE);
            b.tvOriginalPrice.setPaintFlags(
                    b.tvOriginalPrice.getPaintFlags() & (~Paint.STRIKE_THRU_TEXT_FLAG));
            b.tvDiscountBadge.setVisibility(View.GONE);
            b.tvImportPrice.setVisibility(View.GONE);
        } else {
            b.tvPrimaryPrice.setText(CurrencyFormatter.formatVnd(finalOfficial));

            if (product.getOriginalPrice() > finalOfficial && finalOfficial > 0) {
                b.tvOriginalPrice.setVisibility(View.VISIBLE);
                b.tvOriginalPrice.setText(CurrencyFormatter.formatVnd(product.getOriginalPrice()));
                b.tvOriginalPrice.setPaintFlags(
                        b.tvOriginalPrice.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);

                int discountPct = CurrencyFormatter.calculateDiscountPercent(
                        product.getOriginalPrice(), finalOfficial);
                if (discountPct > 0) {
                    b.tvDiscountBadge.setVisibility(View.VISIBLE);
                    b.tvDiscountBadge.setText("-" + discountPct + "%");
                } else {
                    b.tvDiscountBadge.setVisibility(View.GONE);
                }
            } else {
                b.tvOriginalPrice.setVisibility(View.GONE);
                b.tvOriginalPrice.setPaintFlags(
                        b.tvOriginalPrice.getPaintFlags() & (~Paint.STRIKE_THRU_TEXT_FLAG));
                b.tvDiscountBadge.setVisibility(View.GONE);
            }

            if (product.getImportPrice() > 0) {
                b.tvImportPrice.setVisibility(View.VISIBLE);
                b.tvImportPrice.setText("Giá tốt: " + CurrencyFormatter.formatVnd(product.getFinalImportPrice()));
            } else {
                b.tvImportPrice.setVisibility(View.GONE);
            }
        }

        String giftSummary = product.getFirstGiftSummary().trim();
        if (!giftSummary.isEmpty()) {
            b.tvGiftSummary.setVisibility(View.VISIBLE);
            b.tvGiftSummary.setText("Quà: " + giftSummary);
        } else {
            b.tvGiftSummary.setVisibility(View.GONE);
        }

        SessionManager sessionManager = SessionManager.getInstance(context);
        bindWishlistIcon(b, context, sessionManager.isWishlisted(product.getId()));

        b.btnWishlist.setOnClickListener(v -> {
            int adapterPos = holder.getBindingAdapterPosition();
            if (adapterPos == RecyclerView.NO_POSITION) return;
            Product target = items.get(adapterPos);
            boolean added = new ProductRepository(context).toggleWishlistWithCloudSync(target.getId());
            bindWishlistIcon(b, context, added);
            b.btnWishlist.playBurst(added);
            if (wishlistChangeListener != null) {
                wishlistChangeListener.onWishlistChanged(target.getId(), added);
            }
        });

        holder.itemView.setOnClickListener(v -> {
            int adapterPos = holder.getBindingAdapterPosition();
            if (adapterPos == RecyclerView.NO_POSITION) return;
            Product target = items.get(adapterPos);
            Intent intent = new Intent(context, ProductDetailActivity.class);
            intent.putExtra(NavConstants.EXTRA_PRODUCT_ID, target.getId());
            if (context instanceof Activity) {
                MotionKit.startActivityWithSlide((Activity) context, intent);
            } else {
                context.startActivity(intent);
            }
        });
    }

    private void bindWishlistIcon(ItemProductCardBinding b, Context context, boolean wishlisted) {
        b.btnWishlist.setImageResource(
                wishlisted ? R.drawable.ic_heart_filled : R.drawable.ic_heart_outline);
        b.btnWishlist.setColorFilter(ContextCompat.getColor(
                context, wishlisted ? R.color.brand_orange : R.color.text_tertiary));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    private static int dpToPx(Context context, int dp) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, dp, context.getResources().getDisplayMetrics()));
    }

    static class ProductViewHolder extends RecyclerView.ViewHolder {
        final ItemProductCardBinding binding;

        ProductViewHolder(ItemProductCardBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
