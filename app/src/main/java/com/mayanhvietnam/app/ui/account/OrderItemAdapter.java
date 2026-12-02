package com.mayanhvietnam.app.ui.account;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.bumptech.glide.Glide;
import com.mayanhvietnam.app.R;
import com.mayanhvietnam.app.data.model.OrderItem;
import com.mayanhvietnam.app.databinding.ItemOrderItemBinding;
import com.mayanhvietnam.app.util.CurrencyFormatter;
import java.util.ArrayList;
import java.util.List;

public class OrderItemAdapter extends RecyclerView.Adapter<OrderItemAdapter.ViewHolder> {

    private final List<OrderItem> items = new ArrayList<>();

    public OrderItemAdapter(List<OrderItem> orderItems) {
        if (orderItems != null) {
            this.items.addAll(orderItems);
        }
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemOrderItemBinding binding = ItemOrderItemBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new ViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        OrderItem item = items.get(position);
        String thumb = item.getThumbnailSnapshot();
        if (thumb.isEmpty()) {
            holder.binding.ivItemThumb.setImageResource(R.drawable.ic_image_placeholder);
        } else {
            Glide.with(holder.itemView.getContext())
                    .load(thumb)
                    .placeholder(R.drawable.ic_image_placeholder)
                    .error(R.drawable.ic_image_placeholder)
                    .into(holder.binding.ivItemThumb);
        }

        holder.binding.tvItemName.setText(item.getProductNameSnapshot());
        holder.binding.tvItemCondition.setText(item.getConditionLabel());

        String gift = item.getGiftSummary().trim();
        if (!gift.isEmpty()) {
            holder.binding.tvItemGift.setVisibility(View.VISIBLE);
            holder.binding.tvItemGift.setText("Quà: " + gift);
        } else {
            holder.binding.tvItemGift.setVisibility(View.GONE);
        }

        holder.binding.tvItemQty.setText("Số lượng: " + item.getQuantity());
        holder.binding.tvItemLineTotal.setText(CurrencyFormatter.formatVndAllowZero(item.getLineTotal()));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final ItemOrderItemBinding binding;

        ViewHolder(ItemOrderItemBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
