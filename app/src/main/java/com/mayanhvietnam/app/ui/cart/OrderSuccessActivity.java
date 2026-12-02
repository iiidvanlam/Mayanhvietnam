package com.mayanhvietnam.app.ui.cart;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.animation.OvershootInterpolator;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import com.mayanhvietnam.app.R;
import com.mayanhvietnam.app.data.model.AuthModels;
import com.mayanhvietnam.app.data.model.Order;
import com.mayanhvietnam.app.data.remote.ResultCallback;
import com.mayanhvietnam.app.data.repository.OrderAdminRepository;
import com.mayanhvietnam.app.databinding.ActivityOrderSuccessBinding;
import com.mayanhvietnam.app.ui.account.OrderHistoryActivity;
import com.mayanhvietnam.app.ui.animation.MotionKit;
import com.mayanhvietnam.app.ui.animation.SheenButtonHelper;
import com.mayanhvietnam.app.ui.animation.SuccessCelebrationView;
import com.mayanhvietnam.app.ui.common.EdgeToEdgeHelper;
import com.mayanhvietnam.app.ui.common.NavConstants;
import com.mayanhvietnam.app.util.CurrencyFormatter;
import com.mayanhvietnam.app.util.OrderShippingPolicy;
import com.mayanhvietnam.app.util.PaymentRoutePolicy;
import com.mayanhvietnam.app.util.VnPayPaymentSessionStore;

public class OrderSuccessActivity extends AppCompatActivity {

    private static final String STATE_PAYMENT_STATUS = "state_payment_status";
    private static final String STATE_ORDER_STATUS = "state_order_status";
    private static final String STATE_PAYMENT_REVIEW = "state_payment_review";
    private static final String STATE_PAYMENT_METHOD = "state_payment_method";
    private static final String STATE_CACHED_PAYMENT_URL = "state_cached_payment_url";
    private static final String STATE_CACHED_PAYMENT_URL_EXP = "state_cached_payment_url_exp";
    private static final String STATE_AUTO_START_CONSUMED = "state_auto_start_consumed";
    private static final String STATE_HAS_PLAYED_PAID = "state_has_played_paid";
    private static final long PAYMENT_URL_TTL_MS = 14L * 60L * 1000L;

    private ActivityOrderSuccessBinding binding;
    private OrderAdminRepository orderAdminRepository;
    private VnPayPaymentSessionStore paymentSessionStore;
    private String orderCode = "";
    private String paymentAccessToken = "";
    private String paymentStatus = "unpaid";
    private String paymentMethod = "";
    private String orderStatus = "pending";
    private boolean paymentReviewRequired;
    private long orderTotal;
    private long depositAmount;
    private long remainingAmount;
    private String cachedPaymentUrl = "";
    private long cachedPaymentUrlExpiresAtMs = 0L;
    private boolean autoStartConsumed;
    private boolean statusRequestInFlight;
    private boolean refreshAfterCurrentStatusRequest;
    private boolean paymentRequestInFlight;
    private boolean hasPlayedPaidAnimation;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        MotionKit.applyActivitySlideEnter(this);
        EdgeToEdgeHelper.enable(this, true, true);
        binding = ActivityOrderSuccessBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        EdgeToEdgeHelper.applyRootSafeInsets(binding.getRoot(), true, true);
        binding.getRoot().setClipToPadding(false);

        orderAdminRepository = new OrderAdminRepository(this);
        paymentSessionStore = new VnPayPaymentSessionStore(this);
        if (savedInstanceState != null) {
            orderCode = valueOrEmpty(savedInstanceState.getString(NavConstants.EXTRA_ORDER_CODE));
            paymentAccessToken = valueOrEmpty(savedInstanceState.getString(NavConstants.EXTRA_PAYMENT_ACCESS_TOKEN));
            paymentStatus = valueOrEmpty(savedInstanceState.getString(STATE_PAYMENT_STATUS));
            if (paymentStatus.isEmpty()) paymentStatus = "unpaid";
            orderStatus = valueOrEmpty(savedInstanceState.getString(STATE_ORDER_STATUS));
            if (orderStatus.isEmpty()) orderStatus = "pending";
            paymentReviewRequired = savedInstanceState.getBoolean(STATE_PAYMENT_REVIEW, false);
            paymentMethod = valueOrEmpty(savedInstanceState.getString(STATE_PAYMENT_METHOD));
            orderTotal = savedInstanceState.getLong(NavConstants.EXTRA_ORDER_TOTAL, 0L);
            depositAmount = savedInstanceState.getLong(NavConstants.EXTRA_ORDER_DEPOSIT, 0L);
            remainingAmount = savedInstanceState.getLong(NavConstants.EXTRA_ORDER_REMAINING, 0L);
            cachedPaymentUrl = valueOrEmpty(savedInstanceState.getString(STATE_CACHED_PAYMENT_URL));
            cachedPaymentUrlExpiresAtMs = savedInstanceState.getLong(STATE_CACHED_PAYMENT_URL_EXP, 0L);
            autoStartConsumed = savedInstanceState.getBoolean(STATE_AUTO_START_CONSUMED, false);
            hasPlayedPaidAnimation = savedInstanceState.getBoolean(STATE_HAS_PLAYED_PAID, false);
        }
        bindOrderFromIntent(getIntent());

        SheenButtonHelper.attach(binding.btnPayDeposit);
        MotionKit.attachSpringPress(binding.btnPayDeposit, binding.btnViewOrders, binding.btnBackHome);
        binding.btnPayDeposit.setOnClickListener(v -> startDepositPayment());
        binding.tvPaymentState.setOnClickListener(v -> refreshPaymentStatus());
        binding.btnViewOrders.setOnClickListener(v -> {
            MotionKit.startActivityWithSlide(this, new Intent(this, OrderHistoryActivity.class));
            finish();
        });
        binding.btnBackHome.setOnClickListener(v -> navigateToHome());

        if (MotionKit.isMotionEnabled()) {
            binding.cardOrderSummary.setAlpha(0f);
            binding.cardOrderSummary.setScaleX(0.96f);
            binding.cardOrderSummary.setScaleY(0.96f);
            binding.cardOrderSummary.animate()
                    .alpha(1f)
                    .scaleX(1f)
                    .scaleY(1f)
                    .setStartDelay(100L)
                    .setDuration(240L)
                    .setInterpolator(new OvershootInterpolator(1.15f))
                    .start();
        }

        renderPaymentState();
        if (savedInstanceState == null
                && !autoStartConsumed
                && getIntent().getBooleanExtra(NavConstants.EXTRA_AUTO_START_PAYMENT, false)) {
            autoStartConsumed = true;
            getIntent().removeExtra(NavConstants.EXTRA_AUTO_START_PAYMENT);
            binding.btnPayDeposit.post(this::startDepositPayment);
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        bindOrderFromIntent(intent);
        renderPaymentState();
        boolean isDeepLinkReturn = isVnPayDeepLink(intent);
        if (!isDeepLinkReturn
                && !autoStartConsumed
                && intent != null
                && intent.getBooleanExtra(NavConstants.EXTRA_AUTO_START_PAYMENT, false)) {
            autoStartConsumed = true;
            intent.removeExtra(NavConstants.EXTRA_AUTO_START_PAYMENT);
            binding.btnPayDeposit.post(this::startDepositPayment);
            return;
        }
        if (shouldPollPaymentStatus()) {
            if (statusRequestInFlight) refreshAfterCurrentStatusRequest = true;
            else refreshPaymentStatus();
        }
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        outState.putString(NavConstants.EXTRA_ORDER_CODE, orderCode);
        outState.putString(NavConstants.EXTRA_PAYMENT_ACCESS_TOKEN, paymentAccessToken);
        outState.putLong(NavConstants.EXTRA_ORDER_TOTAL, orderTotal);
        outState.putLong(NavConstants.EXTRA_ORDER_DEPOSIT, depositAmount);
        outState.putLong(NavConstants.EXTRA_ORDER_REMAINING, remainingAmount);
        outState.putString(STATE_PAYMENT_STATUS, paymentStatus);
        outState.putString(STATE_ORDER_STATUS, orderStatus);
        outState.putBoolean(STATE_PAYMENT_REVIEW, paymentReviewRequired);
        outState.putString(STATE_PAYMENT_METHOD, paymentMethod);
        outState.putString(STATE_CACHED_PAYMENT_URL, cachedPaymentUrl);
        outState.putLong(STATE_CACHED_PAYMENT_URL_EXP, cachedPaymentUrlExpiresAtMs);
        outState.putBoolean(STATE_AUTO_START_CONSUMED, autoStartConsumed);
        outState.putBoolean(STATE_HAS_PLAYED_PAID, hasPlayedPaidAnimation);
        super.onSaveInstanceState(outState);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (shouldPollPaymentStatus() && !paymentAccessToken.isEmpty() && !paymentRequestInFlight) {
            if (statusRequestInFlight) refreshAfterCurrentStatusRequest = true;
            else refreshPaymentStatus();
        }
    }

    private boolean shouldPollPaymentStatus() {
        return !paymentAccessToken.isEmpty()
                && (paymentMethod.isEmpty()
                || PaymentRoutePolicy.usesVnPayForDeposit(paymentMethod)
                || !OrderShippingPolicy.canShip(paymentStatus, paymentReviewRequired));
    }

    private boolean isVnPayDeepLink(@Nullable Intent intent) {
        Uri returnUri = intent != null ? intent.getData() : null;
        return returnUri != null
                && "mayanhvietnam".equalsIgnoreCase(returnUri.getScheme())
                && "payment".equalsIgnoreCase(returnUri.getHost())
                && "/vnpay".equals(returnUri.getPath());
    }

    private void bindOrderFromIntent(Intent intent) {
        if (isVnPayDeepLink(intent)) {
            Uri returnUri = intent.getData();
            String returnedOrderCode = returnUri != null
                    ? valueOrEmpty(returnUri.getQueryParameter("order_code")).trim()
                    : "";
            if (VnPayPaymentSessionStore.isValidOrderCode(returnedOrderCode)) {
                switchOrderIfNeeded(returnedOrderCode);
            }
        } else if (intent != null && intent.getAction() == null) {
            // Internal explicit intent only (never trust extras on external ACTION_VIEW intents)
            String intentOrderCode = valueOrEmpty(intent.getStringExtra(NavConstants.EXTRA_ORDER_CODE)).trim();
            if (VnPayPaymentSessionStore.isValidOrderCode(intentOrderCode)) {
                switchOrderIfNeeded(intentOrderCode);
            }
            String intentAccessToken = valueOrEmpty(intent.getStringExtra(NavConstants.EXTRA_PAYMENT_ACCESS_TOKEN)).trim();
            if (VnPayPaymentSessionStore.isValidAccessToken(intentAccessToken)) {
                paymentAccessToken = intentAccessToken;
            }
            String intentPaymentMethod = valueOrEmpty(intent.getStringExtra(NavConstants.EXTRA_PAYMENT_METHOD)).trim();
            if (!intentPaymentMethod.isEmpty()) paymentMethod = intentPaymentMethod;
            orderTotal = intent.getLongExtra(NavConstants.EXTRA_ORDER_TOTAL, orderTotal);
            depositAmount = intent.getLongExtra(NavConstants.EXTRA_ORDER_DEPOSIT, depositAmount);
            remainingAmount = intent.getLongExtra(NavConstants.EXTRA_ORDER_REMAINING, remainingAmount);
        }

        if (!orderCode.isEmpty()) {
            Order savedSnapshot = paymentSessionStore.loadOrderSnapshot(orderCode);
            if (savedSnapshot != null) {
                if (paymentAccessToken.isEmpty() && !savedSnapshot.getPaymentAccessToken().isEmpty()) {
                    paymentAccessToken = savedSnapshot.getPaymentAccessToken();
                }
                if (paymentMethod.isEmpty() && !savedSnapshot.getPaymentMethod().isEmpty()) {
                    paymentMethod = savedSnapshot.getPaymentMethod();
                }
                if ("unpaid".equals(paymentStatus) && !savedSnapshot.getPaymentStatus().isEmpty()) {
                    paymentStatus = savedSnapshot.getPaymentStatus();
                }
                if ("pending".equals(orderStatus) && !savedSnapshot.getStatus().isEmpty()) {
                    orderStatus = savedSnapshot.getStatus();
                }
                if (orderTotal <= 0L && savedSnapshot.getTotalAmount() > 0L) {
                    orderTotal = savedSnapshot.getTotalAmount();
                }
                if (depositAmount <= 0L && savedSnapshot.getDepositAmount() > 0L) {
                    depositAmount = savedSnapshot.getDepositAmount();
                }
                if (remainingAmount <= 0L && savedSnapshot.getRemainingAmount() > 0L) {
                    remainingAmount = savedSnapshot.getRemainingAmount();
                }
            }
            if (paymentAccessToken.isEmpty()) {
                paymentAccessToken = paymentSessionStore.load(orderCode);
            }
        }
        if (!orderCode.isEmpty() && !paymentAccessToken.isEmpty()) {
            paymentSessionStore.save(orderCode, paymentAccessToken);
        }
        binding.tvOrderCode.setText(orderCode.isEmpty() ? "MAVN" : orderCode);
        binding.tvOrderTotal.setText(CurrencyFormatter.formatVndAllowZero(orderTotal));
        binding.tvOrderDeposit.setText(CurrencyFormatter.formatVndAllowZero(depositAmount));
        binding.tvOrderRemaining.setText(CurrencyFormatter.formatVndAllowZero(remainingAmount));
    }

    private void switchOrderIfNeeded(String requestedOrderCode) {
        if (requestedOrderCode.isEmpty() || requestedOrderCode.equals(orderCode)) return;
        orderCode = requestedOrderCode;
        paymentAccessToken = "";
        paymentStatus = "unpaid";
        paymentMethod = "";
        orderStatus = "pending";
        paymentReviewRequired = false;
        orderTotal = 0L;
        depositAmount = 0L;
        remainingAmount = 0L;
        cachedPaymentUrl = "";
        cachedPaymentUrlExpiresAtMs = 0L;
        autoStartConsumed = false;
        hasPlayedPaidAnimation = false;
    }

    private void renderPaymentState() {
        boolean needsReview = paymentReviewRequired || "review_required".equalsIgnoreCase(paymentStatus);
        boolean duplicateDepositReview = paymentReviewRequired
                && OrderShippingPolicy.canShip(paymentStatus);
        boolean depositConfirmed = OrderShippingPolicy.canShip(paymentStatus, paymentReviewRequired);
        boolean failed = "failed".equalsIgnoreCase(paymentStatus);
        boolean refunded = "refunded".equalsIgnoreCase(paymentStatus);
        boolean cancelled = "cancelled".equalsIgnoreCase(orderStatus);
        boolean usesVnPay = PaymentRoutePolicy.usesVnPayForDeposit(paymentMethod);
        boolean manualDepositPending = !usesVnPay && !depositConfirmed && !needsReview && !cancelled && !refunded;
        boolean canPay = usesVnPay && !depositConfirmed && !needsReview && !cancelled && !refunded
                && depositAmount > 0 && !paymentAccessToken.isEmpty();

        if (!canPay || failed) {
            cachedPaymentUrl = "";
            cachedPaymentUrlExpiresAtMs = 0L;
        }

        binding.tvSuccessTitle.setText(depositConfirmed
                ? R.string.payment_received_title
                : needsReview ? R.string.payment_review_title
                : (cancelled || refunded) ? R.string.payment_cancelled_title
                : R.string.payment_pending_title);
        binding.tvSuccessSubtitle.setText(depositConfirmed
                ? R.string.payment_received_subtitle
                : duplicateDepositReview ? R.string.payment_duplicate_review_subtitle
                : needsReview ? R.string.payment_review_subtitle
                : (cancelled || refunded) ? R.string.payment_cancelled_subtitle
                : manualDepositPending ? R.string.payment_manual_deposit_pending
                : failed ? R.string.payment_failed_subtitle : R.string.payment_pending_subtitle);
        binding.btnPayDeposit.setVisibility(canPay ? android.view.View.VISIBLE : android.view.View.GONE);
        binding.btnPayDeposit.setText(getString(
                R.string.payment_start_deposit_with_amount,
                getString(R.string.payment_start_deposit),
                CurrencyFormatter.formatVndAllowZero(depositAmount)));
        binding.tvPaymentState.setText(depositConfirmed
                ? getString(R.string.payment_received_title)
                : needsReview ? getString(R.string.payment_review_title)
                : (cancelled || refunded) ? getString(R.string.payment_cancelled_title)
                : manualDepositPending ? getString(R.string.payment_manual_confirmation_wait)
                : paymentAccessToken.isEmpty() ? getString(R.string.payment_return_recovery)
                : getString(R.string.payment_check_status));
        binding.tvPaymentState.setEnabled(!depositConfirmed && !paymentAccessToken.isEmpty());

        if (depositConfirmed) {
            if (!hasPlayedPaidAnimation) {
                hasPlayedPaidAnimation = true;
                binding.viewCelebration.play();
            } else {
                binding.viewCelebration.setState(SuccessCelebrationView.State.SUCCESS);
            }
        } else if (needsReview) {
            binding.viewCelebration.setState(SuccessCelebrationView.State.REVIEW);
        } else if (cancelled || refunded || failed) {
            binding.viewCelebration.setState(SuccessCelebrationView.State.CANCELLED);
        } else {
            binding.viewCelebration.setState(SuccessCelebrationView.State.PENDING);
        }
    }

    private void refreshPaymentStatus() {
        if (orderCode.isEmpty() || paymentAccessToken.isEmpty() || statusRequestInFlight) return;
        statusRequestInFlight = true;
        binding.tvPaymentState.setText(R.string.payment_checking);

        orderAdminRepository.getVnPayPaymentStatus(orderCode, paymentAccessToken,
                new ResultCallback<AuthModels.VnPayPaymentStatusResponse>() {
                    @Override
                    public void onSuccess(AuthModels.VnPayPaymentStatusResponse data) {
                        if (isFinishing() || isDestroyed() || binding == null) return;
                        statusRequestInFlight = false;
                        boolean refreshAgain = refreshAfterCurrentStatusRequest;
                        refreshAfterCurrentStatusRequest = false;
                        paymentStatus = data.paymentStatus != null ? data.paymentStatus : "unpaid";
                        if (data.paymentMethod != null) paymentMethod = data.paymentMethod;
                        paymentReviewRequired = data.paymentReviewRequired;
                        orderStatus = data.status != null ? data.status : "pending";
                        orderTotal = data.totalAmount;
                        depositAmount = data.depositAmount;
                        remainingAmount = data.remainingAmount;
                        paymentSessionStore.updateFromPaymentStatus(data);
                        renderPaymentState();
                        binding.tvOrderTotal.setText(CurrencyFormatter.formatVndAllowZero(orderTotal));
                        binding.tvOrderDeposit.setText(CurrencyFormatter.formatVndAllowZero(depositAmount));
                        binding.tvOrderRemaining.setText(CurrencyFormatter.formatVndAllowZero(remainingAmount));
                        if (refreshAgain) binding.tvPaymentState.postDelayed(
                                OrderSuccessActivity.this::refreshPaymentStatus, 350L);
                    }

                    @Override
                    public void onError(String errorMessage) {
                        if (isFinishing() || isDestroyed() || binding == null) return;
                        statusRequestInFlight = false;
                        boolean refreshAgain = refreshAfterCurrentStatusRequest;
                        refreshAfterCurrentStatusRequest = false;
                        binding.tvPaymentState.setText(R.string.payment_status_error);
                        if (refreshAgain) binding.tvPaymentState.postDelayed(
                                OrderSuccessActivity.this::refreshPaymentStatus, 700L);
                    }
                });
    }

    private void startDepositPayment() {
        if (!PaymentRoutePolicy.usesVnPayForDeposit(paymentMethod)
                || paymentRequestInFlight || depositAmount <= 0
                || paymentAccessToken.isEmpty() || orderCode.isEmpty()) {
            if (paymentAccessToken.isEmpty()) {
                Toast.makeText(this, R.string.payment_status_error, Toast.LENGTH_LONG).show();
            }
            return;
        }

        if (!cachedPaymentUrl.isEmpty() && System.currentTimeMillis() < cachedPaymentUrlExpiresAtMs) {
            if (openTrustedVnPayUrl(cachedPaymentUrl)) {
                return;
            }
            cachedPaymentUrl = "";
            cachedPaymentUrlExpiresAtMs = 0L;
        }

        paymentRequestInFlight = true;
        binding.btnPayDeposit.setEnabled(false);
        binding.btnPayDeposit.setText(R.string.payment_opening);
        orderAdminRepository.createVnPayPayment(orderCode, paymentAccessToken,
                new ResultCallback<AuthModels.CreateVnPayPaymentResponse>() {
                    @Override
                    public void onSuccess(AuthModels.CreateVnPayPaymentResponse data) {
                        if (isFinishing() || isDestroyed() || binding == null) return;
                        paymentRequestInFlight = false;
                        binding.btnPayDeposit.setEnabled(true);
                        renderPaymentState();
                        String url = data != null ? valueOrEmpty(data.paymentUrl) : "";
                        if (openTrustedVnPayUrl(url)) {
                            cachedPaymentUrl = url;
                            cachedPaymentUrlExpiresAtMs = System.currentTimeMillis() + PAYMENT_URL_TTL_MS;
                        }
                    }

                    @Override
                    public void onError(String errorMessage) {
                        if (isFinishing() || isDestroyed() || binding == null) return;
                        paymentRequestInFlight = false;
                        binding.btnPayDeposit.setEnabled(true);
                        renderPaymentState();
                        Toast.makeText(OrderSuccessActivity.this, errorMessage, Toast.LENGTH_LONG).show();
                    }
                });
    }

    private boolean openTrustedVnPayUrl(String paymentUrl) {
        try {
            Uri paymentUri = Uri.parse(paymentUrl);
            String host = paymentUri.getHost() != null
                    ? paymentUri.getHost().toLowerCase(java.util.Locale.ROOT) : "";
            boolean trustedHost = host.equals("vnpayment.vn")
                    || host.endsWith(".vnpayment.vn")
                    || host.equals("vnpay.vn")
                    || host.endsWith(".vnpay.vn");
            if (!"https".equalsIgnoreCase(paymentUri.getScheme()) || !trustedHost) {
                throw new IllegalArgumentException("Invalid VNPay payment URL");
            }
            startActivity(new Intent(Intent.ACTION_VIEW, paymentUri));
            return true;
        } catch (ActivityNotFoundException | IllegalArgumentException e) {
            Toast.makeText(OrderSuccessActivity.this,
                    "Không mở được cổng VNPay trên thiết bị này.", Toast.LENGTH_LONG).show();
            return false;
        }
    }

    private String valueOrEmpty(String value) {
        return value != null ? value : "";
    }

    private void navigateToHome() {
        Intent intent = new Intent();
        intent.setClassName(this, NavConstants.CLASS_MAIN);
        intent.putExtra(NavConstants.EXTRA_OPEN_TAB, NavConstants.TAB_HOME);
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            startActivity(intent);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, "Trang chủ chưa sẵn sàng", Toast.LENGTH_SHORT).show();
        }
        finish();
    }
}
