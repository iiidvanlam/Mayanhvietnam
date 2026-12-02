package com.mayanhvietnam.app.ui.detail;

import android.view.LayoutInflater;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;
import com.mayanhvietnam.app.R;
import com.mayanhvietnam.app.databinding.ItemSpecRowBinding;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class SpecRowAdapter extends RecyclerView.Adapter<SpecRowAdapter.ViewHolder> {

    private final List<Map.Entry<String, String>> entries = new ArrayList<>();

    public SpecRowAdapter(Map<String, String> specsMap) {
        if (specsMap != null) {
            entries.addAll(specsMap.entrySet());
        }
    }

    public void updateSpecs(Map<String, String> specsMap) {
        entries.clear();
        if (specsMap != null) {
            entries.addAll(specsMap.entrySet());
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemSpecRowBinding binding = ItemSpecRowBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new ViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Map.Entry<String, String> entry = entries.get(position);
        holder.binding.tvSpecKey.setText(entry.getKey() != null ? entry.getKey() : "");
        holder.binding.tvSpecValue.setText(entry.getValue() != null ? entry.getValue() : "");

        int bgRes = (position % 2 == 0) ? R.color.card_surface : R.color.surface_subtle;
        holder.binding.layoutSpecRow.setBackgroundColor(
                ContextCompat.getColor(holder.itemView.getContext(), bgRes));
    }

    @Override
    public int getItemCount() {
        return entries.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final ItemSpecRowBinding binding;

        ViewHolder(ItemSpecRowBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
