package com.mayanhvietnam.app.ui.cart;

import android.content.Intent;
import android.os.Bundle;
import android.util.Patterns;
import android.view.View;
import android.widget.EditText;
import android.widget.Toast;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.mayanhvietnam.app.R;
import com.mayanhvietnam.app.data.local.SessionManager;
import com.mayanhvietnam.app.data.model.AuthModels;
import com.mayanhvietnam.app.data.model.CartItem;
import com.mayanhvietnam.app.data.model.Order;
import com.mayanhvietnam.app.data.model.OrderItem;
import com.mayanhvietnam.app.data.model.Profile;
import com.mayanhvietnam.app.data.remote.ResultCallback;
import com.mayanhvietnam.app.data.repository.OrderAdminRepository;
import com.mayanhvietnam.app.databinding.ActivityCheckoutBinding;
import com.mayanhvietnam.app.ui.animation.MotionKit;
import com.mayanhvietnam.app.ui.animation.SheenButtonHelper;
import com.mayanhvietnam.app.ui.common.EdgeToEdgeHelper;
import com.mayanhvietnam.app.ui.common.NavConstants;
import com.mayanhvietnam.app.util.CartCalculator;
import com.mayanhvietnam.app.util.CurrencyFormatter;
import com.mayanhvietnam.app.util.DepositPolicyCalculator;
import com.mayanhvietnam.app.util.PaymentRoutePolicy;
import com.mayanhvietnam.app.util.VnPayPaymentSessionStore;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

public class CheckoutActivity extends AppCompatActivity {

    private ActivityCheckoutBinding binding;
    private SessionManager sessionManager;
    private OrderAdminRepository orderAdminRepository;
    private boolean isSubmitting = false;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        MotionKit.applyActivitySlideEnter(this);
        EdgeToEdgeHelper.enable(this, false, true);
        binding = ActivityCheckoutBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        EdgeToEdgeHelper.applyHeaderInsets(binding.layoutToolbar);
        EdgeToEdgeHelper.applyScrollableAboveBottomBarInsets(binding.scrollContent);
        EdgeToEdgeHelper.applyBottomBarInsets(binding.layoutBottomConfirm);

        sessionManager = SessionManager.getInstance(this);
        orderAdminRepository = new OrderAdminRepository(this);

        List<CartItem> cartItems = sessionManager.getCartItems();
        if (cartItems.isEmpty()) {
            Toast.makeText(this, "Giỏ hàng trống, vui lòng chọn sản phẩm.", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        binding.btnBack.setOnClickListener(v -> MotionKit.finishWithSlide(this));
        binding.rgPaymentMethod.setOnCheckedChangeListener((group, checkedId) -> updatePaymentCopy());
        prefillUserInfo();
        bindOrderSummary(cartItems);
        updatePaymentCopy();
        SheenButtonHelper.attach(binding.btnConfirmOrder);
        MotionKit.attachSpringPress(binding.btnConfirmOrder);
        MotionKit.animateListEntrance(binding.layoutCheckoutCards);
        binding.btnConfirmOrder.setOnClickListener(v -> submitOrder());
    }

    private void prefillUserInfo() {
        Profile profile = sessionManager.getProfile();
        if (profile != null) {
            if ("Chị".equals(profile.getSalutation())) {
                binding.rbChi.setChecked(true);
            } else {
                binding.rbAnh.setChecked(true);
            }
            binding.etCustomerName.setText(profile.getFullName());
            binding.etCustomerPhone.setText(profile.getPhone());
            binding.etShippingAddress.setText(profile.getDefaultAddress());

            String email = !profile.getEmail().isEmpty() ? profile.getEmail() : sessionManager.getEmail();
            binding.etCustomerEmail.setText(email);
        } else if (sessionManager.isLoggedIn()) {
            binding.etCustomerEmail.setText(sessionManager.getEmail());
        }
    }

    private void bindOrderSummary(List<CartItem> cartItems) {
        CartCalculator.CartSummary summary = CartCalculator.calculate(cartItems);
        binding.tvSummaryItemsCount.setText("Số lượng sản phẩm: " + summary.totalItemsCount);
        binding.tvSummarySubtotal.setText(CurrencyFormatter.formatVndAllowZero(summary.grossSubtotal));

        if (summary.totalDiscount > 0) {
            binding.layoutSummaryDiscount.setVisibility(View.VISIBLE);
            binding.tvSummaryDiscount.setText("- " + CurrencyFormatter.formatVndAllowZero(summary.totalDiscount));
        } else {
            binding.layoutSummaryDiscount.setVisibility(View.GONE);
        }

        binding.tvSummaryTotal.setText(CurrencyFormatter.formatVndAllowZero(summary.finalPayable));
        DepositPolicyCalculator.DepositBreakdown deposit = DepositPolicyCalculator.calculate(summary);
        binding.tvSummaryDeposit.setText(CurrencyFormatter.formatVndAllowZero(deposit.depositAmount));
        binding.tvSummaryRemaining.setText(CurrencyFormatter.formatVndAllowZero(deposit.remainingAmount));
    }

    private void updatePaymentCopy() {
        boolean usesVnPay = PaymentRoutePolicy.usesVnPayForDeposit(resolvePaymentMethod());
        binding.tvDepositNotice.setText(usesVnPay
                ? R.string.deposit_checkout_notice_vnpay
                : R.string.deposit_checkout_notice);
        binding.tvSummaryDepositLabel.setText(usesVnPay
                ? R.string.payment_deposit_vnpay_label
                : R.string.payment_deposit_label);
        binding.btnConfirmOrder.setText(usesVnPay
                ? R.string.btn_confirm_order_vnpay
                : R.string.btn_confirm_order);
    }

    private void submitOrder() {
        if (isSubmitting) return;

        binding.tilCustomerName.setError(null);
        binding.tilCustomerPhone.setError(null);
        binding.tilShippingAddress.setError(null);
        binding.tilCustomerEmail.setError(null);

        String salutation = binding.rbChi.isChecked() ? "Chị" : "Anh";
        String name = textOf(binding.etCustomerName);
        String rawPhone = textOf(binding.etCustomerPhone).replaceAll("[\\s.-]+", "");
        String address = textOf(binding.etShippingAddress);
        String email = textOf(binding.etCustomerEmail);
        String note = textOf(binding.etNote);

        boolean hasError = false;
        if (name.isEmpty()) {
            binding.tilCustomerName.setError("Vui lòng nhập họ và tên");
            hasError = true;
        }
        if (rawPhone.isEmpty()) {
            binding.tilCustomerPhone.setError("Vui lòng nhập số điện thoại");
            hasError = true;
        } else if (!SessionManager.isValidVietnamPhone(rawPhone)) {
            binding.tilCustomerPhone.setError(getString(R.string.error_invalid_vn_phone));
            hasError = true;
        }
        if (address.isEmpty()) {
            binding.tilShippingAddress.setError("Vui lòng nhập địa chỉ nhận hàng");
            hasError = true;
        }
        if (!email.isEmpty() && !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            binding.tilCustomerEmail.setError("Email không đúng định dạng");
            hasError = true;
        }
        if (hasError) return;

        List<CartItem> cartItems = sessionManager.getCartItems();
        if (cartItems.isEmpty()) {
            Toast.makeText(this, "Giỏ hàng trống, không thể đặt hàng.", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        String paymentMethod = resolvePaymentMethod();
        setLoading(true);

        orderAdminRepository.placeOrder(
                salutation, name, rawPhone, email, address, note, paymentMethod, cartItems,
                new ResultCallback<AuthModels.PlaceOrderResponse>() {
                    @Override
                    public void onSuccess(AuthModels.PlaceOrderResponse data) {
                        if (isFinishing() || isDestroyed()) return;
                        String createdPaymentMethod = data.paymentMethod != null
                                ? data.paymentMethod : paymentMethod;
                        saveLocalOrderSnapshot(
                                data, salutation, name, rawPhone, email, address, note,
                                createdPaymentMethod, cartItems);

                        Intent intent = new Intent(CheckoutActivity.this, OrderSuccessActivity.class);
                        intent.putExtra(NavConstants.EXTRA_ORDER_CODE, data.orderCode);
                        intent.putExtra(NavConstants.EXTRA_ORDER_TOTAL, data.totalAmount);
                        intent.putExtra(NavConstants.EXTRA_ORDER_DEPOSIT, data.depositAmount);
                        intent.putExtra(NavConstants.EXTRA_ORDER_REMAINING, data.remainingAmount);
                        intent.putExtra(NavConstants.EXTRA_PAYMENT_ACCESS_TOKEN, data.paymentAccessToken);
                        intent.putExtra(NavConstants.EXTRA_PAYMENT_METHOD, createdPaymentMethod);
                        intent.putExtra(NavConstants.EXTRA_AUTO_START_PAYMENT,
                                PaymentRoutePolicy.usesVnPayForDeposit(createdPaymentMethod));
                        MotionKit.startActivityWithSlide(CheckoutActivity.this, intent);
                        finish();
                    }

                    @Override
                    public void onError(String errorMessage) {
                        if (isFinishing() || isDestroyed()) return;
                        setLoading(false);
                        new MaterialAlertDialogBuilder(CheckoutActivity.this)
                                .setTitle("Không thể đặt hàng")
                                .setMessage(errorMessage)
                                .setPositiveButton("Đóng", null)
                                .show();
                    }
                });
    }

    private void saveLocalOrderSnapshot(AuthModels.PlaceOrderResponse data,
                                        String salutation, String name, String rawPhone,
                                        String email, String address, String note,
                                        String createdPaymentMethod, List<CartItem> cartItems) {
        if (data == null || data.orderCode == null || data.orderCode.trim().isEmpty()) return;
        Order snapshot = new Order();
        snapshot.setId(data.orderId);
        snapshot.setOrderCode(data.orderCode.trim());
        snapshot.setUserId(sessionManager.getUserId());
        snapshot.setSalutation(salutation);
        snapshot.setCustomerName(name);
        snapshot.setCustomerPhone(SessionManager.normalizeVietnamPhone(rawPhone));
        snapshot.setCustomerEmail(email);
        snapshot.setShippingAddress(address);
        snapshot.setNote(note);
        snapshot.setPaymentMethod(createdPaymentMethod);
        snapshot.setSubtotal(data.subtotal);
        snapshot.setDiscountTotal(data.discountTotal);
        snapshot.setTotalAmount(data.totalAmount);
        snapshot.setDepositAmount(data.depositAmount);
        snapshot.setRemainingAmount(data.remainingAmount);
        snapshot.setPaymentStatus(data.paymentStatus != null ? data.paymentStatus : "unpaid");
        snapshot.setPaymentAccessToken(data.paymentAccessToken);
        snapshot.setVnpayTxnRef(data.vnpayTxnRef);
        snapshot.setStatus(data.status != null ? data.status : "pending");

        SimpleDateFormat isoSdf = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US);
        isoSdf.setTimeZone(TimeZone.getTimeZone("UTC"));
        snapshot.setCreatedAt(isoSdf.format(new Date()));

        List<OrderItem> orderItems = new ArrayList<>();
        if (cartItems != null) {
            for (CartItem ci : cartItems) {
                if (ci != null) {
                    orderItems.add(OrderItem.fromCartItem(ci));
                }
            }
        }
        snapshot.setOrderItems(orderItems);
        new VnPayPaymentSessionStore(this).saveOrderSnapshot(snapshot);
    }

    private String resolvePaymentMethod() {
        if (binding.rbPaymentBank.isChecked()) return "BANK_TRANSFER";
        if (binding.rbPaymentInstallment.isChecked()) return "INSTALLMENT";
        if (binding.rbPaymentMomo.isChecked()) return "MOMO_PAYLATER";
        return "COD";
    }

    private void setLoading(boolean loading) {
        isSubmitting = loading;
        binding.btnConfirmOrder.setEnabled(!loading);
        binding.progressLoading.setVisibility(loading ? View.VISIBLE : View.GONE);
    }

    private String textOf(EditText editText) {
        return editText.getText() != null ? editText.getText().toString().trim() : "";
    }
}
