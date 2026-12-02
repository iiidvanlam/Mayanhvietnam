package com.mayanhvietnam.app.ui.account;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.mayanhvietnam.app.R;
import com.mayanhvietnam.app.data.local.SessionManager;
import com.mayanhvietnam.app.data.model.Profile;
import com.mayanhvietnam.app.data.remote.ResultCallback;
import com.mayanhvietnam.app.data.repository.AuthRepository;
import com.mayanhvietnam.app.data.repository.ProductRepository;
import com.mayanhvietnam.app.databinding.FragmentAccountBinding;
import com.mayanhvietnam.app.ui.animation.MotionKit;
import com.mayanhvietnam.app.ui.common.CompareBottomSheetDialog;
import com.mayanhvietnam.app.ui.common.EdgeToEdgeHelper;
import com.mayanhvietnam.app.ui.common.NavConstants;
import com.mayanhvietnam.app.ui.main.MainActivity;
import com.mayanhvietnam.app.util.CurrencyFormatter;
import com.mayanhvietnam.app.util.DepositPolicyCalculator;
import com.mayanhvietnam.app.util.VnPayPaymentSessionStore;

public class AccountFragment extends Fragment {

    private FragmentAccountBinding binding;
    private SessionManager sessionManager;
    private AuthRepository authRepository;
    private ProductRepository productRepository;
    private VnPayPaymentSessionStore paymentSessionStore;
    private boolean hasAnimatedEntrance = false;
    private int lastWishlistCount = -1;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentAccountBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        EdgeToEdgeHelper.applyHeaderInsets(binding.accountHeader);
        EdgeToEdgeHelper.applyHorizontalCutoutInsets(binding.scrollAccount);
        sessionManager = SessionManager.getInstance(requireContext());
        authRepository = new AuthRepository(requireContext());
        productRepository = new ProductRepository(requireContext());
        paymentSessionStore = new VnPayPaymentSessionStore(requireContext());

        MotionKit.attachSpringPress(
                binding.btnLogin, binding.btnRegister, binding.btnEditProfile,
                binding.cardAdminPortal, binding.btnLogout);

        binding.btnLogin.setOnClickListener(v ->
                MotionKit.startActivityWithSlide(requireActivity(),
                        new Intent(requireContext(), LoginActivity.class)));
        binding.btnRegister.setOnClickListener(v ->
                MotionKit.startActivityWithSlide(requireActivity(),
                        new Intent(requireContext(), RegisterActivity.class)));

        binding.btnEditProfile.setOnClickListener(v -> showEditProfileDialog());

        binding.rowMyOrders.setOnClickListener(v ->
                MotionKit.startActivityWithSlide(requireActivity(),
                        new Intent(requireContext(), OrderHistoryActivity.class)));
        binding.rowWishlist.setOnClickListener(v ->
                MotionKit.startActivityWithSlide(requireActivity(),
                        new Intent(requireContext(), WishlistActivity.class)));
        binding.rowBranches.setOnClickListener(v ->
                MotionKit.startActivityWithSlide(requireActivity(),
                        new Intent(requireContext(), BranchListActivity.class)));
        binding.rowCompareDevices.setOnClickListener(v ->
                CompareBottomSheetDialog.show(getParentFragmentManager(), () -> {
                    renderAccountUi();
                    if (getActivity() instanceof MainActivity) {
                        ((MainActivity) getActivity()).refreshCompareBar();
                    }
                }));
        binding.rowDepositPolicy.setOnClickListener(v -> showDepositPolicyCalculatorDialog());
        binding.rowPrivacyClearData.setOnClickListener(v -> showPrivacyAndDataDialog());

        binding.cardAdminPortal.setOnClickListener(v -> {
            Intent intent = new Intent();
            intent.setClassName(requireContext(), NavConstants.CLASS_ADMIN_DASHBOARD);
            try {
                MotionKit.startActivityWithSlide(requireActivity(), intent);
            } catch (ActivityNotFoundException e) {
                Toast.makeText(requireContext(),
                        "Trang Quản trị chưa sẵn sàng", Toast.LENGTH_SHORT).show();
            }
        });

        binding.btnLogout.setOnClickListener(v -> confirmLogout());
    }

    @Override
    public void onStart() {
        super.onStart();
        refreshAccountState();
    }

    @Override
    public void onHiddenChanged(boolean hidden) {
        super.onHiddenChanged(hidden);
        if (!hidden && isAdded() && binding != null) {
            refreshAccountState();
            if (!hasAnimatedEntrance) {
                hasAnimatedEntrance = true;
                MotionKit.animateListEntrance(binding.layoutAccountContent);
            }
        }
    }

    @Override
    public void onDestroyView() {
        binding = null;
        super.onDestroyView();
    }

    private void refreshAccountState() {
        if (binding == null || !isAdded()) return;
        renderAccountUi();

        if (sessionManager.isLoggedIn()) {
            authRepository.fetchCurrentProfile(new ResultCallback<Profile>() {
                @Override
                public void onSuccess(Profile data) {
                    if (!isAdded() || binding == null) return;
                    renderAccountUi();
                }

                @Override
                public void onError(String errorMessage) {
                    // Keep cached profile visible if offline
                }
            });
            productRepository.syncCloudWishlist(new ResultCallback<java.util.Set<Long>>() {
                @Override
                public void onSuccess(java.util.Set<Long> data) {
                    if (!isAdded() || binding == null) return;
                    renderAccountUi();
                }

                @Override
                public void onError(String message) {}
            });
        }
    }

    private void renderAccountUi() {
        if (binding == null) return;
        boolean loggedIn = sessionManager.isLoggedIn();

        binding.layoutGuest.setVisibility(loggedIn ? View.GONE : View.VISIBLE);
        binding.layoutLoggedIn.setVisibility(loggedIn ? View.VISIBLE : View.GONE);
        binding.btnLogout.setVisibility(loggedIn ? View.VISIBLE : View.GONE);

        int wishlistCount = sessionManager.getWishlistIds().size();
        if (wishlistCount > 0) {
            binding.tvWishlistCount.setVisibility(View.VISIBLE);
            binding.tvWishlistCount.setText(String.valueOf(wishlistCount));
            if (lastWishlistCount >= 0 && lastWishlistCount != wishlistCount) {
                MotionKit.pulseBadge(binding.tvWishlistCount);
            }
        } else {
            binding.tvWishlistCount.setVisibility(View.GONE);
        }
        lastWishlistCount = wishlistCount;

        int compareCount = sessionManager.getCompareProductIds().size();
        if (compareCount > 0) {
            binding.tvCompareCount.setVisibility(View.VISIBLE);
            binding.tvCompareCount.setText(compareCount + "/" + SessionManager.MAX_COMPARE_ITEMS);
        } else {
            binding.tvCompareCount.setVisibility(View.GONE);
        }

        int deviceOrderCount = paymentSessionStore.loadRecentOrders().size();
        if (!loggedIn && deviceOrderCount > 0) {
            binding.tvOrdersBadge.setVisibility(View.VISIBLE);
            binding.tvOrdersBadge.setText(String.valueOf(deviceOrderCount));
        } else {
            binding.tvOrdersBadge.setVisibility(View.GONE);
        }

        if (loggedIn) {
            Profile profile = sessionManager.getProfile();
            String salutation = (profile != null && !profile.getSalutation().isEmpty())
                    ? profile.getSalutation()
                    : "Anh";
            String fullName = (profile != null && !profile.getFullName().isEmpty())
                    ? profile.getFullName()
                    : "Khách hàng";
            String email = (profile != null && !profile.getEmail().isEmpty())
                    ? profile.getEmail()
                    : sessionManager.getEmail();
            String phone = profile != null ? profile.getPhone() : "";
            String address = profile != null ? profile.getDefaultAddress() : "";

            binding.tvProfileName.setText(salutation + " " + fullName);
            binding.tvProfileEmail.setText(email);
            binding.tvProfilePhone.setText("SĐT: " + (phone.isEmpty() ? "Chưa cập nhật" : phone));
            binding.tvProfileAddress.setText("Địa chỉ: " + (address.isEmpty() ? "Chưa cập nhật" : address));

            boolean isAdmin = sessionManager.isAdmin();
            binding.tvRoleBadge.setText(isAdmin ? "Admin" : "Thành viên");
            binding.tvRoleBadge.setBackgroundResource(
                    isAdmin ? R.drawable.bg_badge_hot : R.drawable.bg_badge_gift);
            binding.cardAdminPortal.setVisibility(isAdmin ? View.VISIBLE : View.GONE);
        } else {
            binding.cardAdminPortal.setVisibility(View.GONE);
        }
    }

    private void showDepositPolicyCalculatorDialog() {
        if (!isAdded()) return;
        int pad = Math.round(18 * getResources().getDisplayMetrics().density);
        LinearLayout container = new LinearLayout(requireContext());
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(pad, pad / 2, pad, 0);

        TextView tvIntro = new TextView(requireContext());
        tvIntro.setText("• Mọi giao dịch đều yêu cầu xác nhận tiền cọc giữ máy trước khi cửa hàng xuất kho giao hàng.\n"
                + "• Chuyển khoản: thanh toán tiền cọc trực tuyến qua cổng VNPay (QR / Thẻ / Ví), phần còn lại chuyển khoản.\n"
                + "• Dưới 100.000đ: thanh toán 100%\n"
                + "• Dưới 5 triệu: cọc 10% (tối thiểu 100.000đ)\n"
                + "• Từ 5 – dưới 30 triệu: cọc 15% (tối đa 3.000.000đ)\n"
                + "• Từ 30 triệu trở lên: cọc 20% (tối đa 5.000.000đ)");
        tvIntro.setTextSize(13f);
        tvIntro.setLineSpacing(6f, 1f);
        tvIntro.setTextColor(ContextCompat.getColor(requireContext(), R.color.text_secondary));
        container.addView(tvIntro);

        EditText etAmount = new EditText(requireContext());
        etAmount.setHint("Nhập giá trị đơn hàng (VD: 46520000)");
        etAmount.setInputType(InputType.TYPE_CLASS_NUMBER);
        etAmount.setText("46520000");
        LinearLayout.LayoutParams etLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        etLp.topMargin = pad / 2;
        etAmount.setLayoutParams(etLp);
        container.addView(etAmount);

        TextView tvCalcResult = new TextView(requireContext());
        tvCalcResult.setTextSize(13.5f);
        tvCalcResult.setTypeface(null, Typeface.BOLD);
        tvCalcResult.setTextColor(ContextCompat.getColor(requireContext(), R.color.brand_orange_dark));
        tvCalcResult.setPadding(0, pad / 2, 0, 0);
        container.addView(tvCalcResult);

        Runnable updateCalc = () -> {
            String digits = etAmount.getText() != null
                    ? etAmount.getText().toString().replaceAll("[^0-9]", "") : "";
            long amount = 0L;
            if (!digits.isEmpty() && digits.length() <= 13) {
                try {
                    amount = Long.parseLong(digits);
                } catch (NumberFormatException ignored) {}
            }
            DepositPolicyCalculator.DepositBreakdown bd = DepositPolicyCalculator.calculate(amount);
            tvCalcResult.setText("Cần cọc trước: " + CurrencyFormatter.formatVndAllowZero(bd.depositAmount)
                    + "\nCòn lại khi nhận máy: " + CurrencyFormatter.formatVndAllowZero(bd.remainingAmount)
                    + "\n(" + bd.policySummary + ")");
        };
        updateCalc.run();
        etAmount.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) { updateCalc.run(); }
        });

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.deposit_policy_title)
                .setView(container)
                .setPositiveButton(R.string.btn_close, null)
                .show();
    }

    private void showPrivacyAndDataDialog() {
        if (!isAdded()) return;
        boolean loggedIn = sessionManager.isLoggedIn();
        String msg = loggedIn
                ? ("Tài khoản hiện tại: " + sessionManager.getEmail()
                + "\n\n• Bạn có thể xóa toàn bộ dữ liệu cá nhân lưu trên thiết bị (phiên đăng nhập, giỏ hàng, yêu thích, lịch sử tra cứu đơn) hoặc gửi yêu cầu xóa vĩnh viễn tài khoản thành viên theo chính sách bảo mật dữ liệu.")
                : "Xóa ngay toàn bộ dữ liệu lưu cục bộ trên thiết bị này (giỏ hàng, danh sách yêu thích, lịch sử xem sản phẩm, so sánh và mã theo dõi đơn khách vãng lai).";

        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.menu_privacy_clear_data)
                .setMessage(msg)
                .setNegativeButton(R.string.btn_cancel, null)
                .setPositiveButton("Xóa dữ liệu thiết bị", (d, w) -> {
                    productRepository.clearCloudWishlist();
                    if (loggedIn) {
                        authRepository.signOut();
                    }
                    sessionManager.clearAllLocalData();
                    paymentSessionStore.clearAll();
                    renderAccountUi();
                    if (getActivity() instanceof MainActivity) {
                        ((MainActivity) getActivity()).refreshCompareBar();
                    }
                    Toast.makeText(requireContext(),
                            "Đã xóa toàn bộ dữ liệu phiên & thiết bị.", Toast.LENGTH_SHORT).show();
                });

        if (loggedIn) {
            builder.setNeutralButton("Yêu cầu xóa tài khoản", (d, w) -> {
                String emailAddr = "cskh@mayanhvietnam.com";
                String subject = "Yêu cầu xóa tài khoản Máy Ảnh Việt Nam - " + sessionManager.getEmail();
                String body = "Kính gửi Máy Ảnh Việt Nam,\nTôi yêu cầu xóa vĩnh viễn tài khoản và dữ liệu cá nhân liên kết với email: "
                        + sessionManager.getEmail() + " (UID: " + sessionManager.getUserId() + ").";
                authRepository.signOut();
                sessionManager.clearAllLocalData();
                paymentSessionStore.clearAll();
                renderAccountUi();
                Intent emailIntent = new Intent(Intent.ACTION_SENDTO);
                emailIntent.setData(Uri.parse("mailto:" + emailAddr
                        + "?subject=" + Uri.encode(subject)
                        + "&body=" + Uri.encode(body)));
                try {
                    startActivity(emailIntent);
                } catch (ActivityNotFoundException ignored) {
                    Toast.makeText(requireContext(),
                            "Đã đăng xuất & xóa dữ liệu thiết bị. Liên hệ hotline "
                                    + getString(R.string.hotline_display) + " để hoàn tất xóa tài khoản.",
                            Toast.LENGTH_LONG).show();
                }
            });
        }
        builder.show();
    }

    private void showEditProfileDialog() {
        if (!isAdded()) return;
        Profile current = sessionManager.getProfile();

        LinearLayout container = new LinearLayout(requireContext());
        container.setOrientation(LinearLayout.VERTICAL);
        int pad = Math.round(16 * getResources().getDisplayMetrics().density);
        container.setPadding(pad, pad / 2, pad, 0);

        RadioGroup rgSalutation = new RadioGroup(requireContext());
        rgSalutation.setOrientation(RadioGroup.HORIZONTAL);
        RadioButton rbAnh = new RadioButton(requireContext());
        rbAnh.setText(R.string.salutation_anh);
        RadioButton rbChi = new RadioButton(requireContext());
        rbChi.setText(R.string.salutation_chi);
        rgSalutation.addView(rbAnh);
        rgSalutation.addView(rbChi);
        if (current != null && "Chị".equals(current.getSalutation())) {
            rbChi.setChecked(true);
        } else {
            rbAnh.setChecked(true);
        }
        container.addView(rgSalutation);

        EditText etName = new EditText(requireContext());
        etName.setHint("Họ và tên *");
        etName.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PERSON_NAME);
        if (current != null) etName.setText(current.getFullName());
        container.addView(etName);

        EditText etPhone = new EditText(requireContext());
        etPhone.setHint("Số điện thoại *");
        etPhone.setInputType(InputType.TYPE_CLASS_PHONE);
        if (current != null) etPhone.setText(current.getPhone());
        container.addView(etPhone);

        EditText etAddress = new EditText(requireContext());
        etAddress.setHint("Địa chỉ nhận hàng mặc định");
        etAddress.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_POSTAL_ADDRESS);
        if (current != null) etAddress.setText(current.getDefaultAddress());
        container.addView(etAddress);

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Chỉnh sửa thông tin")
                .setView(container)
                .setNegativeButton("Hủy", null)
                .setPositiveButton("Lưu thông tin", (dialog, which) -> {
                    String newName = etName.getText().toString().trim();
                    String newPhone = etPhone.getText().toString().trim();
                    String newAddress = etAddress.getText().toString().trim();
                    String salutation = rbChi.isChecked() ? "Chị" : "Anh";

                    if (newName.isEmpty()) {
                        Toast.makeText(requireContext(),
                                "Họ và tên không được để trống", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    if (!newPhone.isEmpty() && !SessionManager.isValidVietnamPhone(newPhone)) {
                        Toast.makeText(requireContext(),
                                getString(R.string.error_invalid_vn_phone), Toast.LENGTH_SHORT).show();
                        return;
                    }

                    authRepository.updateProfileInfo(newName, newPhone, salutation, newAddress,
                            new ResultCallback<Profile>() {
                                @Override
                                public void onSuccess(Profile data) {
                                    if (!isAdded() || binding == null) return;
                                    renderAccountUi();
                                    Toast.makeText(requireContext(),
                                            "Đã cập nhật thông tin tài khoản", Toast.LENGTH_SHORT).show();
                                }

                                @Override
                                public void onError(String errorMessage) {
                                    if (!isAdded()) return;
                                    Toast.makeText(requireContext(), errorMessage, Toast.LENGTH_SHORT).show();
                                }
                            });
                })
                .show();
    }

    private void confirmLogout() {
        if (!isAdded()) return;
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Đăng xuất")
                .setMessage("Bạn có chắc chắn muốn đăng xuất khỏi tài khoản?")
                .setNegativeButton("Hủy", null)
                .setPositiveButton(R.string.btn_logout, (d, w) -> {
                    authRepository.signOut();
                    renderAccountUi();
                    Toast.makeText(requireContext(), "Đã đăng xuất", Toast.LENGTH_SHORT).show();
                })
                .show();
    }
}
