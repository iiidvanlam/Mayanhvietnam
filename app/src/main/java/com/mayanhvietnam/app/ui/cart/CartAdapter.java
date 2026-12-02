package com.mayanhvietnam.app.ui.cart;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Paint;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;
import com.bumptech.glide.Glide;
import com.mayanhvietnam.app.R;
import com.mayanhvietnam.app.data.model.CartItem;
import com.mayanhvietnam.app.databinding.ItemCartItemBinding;
import com.mayanhvietnam.app.ui.animation.MotionKit;
import com.mayanhvietnam.app.ui.common.NavConstants;
import com.mayanhvietnam.app.ui.detail.ProductDetailActivity;
import com.mayanhvietnam.app.util.CurrencyFormatter;
import java.util.ArrayList;
import java.util.List;

public class CartAdapter extends RecyclerView.Adapter<CartAdapter.ViewHolder> {

    public interface CartItemActionListener {
        void onIncreaseQty(int position, CartItem item);
        void onDecreaseQty(int position, CartItem item);
        void onRemoveItem(int position, CartItem item);
    }

    private final List<CartItem> items = new ArrayList<>();
    private final CartItemActionListener listener;

    public CartAdapter(CartItemActionListener listener) {
        this.listener = listener;
    }

    public void submitList(List<CartItem> newItems) {
        items.clear();
        if (newItems != null) {
            items.addAll(newItems);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemCartItemBinding binding = ItemCartItemBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new ViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        CartItem item = items.get(position);
        Context ctx = holder.itemView.getContext();

        String thumb = item.getThumbnailUrl();
        if (thumb.isEmpty()) {
            holder.binding.ivProductThumb.setImageResource(R.drawable.ic_image_placeholder);
        } else {
            Glide.with(ctx)
                    .load(thumb)
                    .placeholder(R.drawable.ic_image_placeholder)
                    .error(R.drawable.ic_image_placeholder)
                    .into(holder.binding.ivProductThumb);
        }

        holder.binding.tvProductName.setText(item.getProductName());
        holder.binding.tvConditionLabel.setText(item.getConditionLabel());

        if (item.isUsedItem()) {
            holder.binding.tvConditionLabel.setBackgroundResource(R.drawable.bg_badge_used);
            holder.binding.tvConditionLabel.setTextColor(ContextCompat.getColor(ctx, R.color.text_on_primary));
        } else {
            holder.binding.tvConditionLabel.setBackgroundColor(ContextCompat.getColor(ctx, R.color.brand_orange_tint));
            holder.binding.tvConditionLabel.setTextColor(ContextCompat.getColor(ctx, R.color.brand_orange_dark));
        }

        String gift = item.getGiftSummary().trim();
        if (!gift.isEmpty()) {
            holder.binding.tvGiftSummary.setVisibility(View.VISIBLE);
            holder.binding.tvGiftSummary.setText("Quà tặng: " + gift);
        } else {
            holder.binding.tvGiftSummary.setVisibility(View.GONE);
        }

        if (item.getDiscountAmount() > 0 && item.getUnitPrice() > 0) {
            long grossLine = item.getUnitPrice() * item.getQuantity();
            holder.binding.tvUnitPriceOriginal.setVisibility(View.VISIBLE);
            holder.binding.tvUnitPriceOriginal.setText(CurrencyFormatter.formatVndAllowZero(grossLine));
            holder.binding.tvUnitPriceOriginal.setPaintFlags(
                    holder.binding.tvUnitPriceOriginal.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
        } else {
            holder.binding.tvUnitPriceOriginal.setVisibility(View.GONE);
        }

        holder.binding.tvLineTotal.setText(CurrencyFormatter.formatVndAllowZero(item.getLineTotal()));

        if (item.isUsedItem()) {
            holder.binding.tvQty.setText("1");
            holder.binding.btnQtyIncrease.setEnabled(false);
            holder.binding.btnQtyIncrease.setAlpha(0.4f);
            holder.binding.btnQtyDecrease.setEnabled(false);
            holder.binding.btnQtyDecrease.setAlpha(0.4f);
            holder.binding.tvUsedQtyNote.setVisibility(View.VISIBLE);
        } else {
            int qty = item.getQuantity();
            holder.binding.tvQty.setText(String.valueOf(qty));
            holder.binding.btnQtyIncrease.setEnabled(true);
            holder.binding.btnQtyIncrease.setAlpha(1.0f);
            boolean canDecrease = qty > 1;
            holder.binding.btnQtyDecrease.setEnabled(canDecrease);
            holder.binding.btnQtyDecrease.setAlpha(canDecrease ? 1.0f : 0.4f);
            holder.binding.tvUsedQtyNote.setVisibility(View.GONE);
        }

        holder.binding.btnQtyIncrease.setOnClickListener(v -> {
            int pos = holder.getBindingAdapterPosition();
            if (pos == RecyclerView.NO_POSITION) return;
            CartItem clicked = items.get(pos);
            if (clicked.isUsedItem() || listener == null) return;
            listener.onIncreaseQty(pos, clicked);
        });

        holder.binding.btnQtyDecrease.setOnClickListener(v -> {
            int pos = holder.getBindingAdapterPosition();
            if (pos == RecyclerView.NO_POSITION) return;
            CartItem clicked = items.get(pos);
            if (clicked.isUsedItem() || clicked.getQuantity() <= 1 || listener == null) return;
            listener.onDecreaseQty(pos, clicked);
        });

        holder.binding.btnRemoveItem.setOnClickListener(v -> {
            int pos = holder.getBindingAdapterPosition();
            if (pos == RecyclerView.NO_POSITION || listener == null) return;
            listener.onRemoveItem(pos, items.get(pos));
        });

        View.OnClickListener openDetailClick = v -> {
            int pos = holder.getBindingAdapterPosition();
            if (pos == RecyclerView.NO_POSITION) return;
            CartItem clicked = items.get(pos);
            if (clicked.getProductId() <= 0L) return;
            Intent intent = new Intent(ctx, ProductDetailActivity.class);
            intent.putExtra(NavConstants.EXTRA_PRODUCT_ID, clicked.getProductId());
            if (ctx instanceof Activity) {
                MotionKit.startActivityWithSlide((Activity) ctx, intent);
            } else {
                ctx.startActivity(intent);
            }
        };
        holder.binding.ivProductThumb.setOnClickListener(openDetailClick);
        holder.binding.tvProductName.setOnClickListener(openDetailClick);
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final ItemCartItemBinding binding;

        ViewHolder(ItemCartItemBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
