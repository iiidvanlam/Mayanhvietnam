package com.mayanhvietnam.app.ui.admin;

import android.view.LayoutInflater;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.bumptech.glide.Glide;
import com.mayanhvietnam.app.R;
import com.mayanhvietnam.app.data.model.Product;
import com.mayanhvietnam.app.databinding.ItemAdminProductBinding;
import com.mayanhvietnam.app.util.CurrencyFormatter;
import java.util.ArrayList;
import java.util.List;

public class AdminProductAdapter extends RecyclerView.Adapter<AdminProductAdapter.ViewHolder> {

    public interface OnAdminProductActionListener {
        void onEditProduct(Product product);
        void onManageUsedUnits(Product product);
        void onToggleProductActive(Product product);
    }

    private final List<Product> products = new ArrayList<>();
    private final OnAdminProductActionListener listener;

    public AdminProductAdapter(OnAdminProductActionListener listener) {
        this.listener = listener;
    }

    public void setProducts(List<Product> newList) {
        products.clear();
        if (newList != null) {
            products.addAll(newList);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemAdminProductBinding binding = ItemAdminProductBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new ViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Product product = products.get(position);
        holder.bind(product, listener);
    }

    @Override
    public int getItemCount() {
        return products.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        private final ItemAdminProductBinding binding;

        ViewHolder(ItemAdminProductBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(Product product, OnAdminProductActionListener listener) {
            binding.tvSku.setText("SKU: " + product.getSku());
            binding.tvProductName.setText(product.getName());
            binding.tvPrice.setText(CurrencyFormatter.formatVnd(product.getFinalOfficialPrice()));
            binding.tvStockSummary.setText("Kho mới: " + product.getStockQuantity()
                    + " | Máy cũ: " + product.getUsedCount());

            boolean active = product.isActive();
            binding.tvActiveBadge.setText(active ? "Đang bán" : "Đã ẩn");
            binding.tvActiveBadge.setBackgroundResource(
                    active ? R.drawable.bg_badge_gift : R.drawable.bg_badge_used);
            binding.btnToggleActive.setText(active ? "Ẩn" : "Mở bán");

            Glide.with(binding.ivThumbnail.getContext())
                    .load(product.getThumbnailUrl())
                    .placeholder(R.drawable.ic_image_placeholder)
                    .error(R.drawable.ic_image_placeholder)
                    .centerCrop()
                    .into(binding.ivThumbnail);

            binding.btnUsedUnits.setText("Máy cũ (" + product.getUsedCount() + ")");
            binding.btnUsedUnits.setOnClickListener(v -> {
                if (listener != null) listener.onManageUsedUnits(product);
            });
            binding.btnEdit.setOnClickListener(v -> {
                if (listener != null) listener.onEditProduct(product);
            });
            binding.btnToggleActive.setOnClickListener(v -> {
                if (listener != null) listener.onToggleProductActive(product);
            });
        }
    }
}
