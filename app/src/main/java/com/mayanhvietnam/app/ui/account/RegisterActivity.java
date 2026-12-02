package com.mayanhvietnam.app.ui.account;

import android.os.Bundle;
import android.util.Patterns;
import android.view.View;
import android.widget.Toast;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.mayanhvietnam.app.R;
import com.mayanhvietnam.app.data.local.SessionManager;
import com.mayanhvietnam.app.data.model.Profile;
import com.mayanhvietnam.app.data.remote.ResultCallback;
import com.mayanhvietnam.app.data.repository.AuthRepository;
import com.mayanhvietnam.app.databinding.ActivityRegisterBinding;
import com.mayanhvietnam.app.ui.animation.MotionKit;
import com.mayanhvietnam.app.ui.common.EdgeToEdgeHelper;
import java.util.Locale;

public class RegisterActivity extends AppCompatActivity {

    private ActivityRegisterBinding binding;
    private AuthRepository authRepository;
    private boolean isLoading = false;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        MotionKit.applyActivitySlideEnter(this);
        EdgeToEdgeHelper.enable(this, false, true);
        binding = ActivityRegisterBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        EdgeToEdgeHelper.applyHeaderInsets(binding.layoutToolbar);
        EdgeToEdgeHelper.applyScrollableInsets(binding.scrollContent, true);

        authRepository = new AuthRepository(this);

        MotionKit.attachSpringPress(binding.btnRegister);
        MotionKit.animateListEntrance(binding.layoutRegisterForm);

        binding.btnBack.setOnClickListener(v -> MotionKit.finishWithSlide(this));
        binding.tvGoLogin.setOnClickListener(v -> MotionKit.finishWithSlide(this));
        binding.btnRegister.setOnClickListener(v -> attemptRegister());
    }

    private void attemptRegister() {
        if (isLoading) return;

        binding.tilFullName.setError(null);
        binding.tilPhone.setError(null);
        binding.tilEmail.setError(null);
        binding.tilPassword.setError(null);
        binding.tilConfirmPassword.setError(null);

        String fullName = getText(binding.etFullName);
        String phone = getText(binding.etPhone);
        String email = getText(binding.etEmail);
        String password = binding.etPassword.getText() != null
                ? binding.etPassword.getText().toString()
                : "";
        String confirmPassword = binding.etConfirmPassword.getText() != null
                ? binding.etConfirmPassword.getText().toString()
                : "";

        if (fullName.isEmpty()) {
            binding.tilFullName.setError("Vui lòng nhập họ và tên");
            return;
        }
        if (!SessionManager.isValidVietnamPhone(phone)) {
            binding.tilPhone.setError(getString(R.string.error_invalid_vn_phone));
            return;
        }
        if (email.isEmpty() || !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            binding.tilEmail.setError("Email không hợp lệ");
            return;
        }
        if (password.length() < 6) {
            binding.tilPassword.setError("Mật khẩu phải có ít nhất 6 ký tự");
            return;
        }
        if (!password.equals(confirmPassword)) {
            binding.tilConfirmPassword.setError("Mật khẩu xác nhận không khớp");
            return;
        }

        setLoading(true);
        authRepository.signUp(email, password, fullName, phone, new ResultCallback<Profile>() {
            @Override
            public void onSuccess(Profile data) {
                if (isFinishing() || isDestroyed()) return;
                setLoading(false);
                Toast.makeText(RegisterActivity.this,
                        "Đăng ký tài khoản thành công!", Toast.LENGTH_SHORT).show();
                setResult(RESULT_OK);
                finish();
            }

            @Override
            public void onError(String errorMessage) {
                if (isFinishing() || isDestroyed()) return;
                setLoading(false);
                String lower = errorMessage != null
                        ? errorMessage.toLowerCase(Locale.ROOT)
                        : "";
                if (lower.contains("confirm") || lower.contains("xác nhận")) {
                    new MaterialAlertDialogBuilder(RegisterActivity.this)
                            .setTitle("Kiểm tra email để xác nhận")
                            .setMessage("Tài khoản đã được tạo. Vui lòng mở email (" + email
                                    + ") và bấm liên kết xác nhận trước khi đăng nhập.")
                            .setPositiveButton("Đã hiểu", (d, w) -> finish())
                            .setCancelable(false)
                            .show();
                } else {
                    Toast.makeText(RegisterActivity.this, errorMessage, Toast.LENGTH_LONG).show();
                }
            }
        });
    }

    private String getText(com.google.android.material.textfield.TextInputEditText et) {
        return et.getText() != null ? et.getText().toString().trim() : "";
    }

    private void setLoading(boolean loading) {
        isLoading = loading;
        binding.btnRegister.setEnabled(!loading);
        binding.progressLoading.setVisibility(loading ? View.VISIBLE : View.GONE);
    }
}
