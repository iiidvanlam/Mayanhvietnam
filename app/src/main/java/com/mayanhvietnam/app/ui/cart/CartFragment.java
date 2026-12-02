package com.mayanhvietnam.app.ui.cart;

import android.content.Intent;
import android.os.Bundle;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.mayanhvietnam.app.data.local.SessionManager;
import com.mayanhvietnam.app.data.model.CartItem;
import com.mayanhvietnam.app.databinding.FragmentCartBinding;
import com.mayanhvietnam.app.ui.animation.AnimatedCounterUtil;
import com.mayanhvietnam.app.ui.animation.MotionKit;
import com.mayanhvietnam.app.ui.animation.SheenButtonHelper;
import com.mayanhvietnam.app.ui.common.EdgeToEdgeHelper;
import com.mayanhvietnam.app.ui.common.MainNavigationHost;
import com.mayanhvietnam.app.util.CartCalculator;
import com.mayanhvietnam.app.util.CurrencyFormatter;
import com.mayanhvietnam.app.util.DepositPolicyCalculator;
import java.util.List;

public class CartFragment extends Fragment {

    private FragmentCartBinding binding;
    private SessionManager sessionManager;
    private CartAdapter cartAdapter;

    private final SessionManager.CartChangeListener cartChangeListener = items -> {
        if (!isAdded() || binding == null) return;
        if (Looper.myLooper() == Looper.getMainLooper()) {
            renderCart(items);
        } else {
            requireActivity().runOnUiThread(() -> {
                if (isAdded() && binding != null) {
                    renderCart(items);
                }
            });
        }
    };

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentCartBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        EdgeToEdgeHelper.applyHeaderInsets(binding.layoutCartHeader);
        EdgeToEdgeHelper.applyHorizontalCutoutInsets(binding.rvCartItems);
        EdgeToEdgeHelper.applyHorizontalCutoutInsets(binding.layoutCartSummary);
        sessionManager = SessionManager.getInstance(requireContext());

        cartAdapter = new CartAdapter(new CartAdapter.CartItemActionListener() {
            @Override
            public void onIncreaseQty(int position, CartItem item) {
                if (item.isUsedItem()) return;
                int maxQty = item.getEffectiveMaxQuantity();
                if (item.getQuantity() >= maxQty) {
                    if (isAdded()) {
                        Toast.makeText(requireContext(),
                                "Đã đạt giới hạn tồn kho hiện có (" + maxQty + ")",
                                Toast.LENGTH_SHORT).show();
                    }
                    return;
                }
                sessionManager.updateCartItemQuantityByKey(
                        item.getUniqueCartKey(), item.getConditionLabel(), item.getQuantity() + 1);
            }

            @Override
            public void onDecreaseQty(int position, CartItem item) {
                if (item.isUsedItem() || item.getQuantity() <= 1) return;
                sessionManager.updateCartItemQuantityByKey(
                        item.getUniqueCartKey(), item.getConditionLabel(), item.getQuantity() - 1);
            }

            @Override
            public void onRemoveItem(int position, CartItem item) {
                if (!isAdded()) return;
                final String uniqueKey = item.getUniqueCartKey();
                final String condLabel = item.getConditionLabel();
                new MaterialAlertDialogBuilder(requireContext())
                        .setTitle("Xóa sản phẩm")
                        .setMessage("Bạn muốn xóa \"" + item.getProductName() + "\" khỏi giỏ hàng?")
                        .setNegativeButton("Hủy", null)
                        .setPositiveButton("Xóa", (d, w) ->
                                sessionManager.removeCartItemByKey(uniqueKey, condLabel))
                        .show();
            }
        });

        binding.rvCartItems.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvCartItems.setAdapter(cartAdapter);

        binding.btnClearAll.setOnClickListener(v -> {
            if (!isAdded()) return;
            new MaterialAlertDialogBuilder(requireContext())
                    .setTitle("Xóa giỏ hàng")
                    .setMessage("Bạn có chắc chắn muốn xóa toàn bộ sản phẩm trong giỏ hàng?")
                    .setNegativeButton("Hủy", null)
                    .setPositiveButton("Xóa tất cả", (d, w) -> sessionManager.clearCart())
                    .show();
        });

        binding.btnExploreProducts.setOnClickListener(v -> {
            if (getActivity() instanceof MainNavigationHost) {
                ((MainNavigationHost) getActivity()).navigateToCatalog(null, null, false);
            }
        });

        SheenButtonHelper.attach(binding.btnProceedCheckout);
        SheenButtonHelper.setPaused(binding.btnProceedCheckout, isHidden());
        MotionKit.attachSpringPress(binding.btnProceedCheckout, binding.btnExploreProducts);

        binding.btnProceedCheckout.setOnClickListener(v -> {
            if (!sessionManager.getCartItems().isEmpty()) {
                MotionKit.startActivityWithSlide(
                        requireActivity(), new Intent(requireContext(), CheckoutActivity.class));
            }
        });
    }

    @Override
    public void onHiddenChanged(boolean hidden) {
        super.onHiddenChanged(hidden);
        if (binding != null) {
            SheenButtonHelper.setPaused(binding.btnProceedCheckout, hidden);
        }
    }

    @Override
    public void onStart() {
        super.onStart();
        sessionManager.addCartChangeListener(cartChangeListener);
        renderCart(sessionManager.getCartItems());
    }

    @Override
    public void onStop() {
        sessionManager.removeCartChangeListener(cartChangeListener);
        super.onStop();
    }

    @Override
    public void onDestroyView() {
        if (sessionManager != null) {
            sessionManager.removeCartChangeListener(cartChangeListener);
        }
        binding = null;
        super.onDestroyView();
    }

    private void renderCart(List<CartItem> items) {
        if (binding == null) return;
        boolean empty = items == null || items.isEmpty();

        binding.layoutEmptyCart.setVisibility(empty ? View.VISIBLE : View.GONE);
        binding.rvCartItems.setVisibility(empty ? View.GONE : View.VISIBLE);
        binding.layoutCartSummary.setVisibility(empty ? View.GONE : View.VISIBLE);
        binding.btnClearAll.setVisibility(empty ? View.GONE : View.VISIBLE);

        if (!empty) {
            cartAdapter.submitList(items);
            CartCalculator.CartSummary summary = CartCalculator.calculate(items);
            binding.tvSubtotal.setText(CurrencyFormatter.formatVndAllowZero(summary.grossSubtotal));

            if (summary.totalDiscount > 0) {
                binding.layoutDiscountRow.setVisibility(View.VISIBLE);
                binding.tvDiscountTotal.setText("- " + CurrencyFormatter.formatVndAllowZero(summary.totalDiscount));
            } else {
                binding.layoutDiscountRow.setVisibility(View.GONE);
            }

            AnimatedCounterUtil.animateVnd(binding.tvTotalPayable, summary.finalPayable);
            DepositPolicyCalculator.DepositBreakdown deposit =
                    DepositPolicyCalculator.calculate(summary.finalPayable);
            AnimatedCounterUtil.animateVnd(binding.tvCartDepositAmount, deposit.depositAmount);
            binding.tvCartRemainingAmount.setText(
                    CurrencyFormatter.formatVndAllowZero(deposit.remainingAmount));
        }
    }
}
