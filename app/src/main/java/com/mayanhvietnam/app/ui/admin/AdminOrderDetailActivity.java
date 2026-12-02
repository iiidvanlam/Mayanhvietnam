package com.mayanhvietnam.app.ui.admin;

import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.Toast;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import com.mayanhvietnam.app.R;
import com.mayanhvietnam.app.data.local.SessionManager;
import com.mayanhvietnam.app.data.model.Order;
import com.mayanhvietnam.app.data.remote.ResultCallback;
import com.mayanhvietnam.app.data.repository.OrderAdminRepository;
import com.mayanhvietnam.app.databinding.ActivityAdminOrderDetailBinding;
import com.mayanhvietnam.app.data.model.AuthModels;
import com.mayanhvietnam.app.util.OrderShippingPolicy;
import com.mayanhvietnam.app.ui.account.OrderItemAdapter;
import com.mayanhvietnam.app.ui.animation.MotionKit;
import com.mayanhvietnam.app.ui.common.EdgeToEdgeHelper;
import com.mayanhvietnam.app.ui.common.NavConstants;
import com.mayanhvietnam.app.util.CurrencyFormatter;
import com.mayanhvietnam.app.util.PaymentRoutePolicy;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

public class AdminOrderDetailActivity extends AppCompatActivity {

    private ActivityAdminOrderDetailBinding binding;
    private OrderAdminRepository orderAdminRepository;
    private Order currentOrder;
    private String[] statusCodes;
    private String[] statusLabels;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        MotionKit.applyActivitySlideEnter(this);
        if (!SessionManager.getInstance(this).isAdmin()) {
            Toast.makeText(this, "Không có quyền Admin.", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        binding = ActivityAdminOrderDetailBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        EdgeToEdgeHelper.enable(this, false, true);
        EdgeToEdgeHelper.applyHeaderInsets(binding.layoutToolbar);
        EdgeToEdgeHelper.applyScrollableInsets(binding.scrollOrderDetail);

        orderAdminRepository = new OrderAdminRepository(this);
        statusCodes = getResources().getStringArray(R.array.order_status_codes);
        statusLabels = getResources().getStringArray(R.array.order_status_labels);

        ArrayAdapter<String> spinnerAdapter = new ArrayAdapter<>(
                this, android.R.layout.simple_spinner_dropdown_item, statusLabels);
        binding.spinnerOrderStatus.setAdapter(spinnerAdapter);

        binding.btnBack.setOnClickListener(v -> MotionKit.finishWithSlide(this));

        if (getIntent() != null && getIntent().hasExtra(NavConstants.EXTRA_ORDER)) {
            currentOrder = androidx.core.content.IntentCompat.getSerializableExtra(
                    getIntent(), NavConstants.EXTRA_ORDER, Order.class);
        }

        if (currentOrder == null) {
            Toast.makeText(this, "Không tìm thấy thông tin đơn hàng.", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        binding.swipeRefresh.setColorSchemeResources(R.color.brand_orange);
        binding.swipeRefresh.setOnRefreshListener(this::refreshOrderFromServer);
        MotionKit.attachSpringPress(binding.btnUpdateStatus, binding.btnConfirmManualDeposit);

        bindOrderDetails(currentOrder);
        binding.btnUpdateStatus.setOnClickListener(v -> saveUpdatedStatus());
        binding.btnConfirmManualDeposit.setOnClickListener(v -> confirmManualDeposit());
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshOrderFromServer();
    }

    private void refreshOrderFromServer() {
        if (currentOrder == null || currentOrder.getId() <= 0 || binding == null) return;
        orderAdminRepository.getOrderById(currentOrder.getId(), new ResultCallback<Order>() {
            @Override
            public void onSuccess(Order data) {
                if (isFinishing() || isDestroyed() || binding == null) return;
                binding.swipeRefresh.setRefreshing(false);
                if (data != null) {
                    currentOrder = data;
                    bindOrderDetails(currentOrder);
                }
            }

            @Override
            public void onError(String errorMessage) {
                if (isFinishing() || isDestroyed() || binding == null) return;
                binding.swipeRefresh.setRefreshing(false);
            }
        });
    }

    private void bindOrderDetails(Order order) {
        binding.tvHeaderOrderCode.setText("Đơn hàng " + order.getOrderCode());
        binding.tvDetailCustomerName.setText("Khách hàng: "
                + order.getSalutation() + " " + order.getCustomerName());
        binding.tvDetailCustomerPhone.setText("Số điện thoại: " + order.getCustomerPhone());
        binding.tvDetailCustomerEmail.setText("Email: "
                + (order.getCustomerEmail().isEmpty() ? "Không cung cấp" : order.getCustomerEmail()));
        binding.tvDetailShippingAddress.setText("Địa chỉ giao: " + order.getShippingAddress());
        binding.tvDetailPaymentMethod.setText("Phương thức: " + order.getPaymentMethodDisplay());
        renderPaymentState(order);
        binding.tvDetailNote.setText("Ghi chú: "
                + (order.getNote().isEmpty() ? "Không có ghi chú" : order.getNote()));

        for (int i = 0; i < statusCodes.length; i++) {
            if (statusCodes[i].equalsIgnoreCase(order.getStatus())) {
                binding.spinnerOrderStatus.setSelection(i);
                break;
            }
        }

        OrderItemAdapter itemAdapter = new OrderItemAdapter(order.getOrderItems());
        binding.rvOrderDetailItems.setLayoutManager(new LinearLayoutManager(this));
        binding.rvOrderDetailItems.setAdapter(itemAdapter);

        binding.tvDetailSubtotal.setText("Tạm tính: "
                + CurrencyFormatter.formatVndAllowZero(order.getSubtotal()));
        binding.tvDetailDiscount.setText("Giảm giá: -"
                + CurrencyFormatter.formatVndAllowZero(order.getDiscountTotal()));
        binding.tvDetailTotal.setText("Tổng thanh toán: "
                + CurrencyFormatter.formatVndAllowZero(order.getTotalAmount()));
    }

    private void renderPaymentState(Order order) {
        boolean isReviewStatus = "review_required".equalsIgnoreCase(order.getPaymentStatus());
        boolean isRefunded = "refunded".equalsIgnoreCase(order.getPaymentStatus());
        boolean depositConfirmed = OrderShippingPolicy.canShip(order.getPaymentStatus());
        String txnNo = order.getVnpayTransactionNo().trim();
        if (txnNo.isEmpty()) txnNo = "Chưa có";
        String paymentSummary;
        if (isReviewStatus) {
            paymentSummary = getString(
                    R.string.admin_payment_review_summary,
                    order.getPaymentStatusDisplay(),
                    CurrencyFormatter.formatVndAllowZero(order.getDepositAmount()),
                    CurrencyFormatter.formatVndAllowZero(order.getRemainingAmount()),
                    txnNo);
        } else if (order.isPaymentReviewRequired()) {
            paymentSummary = getString(
                    R.string.admin_payment_duplicate_summary,
                    order.getPaymentStatusDisplay(),
                    CurrencyFormatter.formatVndAllowZero(order.getDepositAmount()),
                    CurrencyFormatter.formatVndAllowZero(order.getRemainingAmount()),
                    txnNo);
        } else {
            int summaryResource = isRefunded
                    ? R.string.admin_payment_refunded_summary
                    : depositConfirmed
                    ? R.string.admin_payment_state_summary
                    : R.string.admin_payment_unpaid_summary;
            paymentSummary = getString(
                    summaryResource,
                    order.getPaymentStatusDisplay(),
                    CurrencyFormatter.formatVndAllowZero(order.getDepositAmount()),
                    CurrencyFormatter.formatVndAllowZero(order.getRemainingAmount()));
        }
        binding.tvDetailPaymentState.setText(paymentSummary);
        binding.tvDetailPaymentState.setTextColor(getColor(
                OrderShippingPolicy.canShipOrder(order)
                        ? R.color.success_green
                        : R.color.brand_orange_dark));
        boolean canConfirmManualDeposit = !PaymentRoutePolicy.usesVnPayForDeposit(order.getPaymentMethod())
                && order.getDepositAmount() > 0
                && !depositConfirmed
                && !isRefunded
                && !"cancelled".equalsIgnoreCase(order.getStatus())
                && !isReviewStatus
                && !order.isPaymentReviewRequired();
        binding.btnConfirmManualDeposit.setEnabled(true);
        binding.btnConfirmManualDeposit.setVisibility(
                canConfirmManualDeposit ? android.view.View.VISIBLE : android.view.View.GONE);
    }

    private void confirmManualDeposit() {
        if (currentOrder == null) return;
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.admin_confirm_manual_deposit)
                .setMessage(R.string.admin_manual_deposit_confirm_message)
                .setNegativeButton(R.string.btn_cancel, null)
                .setPositiveButton(R.string.btn_confirm,
                        (dialog, which) -> submitManualDepositConfirmation())
                .show();
    }

    private void submitManualDepositConfirmation() {
        binding.btnConfirmManualDeposit.setEnabled(false);
        orderAdminRepository.confirmManualDeposit(
                currentOrder.getOrderCode(),
                new ResultCallback<AuthModels.ManualDepositConfirmationResponse>() {
                    @Override
                    public void onSuccess(AuthModels.ManualDepositConfirmationResponse data) {
                        if (isFinishing() || isDestroyed() || binding == null) return;
                        currentOrder.setPaymentStatus(data.paymentStatus);
                        currentOrder.setStatus(data.status);
                        renderPaymentState(currentOrder);
                        binding.spinnerOrderStatus.setSelection(indexOfStatus(currentOrder.getStatus()));
                        Toast.makeText(AdminOrderDetailActivity.this,
                                R.string.admin_manual_deposit_confirmed, Toast.LENGTH_SHORT).show();
                    }

                    @Override
                    public void onError(String errorMessage) {
                        if (isFinishing() || isDestroyed() || binding == null) return;
                        binding.btnConfirmManualDeposit.setEnabled(true);
                        Toast.makeText(AdminOrderDetailActivity.this,
                                errorMessage, Toast.LENGTH_LONG).show();
                    }
                });
    }

    private void saveUpdatedStatus() {
        int pos = Math.max(0, binding.spinnerOrderStatus.getSelectedItemPosition());
        String newStatusCode = statusCodes[pos];

        if (("shipping".equals(newStatusCode) || "completed".equals(newStatusCode))
                && !newStatusCode.equals(currentOrder.getStatus())
                && !OrderShippingPolicy.canShipOrder(currentOrder)) {
            binding.spinnerOrderStatus.setSelection(indexOfStatus(currentOrder.getStatus()));
            boolean blockedByReview = currentOrder.isPaymentReviewRequired()
                    || "review_required".equalsIgnoreCase(currentOrder.getPaymentStatus());
            Toast.makeText(this,
                    blockedByReview
                            ? R.string.admin_shipping_blocked_review
                            : R.string.admin_shipping_requires_deposit,
                    Toast.LENGTH_LONG).show();
            return;
        }

        binding.btnUpdateStatus.setEnabled(false);
        binding.btnUpdateStatus.setText("Đang lưu…");

        orderAdminRepository.updateOrderStatus(currentOrder.getId(), newStatusCode,
                new ResultCallback<Order>() {
                    @Override
                    public void onSuccess(Order data) {
                        if (isFinishing() || isDestroyed() || binding == null) return;
                        binding.btnUpdateStatus.setEnabled(true);
                        binding.btnUpdateStatus.setText("Cập nhật");
                        if (data != null) {
                            currentOrder.setStatus(data.getStatus());
                            currentOrder.setPaymentStatus(data.getPaymentStatus());
                            currentOrder.setPaymentReviewRequired(data.isPaymentReviewRequired());
                        } else {
                            currentOrder.setStatus(newStatusCode);
                        }
                        renderPaymentState(currentOrder);
                        binding.spinnerOrderStatus.setSelection(indexOfStatus(currentOrder.getStatus()));
                        Toast.makeText(AdminOrderDetailActivity.this,
                                "Đã cập nhật trạng thái đơn: " + currentOrder.getStatusDisplay(),
                                Toast.LENGTH_SHORT).show();
                    }

                    @Override
                    public void onError(String errorMessage) {
                        if (isFinishing() || isDestroyed() || binding == null) return;
                        binding.btnUpdateStatus.setEnabled(true);
                        binding.btnUpdateStatus.setText("Cập nhật");
                        Toast.makeText(AdminOrderDetailActivity.this,
                                errorMessage, Toast.LENGTH_LONG).show();
                    }
                });
    }

    private int indexOfStatus(String status) {
        for (int i = 0; i < statusCodes.length; i++) {
            if (statusCodes[i].equalsIgnoreCase(status)) return i;
        }
        return 0;
    }
}
