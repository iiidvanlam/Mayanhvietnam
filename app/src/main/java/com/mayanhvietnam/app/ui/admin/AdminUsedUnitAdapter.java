package com.mayanhvietnam.app.ui.admin;

import android.view.LayoutInflater;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.mayanhvietnam.app.data.model.UsedUnit;
import com.mayanhvietnam.app.databinding.ItemAdminUsedUnitBinding;
import com.mayanhvietnam.app.util.CurrencyFormatter;
import java.util.ArrayList;
import java.util.List;

public class AdminUsedUnitAdapter extends RecyclerView.Adapter<AdminUsedUnitAdapter.ViewHolder> {

    public interface OnUsedUnitToggleListener {
        void onToggleAvailable(UsedUnit unit);
    }

    private final List<UsedUnit> items = new ArrayList<>();
    private final OnUsedUnitToggleListener listener;

    public AdminUsedUnitAdapter(OnUsedUnitToggleListener listener) {
        this.listener = listener;
    }

    public void setItems(List<UsedUnit> newItems) {
        items.clear();
        if (newItems != null) {
            items.addAll(newItems);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemAdminUsedUnitBinding binding = ItemAdminUsedUnitBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new ViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        holder.bind(items.get(position), listener);
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        private final ItemAdminUsedUnitBinding binding;

        ViewHolder(ItemAdminUsedUnitBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(UsedUnit unit, OnUsedUnitToggleListener listener) {
            binding.tvUsedGradeBranch.setText(unit.getConditionGrade() + " • " + unit.getBranchName());
            String shutter = unit.getShutterCount().isEmpty() ? "" : (" • " + unit.getShutterCount());
            binding.tvUsedPriceShutter.setText(CurrencyFormatter.formatVnd(unit.getPrice()) + shutter);
            binding.tvUsedStatus.setText((unit.isAvailable() ? "Đang sẵn hàng" : "Đã bán / Ẩn")
                    + " • BH " + unit.getWarrantyMonths() + " tháng");

            binding.btnToggleUsedAvailable.setText(unit.isAvailable() ? "Đánh dấu Đã bán" : "Mở bán lại");
            binding.btnToggleUsedAvailable.setOnClickListener(v -> {
                if (listener != null) listener.onToggleAvailable(unit);
            });
        }
    }
}
