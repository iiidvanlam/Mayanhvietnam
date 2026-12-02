package com.mayanhvietnam.app.ui.account;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.mayanhvietnam.app.R;
import com.mayanhvietnam.app.data.model.Branch;
import com.mayanhvietnam.app.databinding.ItemBranchBinding;
import java.util.ArrayList;
import java.util.List;

public class BranchAdapter extends RecyclerView.Adapter<BranchAdapter.BranchViewHolder> {

    public interface BranchActionListener {
        void onCallBranch(Branch branch);
        void onZaloBranch(Branch branch);
        void onOpenMaps(Branch branch);
    }

    private final List<Branch> items = new ArrayList<>();
    private final BranchActionListener listener;

    public BranchAdapter(BranchActionListener listener) {
        this.listener = listener;
    }

    public void submitList(List<Branch> newItems) {
        items.clear();
        if (newItems != null) {
            for (Branch branch : newItems) {
                if (branch != null) {
                    items.add(branch);
                }
            }
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public BranchViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemBranchBinding binding = ItemBranchBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new BranchViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull BranchViewHolder holder, int position) {
        Branch branch = items.get(position);
        ItemBranchBinding b = holder.binding;

        b.tvBranchName.setText(branch.getName());
        String city = branch.getCity().trim();
        if (city.isEmpty()) {
            b.tvBranchCity.setVisibility(View.GONE);
        } else {
            b.tvBranchCity.setVisibility(View.VISIBLE);
            b.tvBranchCity.setText(city);
        }

        b.tvBranchAddress.setText("Địa chỉ: " + branch.getAddress());
        b.tvBranchHours.setText("Giờ mở cửa: " + branch.getOpeningHours());
        String rawPhone = branch.getPhone();
        String displayPhone = isPlaceholderPhone(rawPhone)
                ? holder.itemView.getContext().getString(R.string.hotline_display) + " (Tổng đài)"
                : rawPhone;
        b.tvBranchPhone.setText("Hotline: " + displayPhone);

        b.btnCall.setOnClickListener(v -> {
            if (listener != null) listener.onCallBranch(branch);
        });
        b.btnZalo.setOnClickListener(v -> {
            if (listener != null) listener.onZaloBranch(branch);
        });
        b.btnMaps.setOnClickListener(v -> {
            if (listener != null) listener.onOpenMaps(branch);
        });
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    public static boolean isPlaceholderPhone(String phone) {
        if (phone == null) return true;
        String digits = phone.replaceAll("[^0-9]", "");
        return digits.isEmpty() || digits.matches("^090000000\\d$");
    }

    static class BranchViewHolder extends RecyclerView.ViewHolder {
        final ItemBranchBinding binding;

        BranchViewHolder(ItemBranchBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
