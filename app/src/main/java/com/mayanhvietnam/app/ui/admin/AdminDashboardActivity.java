package com.mayanhvietnam.app.ui.admin;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Toast;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import com.mayanhvietnam.app.R;
import com.mayanhvietnam.app.data.local.SessionManager;
import com.mayanhvietnam.app.data.model.AuthModels;
import com.mayanhvietnam.app.data.remote.ResultCallback;
import com.mayanhvietnam.app.data.repository.OrderAdminRepository;
import com.mayanhvietnam.app.databinding.ActivityAdminDashboardBinding;
import com.mayanhvietnam.app.ui.animation.AnimatedCounterUtil;
import com.mayanhvietnam.app.ui.animation.MotionKit;
import com.mayanhvietnam.app.ui.common.EdgeToEdgeHelper;

public class AdminDashboardActivity extends AppCompatActivity {

    private ActivityAdminDashboardBinding binding;
    private SessionManager sessionManager;
    private OrderAdminRepository orderAdminRepository;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        MotionKit.applyActivitySlideEnter(this);
        sessionManager = SessionManager.getInstance(this);
        if (!sessionManager.isAdmin()) {
            Toast.makeText(this, "Chỉ Quản trị viên (Admin) mới có quyền truy cập.", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        binding = ActivityAdminDashboardBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        EdgeToEdgeHelper.enable(this, false, true);
        EdgeToEdgeHelper.applyHeaderInsets(binding.layoutToolbar);
        EdgeToEdgeHelper.applyScrollableInsets(binding.scrollDashboard);

        orderAdminRepository = new OrderAdminRepository(this);

        binding.btnBack.setOnClickListener(v -> MotionKit.finishWithSlide(this));
        binding.swipeRefresh.setColorSchemeResources(R.color.brand_orange);
        binding.swipeRefresh.setOnRefreshListener(this::loadDashboardStats);

        MotionKit.attachSpringPress(binding.cardManageProducts, binding.cardManageOrders, binding.btnQuickAddProduct);
        MotionKit.animateListEntrance(binding.layoutDashboardContent);

        binding.cardManageProducts.setOnClickListener(v ->
                MotionKit.startActivityWithSlide(this, new Intent(this, AdminProductListActivity.class)));

        binding.cardManageOrders.setOnClickListener(v ->
                MotionKit.startActivityWithSlide(this, new Intent(this, AdminOrderListActivity.class)));

        binding.btnQuickAddProduct.setOnClickListener(v ->
                MotionKit.startActivityWithSlide(this, new Intent(this, AdminProductFormActivity.class)));
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (sessionManager != null && sessionManager.isAdmin()) {
            loadDashboardStats();
        }
    }

    private void loadDashboardStats() {
        if (binding == null) return;
        binding.swipeRefresh.setRefreshing(true);

        orderAdminRepository.getAdminDashboardStats(new ResultCallback<AuthModels.DashboardStats>() {
            @Override
            public void onSuccess(AuthModels.DashboardStats data) {
                if (isFinishing() || isDestroyed() || binding == null) return;
                binding.swipeRefresh.setRefreshing(false);
                if (data != null) {
                    AnimatedCounterUtil.animateInt(binding.tvStatProducts, data.totalProducts);
                    AnimatedCounterUtil.animateInt(binding.tvStatUsedUnits, data.availableUsedUnits);
                    AnimatedCounterUtil.animateInt(binding.tvStatPendingOrders, data.pendingOrders);
                    AnimatedCounterUtil.animateInt(binding.tvStatTotalOrders, data.totalOrders);
                    AnimatedCounterUtil.animateVnd(binding.tvStatRevenue, data.totalRevenue);
                }
            }

            @Override
            public void onError(String errorMessage) {
                if (isFinishing() || isDestroyed() || binding == null) return;
                binding.swipeRefresh.setRefreshing(false);
                Toast.makeText(AdminDashboardActivity.this, errorMessage, Toast.LENGTH_SHORT).show();
            }
        });
    }
}
