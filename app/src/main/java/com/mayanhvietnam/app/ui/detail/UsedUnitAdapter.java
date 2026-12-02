package com.mayanhvietnam.app.ui.detail;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.mayanhvietnam.app.R;
import com.mayanhvietnam.app.data.model.Branch;
import com.mayanhvietnam.app.data.model.UsedUnit;
import com.mayanhvietnam.app.databinding.ItemUsedUnitBinding;
import com.mayanhvietnam.app.util.CurrencyFormatter;
import java.util.ArrayList;
import java.util.List;

public class UsedUnitAdapter extends RecyclerView.Adapter<UsedUnitAdapter.ViewHolder> {

    public interface OnUsedUnitActionListener {
        void onSelectUnit(UsedUnit unit);
        void onBuyUnit(UsedUnit unit);
    }

    private final List<UsedUnit> usedUnits = new ArrayList<>();
    private final OnUsedUnitActionListener listener;
    private long selectedUsedUnitId = -1L;

    public UsedUnitAdapter(List<UsedUnit> initialUnits, OnUsedUnitActionListener listener) {
        if (initialUnits != null) {
            this.usedUnits.addAll(initialUnits);
            if (!this.usedUnits.isEmpty()) {
                this.selectedUsedUnitId = this.usedUnits.get(0).getId();
            }
        }
        this.listener = listener;
    }

    public void submitList(List<UsedUnit> newUnits) {
        usedUnits.clear();
        if (newUnits != null) {
            usedUnits.addAll(newUnits);
        }
        selectedUsedUnitId = usedUnits.isEmpty() ? -1L : usedUnits.get(0).getId();
        notifyDataSetChanged();
    }

    public void setSelectedUsedUnitId(long usedUnitId) {
        this.selectedUsedUnitId = usedUnitId;
        notifyDataSetChanged();
    }

    public UsedUnit getSelectedUsedUnit() {
        for (UsedUnit unit : usedUnits) {
            if (unit.getId() == selectedUsedUnitId) {
                return unit;
            }
        }
        return usedUnits.isEmpty() ? null : usedUnits.get(0);
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemUsedUnitBinding binding = ItemUsedUnitBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new ViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        UsedUnit unit = usedUnits.get(position);
        boolean isSelected = unit.getId() == selectedUsedUnitId;

        holder.binding.layoutUsedUnitCard.setBackgroundResource(
                isSelected ? R.drawable.bg_btn_outline_orange : R.drawable.bg_card_rounded);

        holder.binding.tvConditionGrade.setText(unit.getConditionGrade());
        holder.binding.tvUsedPrice.setText(CurrencyFormatter.formatVnd(unit.getPrice()));

        String shutter = unit.getShutterCount().trim();
        String serial = unit.getSerialNumber().trim();
        StringBuilder meta = new StringBuilder();
        if (!shutter.isEmpty()) {
            meta.append("Số shot: ").append(shutter);
        }
        if (!serial.isEmpty()) {
            if (meta.length() > 0) meta.append("  •  ");
            meta.append("SN: ").append(serial);
        }
        if (meta.length() > 0) {
            holder.binding.tvShutterSerial.setVisibility(View.VISIBLE);
            holder.binding.tvShutterSerial.setText(meta.toString());
        } else {
            holder.binding.tvShutterSerial.setVisibility(View.GONE);
        }

        holder.binding.tvWarrantyTest.setText(
                "Bảo hành " + unit.getWarrantyMonths() + " tháng • Bao test " + unit.getTestDays() + " ngày");

        holder.binding.tvIncludedAccessories.setText("Phụ kiện: " + unit.getIncludedAccessories());

        String notes = unit.getNotes().trim();
        if (!notes.isEmpty()) {
            holder.binding.tvUsedNotes.setVisibility(View.VISIBLE);
            holder.binding.tvUsedNotes.setText("Ghi chú: " + notes);
        } else {
            holder.binding.tvUsedNotes.setVisibility(View.GONE);
        }

        holder.binding.tvBranchName.setText(unit.getBranchName());
        Branch branch = unit.getBranch();
        if (branch != null && !branch.getAddress().trim().isEmpty()) {
            holder.binding.tvBranchAddress.setVisibility(View.VISIBLE);
            holder.binding.tvBranchAddress.setText(branch.getAddress().trim());
        } else {
            holder.binding.tvBranchAddress.setVisibility(View.GONE);
        }

        boolean available = unit.isAvailable();
        holder.binding.btnBuyUsedUnit.setEnabled(available);
        holder.binding.btnBuyUsedUnit.setText(available ? "Chọn mua" : "Đã bán");

        holder.binding.layoutUsedUnitCard.setOnClickListener(v -> {
            int pos = holder.getBindingAdapterPosition();
            if (pos == RecyclerView.NO_POSITION) return;
            UsedUnit clicked = usedUnits.get(pos);
            selectedUsedUnitId = clicked.getId();
            notifyDataSetChanged();
            if (listener != null) {
                listener.onSelectUnit(clicked);
            }
        });

        holder.binding.btnBuyUsedUnit.setOnClickListener(v -> {
            int pos = holder.getBindingAdapterPosition();
            if (pos == RecyclerView.NO_POSITION) return;
            UsedUnit clicked = usedUnits.get(pos);
            if (!clicked.isAvailable()) return;
            selectedUsedUnitId = clicked.getId();
            notifyDataSetChanged();
            if (listener != null) {
                listener.onBuyUnit(clicked);
            }
        });
    }

    @Override
    public int getItemCount() {
        return usedUnits.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final ItemUsedUnitBinding binding;

        ViewHolder(ItemUsedUnitBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
