package com.mayanhvietnam.app.ui.account;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;
import androidx.recyclerview.widget.RecyclerView;
import com.bumptech.glide.Glide;
import com.mayanhvietnam.app.R;
import com.mayanhvietnam.app.data.model.Order;
import com.mayanhvietnam.app.data.model.OrderItem;
import com.mayanhvietnam.app.databinding.ItemOrderBinding;
import com.mayanhvietnam.app.ui.animation.MotionKit;
import com.mayanhvietnam.app.util.CurrencyFormatter;
import com.mayanhvietnam.app.util.DateCountdownUtil;
import com.mayanhvietnam.app.util.OrderShippingPolicy;
import java.util.ArrayList;
import java.util.List;

public class OrderAdapter extends RecyclerView.Adapter<OrderAdapter.ViewHolder> {

    public interface OnOrderClickListener {
        void onOrderClick(Order order);
    }

    private final List<Order> orders = new ArrayList<>();
    private final OnOrderClickListener listener;

    public OrderAdapter(OnOrderClickListener listener) {
        this.listener = listener;
    }

    public void submitList(List<Order> newOrders) {
        orders.clear();
        if (newOrders != null) {
            orders.addAll(newOrders);
        }
        notifyDataSetChanged();
    }

    public static void bindStatusBadge(TextView tv, String status) {
        Context ctx = tv.getContext();
        int colorRes;
        int labelRes;
        String safeStatus = status != null ? status : "pending";
        switch (safeStatus) {
            case "confirmed":
                labelRes = R.string.status_confirmed;
                colorRes = R.color.info_blue;
                break;
            case "shipping":
                labelRes = R.string.status_shipping;
                colorRes = R.color.brand_orange;
                break;
            case "completed":
                labelRes = R.string.status_completed;
                colorRes = R.color.success_green;
                break;
            case "cancelled":
                labelRes = R.string.status_cancelled;
                colorRes = R.color.error_red;
                break;
            default:
                labelRes = R.string.status_pending;
                colorRes = R.color.warning_amber_dark;
                break;
        }
        int color = ContextCompat.getColor(ctx, colorRes);
        tv.setText(labelRes);
        tv.setTextColor(color);

        float radiusPx = TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, 6f, ctx.getResources().getDisplayMetrics());
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(radiusPx);
        bg.setColor(ColorUtils.setAlphaComponent(color, 30));
        tv.setBackground(bg);
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemOrderBinding binding = ItemOrderBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new ViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Order order = orders.get(position);
        MotionKit.attachSpringPress(holder.itemView);
        holder.binding.tvOrderCode.setText(order.getOrderCode());
        bindStatusBadge(holder.binding.tvOrderStatus, order.getStatus());

        String date = DateCountdownUtil.formatVietnameseDate(order.getCreatedAt());
        holder.binding.tvOrderDate.setText(date.isEmpty() ? "" : "Ngày đặt: " + date);

        List<OrderItem> items = order.getOrderItems();
        if (!items.isEmpty()) {
            OrderItem first = items.get(0);
            String thumb = first.getThumbnailSnapshot();
            if (thumb.isEmpty()) {
                holder.binding.ivFirstItemThumb.setImageResource(R.drawable.ic_image_placeholder);
            } else {
                Glide.with(holder.itemView.getContext())
                        .load(thumb)
                        .placeholder(R.drawable.ic_image_placeholder)
                        .error(R.drawable.ic_image_placeholder)
                        .into(holder.binding.ivFirstItemThumb);
            }
            String summary = first.getProductNameSnapshot();
            if (items.size() > 1) {
                summary += " (+ " + (items.size() - 1) + " sản phẩm khác)";
            }
            holder.binding.tvItemsSummary.setText(summary);
        } else {
            holder.binding.ivFirstItemThumb.setImageResource(R.drawable.ic_image_placeholder);
            holder.binding.tvItemsSummary.setText("Đơn hàng " + order.getOrderCode());
        }

        holder.binding.tvPaymentMethod.setText(order.getPaymentMethodDisplay());
        bindDepositInfo(holder.binding.tvPaymentDepositInfo, order);

        int totalQty = 0;
        for (OrderItem oi : items) {
            totalQty += oi.getQuantity();
        }
        holder.binding.tvItemCount.setText(totalQty + " sản phẩm");
        holder.binding.tvOrderTotal.setText(CurrencyFormatter.formatVndAllowZero(order.getTotalAmount()));

        holder.itemView.setOnClickListener(v -> {
            int pos = holder.getBindingAdapterPosition();
            if (pos != RecyclerView.NO_POSITION && listener != null) {
                listener.onOrderClick(orders.get(pos));
            }
        });
    }

    public static void bindDepositInfo(TextView tv, Order order) {
        Context ctx = tv.getContext();
        String depositStr = CurrencyFormatter.formatVndAllowZero(order.getDepositAmount());
        boolean needsReview = order.isPaymentReviewRequired()
                || "review_required".equalsIgnoreCase(order.getPaymentStatus());
        boolean paid = OrderShippingPolicy.canShipOrder(order);
        boolean refunded = "refunded".equalsIgnoreCase(order.getPaymentStatus());

        if (needsReview) {
            tv.setText("Cọc " + depositStr + " • Cần đối soát VNPay");
            tv.setTextColor(ContextCompat.getColor(ctx, R.color.warning_amber_dark));
        } else if (refunded) {
            tv.setText("Đã hoàn tiền cọc " + depositStr);
            tv.setTextColor(ContextCompat.getColor(ctx, R.color.text_secondary));
        } else if (paid) {
            tv.setText("Đã cọc " + depositStr + " (" + order.getPaymentStatusDisplay() + ")");
            tv.setTextColor(ContextCompat.getColor(ctx, R.color.success_green));
        } else {
            tv.setText("Cần cọc " + depositStr + " • " + order.getPaymentStatusDisplay());
            tv.setTextColor(ContextCompat.getColor(ctx, R.color.brand_orange_dark));
        }
    }

    @Override
    public int getItemCount() {
        return orders.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final ItemOrderBinding binding;

        ViewHolder(ItemOrderBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
