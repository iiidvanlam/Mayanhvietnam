package com.mayanhvietnam.app.ui.detail;

import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.LayoutInflater;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;
import com.mayanhvietnam.app.R;
import com.mayanhvietnam.app.data.model.ProductVariant;
import com.mayanhvietnam.app.databinding.ItemVariantBinding;
import java.util.ArrayList;
import java.util.List;

public class VariantAdapter extends RecyclerView.Adapter<VariantAdapter.ViewHolder> {

    public interface OnVariantSelectedListener {
        void onVariantSelected(ProductVariant variant);
    }

    private final List<ProductVariant> variants = new ArrayList<>();
    private final OnVariantSelectedListener listener;
    private int selectedPosition = 0;

    public VariantAdapter(List<ProductVariant> initialVariants, OnVariantSelectedListener listener) {
        if (initialVariants != null) {
            this.variants.addAll(initialVariants);
        }
        this.listener = listener;
    }

    public void submitList(List<ProductVariant> newVariants) {
        variants.clear();
        if (newVariants != null) {
            variants.addAll(newVariants);
        }
        if (variants.isEmpty()) {
            selectedPosition = -1;
        } else {
            selectedPosition = 0;
            for (int i = 0; i < variants.size(); i++) {
                ProductVariant candidate = variants.get(i);
                if (candidate != null && candidate.getStockQuantity() > 0) {
                    selectedPosition = i;
                    break;
                }
            }
        }
        notifyDataSetChanged();
    }

    public ProductVariant getSelectedVariant() {
        if (selectedPosition >= 0 && selectedPosition < variants.size()) {
            return variants.get(selectedPosition);
        }
        return null;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemVariantBinding binding = ItemVariantBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new ViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        ProductVariant variant = variants.get(position);
        boolean isSelected = position == selectedPosition;

        holder.binding.layoutVariantChip.setSelected(isSelected);
        boolean inStock = variant.getStockQuantity() > 0;
        String label = variant.getLabel() + (inStock ? "" : " (Hết)");
        holder.binding.tvVariantLabel.setText(label);
        holder.binding.layoutVariantChip.setAlpha(inStock ? 1.0f : 0.55f);

        int dotColor = ContextCompat.getColor(holder.itemView.getContext(), R.color.dark_surface);
        String rawHex = variant.getColorHex();
        String hex = rawHex != null ? rawHex.trim() : "";
        if (!hex.isEmpty()) {
            if (!hex.startsWith("#")) {
                hex = "#" + hex;
            }
            try {
                dotColor = Color.parseColor(hex);
            } catch (IllegalArgumentException | IndexOutOfBoundsException e) {
                dotColor = ContextCompat.getColor(holder.itemView.getContext(), R.color.dark_surface);
            }
        }

        GradientDrawable dot = new GradientDrawable();
        dot.setShape(GradientDrawable.OVAL);
        dot.setColor(dotColor);
        dot.setStroke(2, ContextCompat.getColor(holder.itemView.getContext(), R.color.border_light));
        holder.binding.viewColorDot.setBackground(dot);

        holder.binding.layoutVariantChip.setOnClickListener(v -> {
            int pos = holder.getBindingAdapterPosition();
            if (pos == RecyclerView.NO_POSITION) return;
            int oldPos = selectedPosition;
            selectedPosition = pos;
            if (oldPos >= 0) {
                notifyItemChanged(oldPos);
            }
            notifyItemChanged(selectedPosition);
            if (listener != null) {
                listener.onVariantSelected(variants.get(pos));
            }
        });
    }

    @Override
    public int getItemCount() {
        return variants.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final ItemVariantBinding binding;

        ViewHolder(ItemVariantBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
