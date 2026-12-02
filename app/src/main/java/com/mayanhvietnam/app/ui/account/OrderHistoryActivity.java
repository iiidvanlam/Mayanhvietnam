package com.mayanhvietnam.app.ui.account;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.Toast;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.mayanhvietnam.app.R;
import com.mayanhvietnam.app.data.local.SessionManager;
import com.mayanhvietnam.app.data.model.AuthModels;
import com.mayanhvietnam.app.data.model.Order;
import com.mayanhvietnam.app.data.model.OrderItem;
import com.mayanhvietnam.app.data.model.Product;
import com.mayanhvietnam.app.data.remote.ResultCallback;
import com.mayanhvietnam.app.data.repository.OrderAdminRepository;
import com.mayanhvietnam.app.data.repository.ProductRepository;
import com.mayanhvietnam.app.databinding.ActivityOrderHistoryBinding;
import com.mayanhvietnam.app.databinding.DialogOrderDetailBinding;
import com.mayanhvietnam.app.ui.animation.MotionKit;
import com.mayanhvietnam.app.ui.cart.OrderSuccessActivity;
import com.mayanhvietnam.app.ui.common.EdgeToEdgeHelper;
import com.mayanhvietnam.app.ui.common.NavConstants;
import com.mayanhvietnam.app.util.CurrencyFormatter;
import com.mayanhvietnam.app.util.DateCountdownUtil;
import com.mayanhvietnam.app.util.OrderShippingPolicy;
import com.mayanhvietnam.app.util.PaymentRoutePolicy;
import com.mayanhvietnam.app.util.VnPayPaymentSessionStore;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public class OrderHistoryActivity extends AppCompatActivity {

    private ActivityOrderHistoryBinding binding;
    private SessionManager sessionManager;
    private OrderAdminRepository orderAdminRepository;
    private ProductRepository productRepository;
    private VnPayPaymentSessionStore paymentSessionStore;
    private OrderAdapter orderAdapter;
    private BottomSheetDialog activeDetailDialog;

    private final List<Order> allOrders = new ArrayList<>();
    private String searchQuery = "";
    private int selectedStatusChipId = R.id.chip_order_all;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        MotionKit.applyActivitySlideEnter(this);
        EdgeToEdgeHelper.enable(this, false, true);
        binding = ActivityOrderHistoryBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        EdgeToEdgeHelper.applyHeaderInsets(binding.layoutToolbar);
        EdgeToEdgeHelper.applyHorizontalCutoutInsets(binding.layoutFilterBar);
        EdgeToEdgeHelper.applyScrollableInsets(binding.rvOrders);

        sessionManager = SessionManager.getInstance(this);
        orderAdminRepository = new OrderAdminRepository(this);
        productRepository = new ProductRepository(this);
        paymentSessionStore = new VnPayPaymentSessionStore(this);

        binding.btnBack.setOnClickListener(v -> MotionKit.finishWithSlide(this));

        orderAdapter = new OrderAdapter(this::showOrderDetailDialog);
        binding.rvOrders.setLayoutManager(new LinearLayoutManager(this));
        binding.rvOrders.setAdapter(orderAdapter);

        binding.swipeRefresh.setColorSchemeResources(R.color.brand_orange);
        binding.swipeRefresh.setOnRefreshListener(this::loadOrders);

        View.OnClickListener openLogin = v -> {
            Intent intent = new Intent();
            intent.setClassName(this, NavConstants.CLASS_LOGIN);
            try {
                MotionKit.startActivityWithSlide(this, intent);
            } catch (ActivityNotFoundException e) {
                Toast.makeText(this, "Màn hình đăng nhập chưa sẵn sàng", Toast.LENGTH_SHORT).show();
            }
        };
        MotionKit.attachSpringPress(binding.btnLogin);
        binding.btnLogin.setOnClickListener(openLogin);
        binding.btnBannerLogin.setOnClickListener(openLogin);

        binding.etOrderSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override
            public void afterTextChanged(Editable s) {
                searchQuery = s != null ? s.toString().trim() : "";
                applyFilters();
            }
        });

        binding.chipGroupOrderStatus.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds != null && !checkedIds.isEmpty()) {
                selectedStatusChipId = checkedIds.get(0);
            } else {
                selectedStatusChipId = R.id.chip_order_all;
            }
            applyFilters();
        });
    }

    @Override
    protected void onStart() {
        super.onStart();
        loadOrders();
    }

    @Override
    protected void onDestroy() {
        if (activeDetailDialog != null) {
            if (activeDetailDialog.isShowing()) {
                activeDetailDialog.dismiss();
            }
            activeDetailDialog = null;
        }
        super.onDestroy();
    }

    private void loadOrders() {
        boolean loggedIn = sessionManager.isLoggedIn();
        List<Order> deviceOrders = paymentSessionStore.loadRecentOrders();

        if (!loggedIn && deviceOrders.isEmpty()) {
            binding.layoutLoginRequired.setVisibility(View.VISIBLE);
            binding.layoutFilterBar.setVisibility(View.GONE);
            binding.swipeRefresh.setVisibility(View.GONE);
            binding.layoutEmptyOrders.setVisibility(View.GONE);
            binding.shimmerOrders.setVisibility(View.GONE);
            binding.progressLoading.setVisibility(View.GONE);
            return;
        }

        binding.layoutLoginRequired.setVisibility(View.GONE);
        binding.layoutFilterBar.setVisibility(View.VISIBLE);
        binding.bannerGuestOrders.setVisibility(loggedIn ? View.GONE : View.VISIBLE);
        binding.swipeRefresh.setVisibility(View.VISIBLE);

        if (!loggedIn) {
            binding.shimmerOrders.setVisibility(View.GONE);
            binding.progressLoading.setVisibility(View.GONE);
            binding.swipeRefresh.setRefreshing(false);
            allOrders.clear();
            allOrders.addAll(deviceOrders);
            applyFilters();
            refreshDeviceOrdersFromEdgeStatus(deviceOrders);
            return;
        }

        if (!binding.swipeRefresh.isRefreshing() && allOrders.isEmpty()) {
            binding.shimmerOrders.setVisibility(View.VISIBLE);
            binding.rvOrders.setVisibility(View.GONE);
        }
        binding.progressLoading.setVisibility(View.GONE);
        binding.layoutEmptyOrders.setVisibility(View.GONE);

        orderAdminRepository.getCustomerOrders(new ResultCallback<List<Order>>() {
            @Override
            public void onSuccess(List<Order> data) {
                if (isFinishing() || isDestroyed()) return;
                binding.progressLoading.setVisibility(View.GONE);
                binding.swipeRefresh.setRefreshing(false);
                binding.shimmerOrders.setVisibility(View.GONE);

                Map<String, Order> mergedByCode = new LinkedHashMap<>();
                if (data != null) {
                    for (Order serverOrder : data) {
                        if (serverOrder == null || serverOrder.getOrderCode().isEmpty()) continue;
                        if (serverOrder.getPaymentAccessToken().isEmpty()) {
                            String localToken = paymentSessionStore.load(serverOrder.getOrderCode());
                            if (!localToken.isEmpty()) {
                                serverOrder.setPaymentAccessToken(localToken);
                            }
                        } else {
                            paymentSessionStore.saveOrderSnapshot(serverOrder);
                        }
                        mergedByCode.put(serverOrder.getOrderCode(), serverOrder);
                    }
                }
                List<Order> guestOnlyToRefresh = new ArrayList<>();
                for (Order localOrder : deviceOrders) {
                    if (localOrder != null && !localOrder.getOrderCode().isEmpty()
                            && !mergedByCode.containsKey(localOrder.getOrderCode())) {
                        mergedByCode.put(localOrder.getOrderCode(), localOrder);
                        guestOnlyToRefresh.add(localOrder);
                    }
                }

                allOrders.clear();
                allOrders.addAll(mergedByCode.values());
                applyFilters();
                if (!guestOnlyToRefresh.isEmpty()) {
                    refreshDeviceOrdersFromEdgeStatus(guestOnlyToRefresh);
                }
            }

            @Override
            public void onError(String errorMessage) {
                if (isFinishing() || isDestroyed()) return;
                binding.shimmerOrders.setVisibility(View.GONE);
                binding.progressLoading.setVisibility(View.GONE);
                binding.swipeRefresh.setRefreshing(false);
                if (allOrders.isEmpty() && !deviceOrders.isEmpty()) {
                    allOrders.addAll(deviceOrders);
                }
                applyFilters();
                Toast.makeText(OrderHistoryActivity.this, errorMessage, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void refreshDeviceOrdersFromEdgeStatus(List<Order> ordersToSync) {
        if (ordersToSync == null || ordersToSync.isEmpty()) return;
        int limit = Math.min(ordersToSync.size(), 10);
        for (int i = 0; i < limit; i++) {
            Order target = ordersToSync.get(i);
            if (target == null) continue;
            String code = target.getOrderCode();
            String token = target.getPaymentAccessToken();
            if (code.isEmpty() || token.isEmpty()) continue;

            orderAdminRepository.getVnPayPaymentStatus(code, token,
                    new ResultCallback<AuthModels.VnPayPaymentStatusResponse>() {
                        @Override
                        public void onSuccess(AuthModels.VnPayPaymentStatusResponse statusResp) {
                            if (isFinishing() || isDestroyed() || statusResp == null) return;
                            paymentSessionStore.updateFromPaymentStatus(statusResp);
                            for (Order existing : allOrders) {
                                if (code.equals(existing.getOrderCode())) {
                                    if (statusResp.paymentMethod != null && !statusResp.paymentMethod.isEmpty()) {
                                        existing.setPaymentMethod(statusResp.paymentMethod);
                                    }
                                    if (statusResp.paymentStatus != null && !statusResp.paymentStatus.isEmpty()) {
                                        existing.setPaymentStatus(statusResp.paymentStatus);
                                    }
                                    existing.setPaymentReviewRequired(statusResp.paymentReviewRequired);
                                    if (statusResp.status != null && !statusResp.status.isEmpty()) {
                                        existing.setStatus(statusResp.status);
                                    }
                                    if (statusResp.totalAmount > 0L) {
                                        existing.setTotalAmount(statusResp.totalAmount);
                                    }
                                    if (statusResp.depositAmount > 0L) {
                                        existing.setDepositAmount(statusResp.depositAmount);
                                    }
                                    existing.setRemainingAmount(statusResp.remainingAmount);
                                    break;
                                }
                            }
                            applyFilters();
                        }

                        @Override
                        public void onError(String message) {
                            // Keep cached snapshot when offline
                        }
                    });
        }
    }

    private void applyFilters() {
        if (binding == null) return;
        String q = searchQuery.toLowerCase(Locale.ROOT);
        List<Order> filtered = new ArrayList<>();
        for (Order order : allOrders) {
            if (order == null) continue;
            if (!q.isEmpty()) {
                boolean matchesCode = order.getOrderCode().toLowerCase(Locale.ROOT).contains(q);
                boolean matchesItem = false;
                for (OrderItem oi : order.getOrderItems()) {
                    if (oi != null && oi.getProductNameSnapshot().toLowerCase(Locale.ROOT).contains(q)) {
                        matchesItem = true;
                        break;
                    }
                }
                if (!matchesCode && !matchesItem) continue;
            }

            if (!matchesSelectedStatus(order)) {
                continue;
            }
            filtered.add(order);
        }

        orderAdapter.submitList(filtered);
        if (filtered.isEmpty()) {
            binding.rvOrders.setVisibility(View.GONE);
            binding.tvEmptyOrders.setText(allOrders.isEmpty()
                    ? "Bạn chưa có đơn hàng nào"
                    : "Không tìm thấy đơn hàng khớp bộ lọc");
            binding.layoutEmptyOrders.setVisibility(View.VISIBLE);
        } else {
            binding.layoutEmptyOrders.setVisibility(View.GONE);
            binding.rvOrders.setVisibility(View.VISIBLE);
        }
    }

    private boolean matchesSelectedStatus(Order order) {
        if (selectedStatusChipId == R.id.chip_order_all) {
            return true;
        }
        String st = order.getStatus().toLowerCase(Locale.ROOT);
        if (selectedStatusChipId == R.id.chip_order_unpaid) {
            return !"cancelled".equals(st) && !OrderShippingPolicy.canShipOrder(order);
        }
        if (selectedStatusChipId == R.id.chip_order_deposit_paid) {
            return !"cancelled".equals(st)
                    && !"shipping".equals(st)
                    && !"completed".equals(st)
                    && OrderShippingPolicy.canShipOrder(order);
        }
        if (selectedStatusChipId == R.id.chip_order_shipping) {
            return "shipping".equals(st);
        }
        if (selectedStatusChipId == R.id.chip_order_completed) {
            return "completed".equals(st);
        }
        if (selectedStatusChipId == R.id.chip_order_cancelled) {
            return "cancelled".equals(st);
        }
        return true;
    }

    private void showOrderDetailDialog(Order order) {
        if (order == null || isFinishing() || isDestroyed()) return;
        if (activeDetailDialog != null && activeDetailDialog.isShowing()) {
            activeDetailDialog.dismiss();
        }
        BottomSheetDialog dialog = new BottomSheetDialog(this);
        activeDetailDialog = dialog;
        DialogOrderDetailBinding detailBinding = DialogOrderDetailBinding.inflate(getLayoutInflater());
        dialog.setContentView(detailBinding.getRoot());
        EdgeToEdgeHelper.applyDialogInsets(dialog, detailBinding.getRoot(), detailBinding.getRoot());
        dialog.setOnDismissListener(d -> {
            if (activeDetailDialog == dialog) {
                activeDetailDialog = null;
            }
        });

        detailBinding.btnClose.setOnClickListener(v -> dialog.dismiss());
        detailBinding.tvDetailOrderCode.setText(order.getOrderCode());
        OrderAdapter.bindStatusBadge(detailBinding.tvDetailStatus, order.getStatus());

        String date = DateCountdownUtil.formatVietnameseDate(order.getCreatedAt());
        detailBinding.tvDetailDate.setText(date.isEmpty() ? "" : "Ngày đặt: " + date);

        if (!order.getCustomerName().isEmpty() || !order.getCustomerPhone().isEmpty()) {
            detailBinding.tvDetailCustomer.setVisibility(View.VISIBLE);
            detailBinding.tvDetailCustomer.setText(
                    order.getSalutation() + " " + order.getCustomerName() + " • " + order.getCustomerPhone());
        } else {
            detailBinding.tvDetailCustomer.setVisibility(View.GONE);
        }

        if (!order.getShippingAddress().isEmpty()) {
            detailBinding.tvDetailAddress.setVisibility(View.VISIBLE);
            detailBinding.tvDetailAddress.setText("Địa chỉ: " + order.getShippingAddress());
        } else {
            detailBinding.tvDetailAddress.setVisibility(View.GONE);
        }

        String email = order.getCustomerEmail().trim();
        if (!email.isEmpty()) {
            detailBinding.tvDetailEmail.setVisibility(View.VISIBLE);
            detailBinding.tvDetailEmail.setText("Email: " + email);
        } else {
            detailBinding.tvDetailEmail.setVisibility(View.GONE);
        }

        String note = order.getNote().trim();
        if (!note.isEmpty()) {
            detailBinding.tvDetailNote.setVisibility(View.VISIBLE);
            detailBinding.tvDetailNote.setText("Ghi chú: " + note);
        } else {
            detailBinding.tvDetailNote.setVisibility(View.GONE);
        }

        detailBinding.tvDetailPayment.setText("Thanh toán: " + order.getPaymentMethodDisplay());
        OrderAdapter.bindDepositInfo(detailBinding.tvDetailPaymentStatus, order);

        String txnNo = order.getVnpayTransactionNo().trim();
        if (!txnNo.isEmpty()) {
            detailBinding.tvDetailVnpayTxn.setVisibility(View.VISIBLE);
            detailBinding.tvDetailVnpayTxn.setText("Mã giao dịch VNPay: " + txnNo);
        } else {
            detailBinding.tvDetailVnpayTxn.setVisibility(View.GONE);
        }

        detailBinding.rvOrderItems.setLayoutManager(new LinearLayoutManager(this));
        detailBinding.rvOrderItems.setAdapter(new OrderItemAdapter(order.getOrderItems()));

        long subtotal = order.getSubtotal() > 0L ? order.getSubtotal() : order.getTotalAmount();
        detailBinding.tvDetailSubtotal.setText(CurrencyFormatter.formatVndAllowZero(subtotal));
        if (order.getDiscountTotal() > 0) {
            detailBinding.layoutDetailDiscount.setVisibility(View.VISIBLE);
            detailBinding.tvDetailDiscount.setText("- " + CurrencyFormatter.formatVndAllowZero(order.getDiscountTotal()));
        } else {
            detailBinding.layoutDetailDiscount.setVisibility(View.GONE);
        }
        detailBinding.tvDetailTotal.setText(CurrencyFormatter.formatVndAllowZero(order.getTotalAmount()));
        detailBinding.tvDetailDeposit.setText(CurrencyFormatter.formatVndAllowZero(order.getDepositAmount()));
        detailBinding.tvDetailRemaining.setText(CurrencyFormatter.formatVndAllowZero(order.getRemainingAmount()));

        boolean canRetryVnPay = PaymentRoutePolicy.usesVnPayForDeposit(order.getPaymentMethod())
                && !OrderShippingPolicy.canShipOrder(order)
                && !"cancelled".equalsIgnoreCase(order.getStatus())
                && !"refunded".equalsIgnoreCase(order.getPaymentStatus())
                && !order.isPaymentReviewRequired()
                && !"review_required".equalsIgnoreCase(order.getPaymentStatus())
                && order.getDepositAmount() > 0
                && !order.getPaymentAccessToken().isEmpty();

        if (canRetryVnPay) {
            detailBinding.btnRetryVnpayDeposit.setVisibility(View.VISIBLE);
            MotionKit.attachSpringPress(detailBinding.btnRetryVnpayDeposit);
            detailBinding.btnRetryVnpayDeposit.setOnClickListener(v -> {
                dialog.dismiss();
                Intent intent = new Intent(this, OrderSuccessActivity.class);
                intent.putExtra(NavConstants.EXTRA_ORDER_CODE, order.getOrderCode());
                intent.putExtra(NavConstants.EXTRA_ORDER_TOTAL, order.getTotalAmount());
                intent.putExtra(NavConstants.EXTRA_ORDER_DEPOSIT, order.getDepositAmount());
                intent.putExtra(NavConstants.EXTRA_ORDER_REMAINING, order.getRemainingAmount());
                intent.putExtra(NavConstants.EXTRA_PAYMENT_ACCESS_TOKEN, order.getPaymentAccessToken());
                intent.putExtra(NavConstants.EXTRA_PAYMENT_METHOD, order.getPaymentMethod());
                intent.putExtra(NavConstants.EXTRA_AUTO_START_PAYMENT, true);
                MotionKit.startActivityWithSlide(this, intent);
            });
        } else {
            detailBinding.btnRetryVnpayDeposit.setVisibility(View.GONE);
        }

        List<OrderItem> items = order.getOrderItems();
        boolean hasReorderableProduct = false;
        for (OrderItem oi : items) {
            if (oi != null && oi.getProductId() != null && oi.getProductId() > 0L && !"used".equalsIgnoreCase(oi.getItemType())) {
                hasReorderableProduct = true;
                break;
            }
        }
        if (hasReorderableProduct) {
            detailBinding.btnReorderItems.setVisibility(View.VISIBLE);
            MotionKit.attachSpringPress(detailBinding.btnReorderItems);
            detailBinding.btnReorderItems.setOnClickListener(v -> reorderItemsToCart(order, dialog));
        } else {
            detailBinding.btnReorderItems.setVisibility(View.GONE);
        }

        dialog.show();
    }

    private void reorderItemsToCart(Order order, BottomSheetDialog dialog) {
        Set<Long> productIds = new HashSet<>();
        for (OrderItem oi : order.getOrderItems()) {
            if (oi != null && oi.getProductId() != null && oi.getProductId() > 0L
                    && !"used".equalsIgnoreCase(oi.getItemType())) {
                productIds.add(oi.getProductId());
            }
        }
        if (productIds.isEmpty()) return;

        productRepository.getProductsByIds(productIds, new ResultCallback<List<Product>>() {
            @Override
            public void onSuccess(List<Product> data) {
                if (isFinishing() || isDestroyed()) return;
                Map<Long, Product> byId = new HashMap<>();
                if (data != null) {
                    for (Product p : data) {
                        if (p != null && p.isActive() && p.getStockQuantity() > 0) {
                            byId.put(p.getId(), p);
                        }
                    }
                }
                int addedCount = 0;
                for (OrderItem oi : order.getOrderItems()) {
                    if (oi == null || oi.getProductId() == null || "used".equalsIgnoreCase(oi.getItemType())) {
                        continue;
                    }
                    Product prod = byId.get(oi.getProductId());
                    if (prod == null) continue;
                    String tier = oi.getConditionLabel().toLowerCase(Locale.ROOT).contains("nhập khẩu")
                            ? "import" : "official";
                    if ("import".equals(tier) && prod.getImportPrice() <= 0L) {
                        tier = "official";
                    }
                    long effectivePrice = "import".equals(tier)
                            ? prod.getFinalImportPrice()
                            : prod.getFinalOfficialPrice();
                    if (effectivePrice <= 0L) {
                        continue;
                    }
                    int qty = Math.max(1, oi.getQuantity());
                    for (int k = 0; k < qty; k++) {
                        sessionManager.addNewProductToCart(prod, tier, null, "", prod.getOfficialPrice());
                    }
                    addedCount++;
                }
                if (dialog != null && dialog.isShowing()) {
                    dialog.dismiss();
                }
                if (addedCount == 0) {
                    Toast.makeText(OrderHistoryActivity.this,
                            "Sản phẩm trong đơn hiện đã hết hàng mới.", Toast.LENGTH_SHORT).show();
                    return;
                }
                Toast.makeText(OrderHistoryActivity.this,
                        "Đã thêm " + addedCount + " dòng sản phẩm vào giỏ hàng", Toast.LENGTH_SHORT).show();
                Intent mainIntent = new Intent();
                mainIntent.setClassName(OrderHistoryActivity.this, NavConstants.CLASS_MAIN);
                mainIntent.putExtra(NavConstants.EXTRA_OPEN_TAB, NavConstants.TAB_CART);
                mainIntent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                startActivity(mainIntent);
                finish();
            }

            @Override
            public void onError(String message) {
                if (isFinishing() || isDestroyed()) return;
                Toast.makeText(OrderHistoryActivity.this, message, Toast.LENGTH_SHORT).show();
            }
        });
    }
}
