package com.mayanhvietnam.app.ui.admin;

import android.view.LayoutInflater;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.mayanhvietnam.app.R;
import com.mayanhvietnam.app.data.model.Order;
import com.mayanhvietnam.app.databinding.ItemAdminOrderBinding;
import com.mayanhvietnam.app.ui.account.OrderAdapter;
import com.mayanhvietnam.app.ui.animation.MotionKit;
import com.mayanhvietnam.app.util.CurrencyFormatter;
import com.mayanhvietnam.app.util.DateCountdownUtil;
import java.util.ArrayList;
import java.util.List;

public class AdminOrderAdapter extends RecyclerView.Adapter<AdminOrderAdapter.ViewHolder> {

    public interface OnAdminOrderClickListener {
        void onOrderClick(Order order);
    }

    private final List<Order> orders = new ArrayList<>();
    private final OnAdminOrderClickListener listener;

    public AdminOrderAdapter(OnAdminOrderClickListener listener) {
        this.listener = listener;
    }

    public void setOrders(List<Order> newOrders) {
        orders.clear();
        if (newOrders != null) {
            orders.addAll(newOrders);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemAdminOrderBinding binding = ItemAdminOrderBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new ViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        holder.bind(orders.get(position), listener);
    }

    @Override
    public int getItemCount() {
        return orders.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        private final ItemAdminOrderBinding binding;

        ViewHolder(ItemAdminOrderBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(Order order, OnAdminOrderClickListener listener) {
            MotionKit.attachSpringPress(binding.getRoot());
            binding.tvOrderCode.setText(order.getOrderCode());
            binding.tvOrderStatus.setText(order.getStatusDisplay());

            String status = order.getStatus();
            if ("cancelled".equals(status)) {
                binding.tvOrderStatus.setBackgroundResource(R.drawable.bg_badge_hot);
            } else if ("completed".equals(status)) {
                binding.tvOrderStatus.setBackgroundResource(R.drawable.bg_badge_used);
            } else {
                binding.tvOrderStatus.setBackgroundResource(R.drawable.bg_badge_gift);
            }

            binding.tvCustomerInfo.setText(order.getSalutation() + " "
                    + order.getCustomerName() + " • " + order.getCustomerPhone());
            binding.tvShippingAddress.setText(order.getShippingAddress());
            OrderAdapter.bindDepositInfo(binding.tvDepositStatus, order);

            String dateStr = DateCountdownUtil.formatVietnameseDate(order.getCreatedAt());
            int itemCount = order.getOrderItems().size();
            binding.tvOrderDateItems.setText((dateStr.isEmpty() ? "Đơn mới" : dateStr)
                    + " • " + itemCount + " mặt hàng • " + order.getPaymentMethodDisplay());

            binding.tvOrderTotal.setText(CurrencyFormatter.formatVndAllowZero(order.getTotalAmount()));

            binding.getRoot().setOnClickListener(v -> {
                if (listener != null) listener.onOrderClick(order);
            });
        }
    }
}
