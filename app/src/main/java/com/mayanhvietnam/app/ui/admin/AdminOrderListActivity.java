package com.mayanhvietnam.app.ui.admin;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Toast;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import com.mayanhvietnam.app.R;
import com.mayanhvietnam.app.data.local.SessionManager;
import com.mayanhvietnam.app.data.model.Order;
import com.mayanhvietnam.app.data.remote.ResultCallback;
import com.mayanhvietnam.app.data.repository.OrderAdminRepository;
import com.mayanhvietnam.app.databinding.ActivityAdminOrderListBinding;
import com.mayanhvietnam.app.ui.animation.MotionKit;
import com.mayanhvietnam.app.ui.common.EdgeToEdgeHelper;
import com.mayanhvietnam.app.ui.common.NavConstants;
import java.util.List;

public class AdminOrderListActivity extends AppCompatActivity {

    private ActivityAdminOrderListBinding binding;
    private OrderAdminRepository orderAdminRepository;
    private AdminOrderAdapter adapter;
    private String currentStatusFilter = "all";
    private int loadRequestSeq = 0;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        MotionKit.applyActivitySlideEnter(this);
        if (!SessionManager.getInstance(this).isAdmin()) {
            Toast.makeText(this, "Không có quyền Admin.", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        binding = ActivityAdminOrderListBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        EdgeToEdgeHelper.enable(this, false, true);
        EdgeToEdgeHelper.applyHeaderInsets(binding.layoutToolbar);
        EdgeToEdgeHelper.applyScrollableInsets(binding.rvAdminOrders);

        orderAdminRepository = new OrderAdminRepository(this);

        binding.btnBack.setOnClickListener(v -> MotionKit.finishWithSlide(this));

        adapter = new AdminOrderAdapter(order -> {
            Intent intent = new Intent(AdminOrderListActivity.this, AdminOrderDetailActivity.class);
            intent.putExtra(NavConstants.EXTRA_ORDER, order);
            intent.putExtra(NavConstants.EXTRA_ORDER_ID, order.getId());
            MotionKit.startActivityWithSlide(AdminOrderListActivity.this, intent);
        });

        binding.rvAdminOrders.setLayoutManager(new LinearLayoutManager(this));
        binding.rvAdminOrders.setAdapter(adapter);

        binding.swipeRefresh.setColorSchemeResources(R.color.brand_orange);
        binding.swipeRefresh.setOnRefreshListener(this::loadOrders);

        binding.chipGroupOrderStatus.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.isEmpty()) return;
            int id = checkedIds.get(0);
            if (id == R.id.chip_status_pending) {
                currentStatusFilter = "pending";
            } else if (id == R.id.chip_status_confirmed) {
                currentStatusFilter = "confirmed";
            } else if (id == R.id.chip_status_shipping) {
                currentStatusFilter = "shipping";
            } else if (id == R.id.chip_status_completed) {
                currentStatusFilter = "completed";
            } else if (id == R.id.chip_status_cancelled) {
                currentStatusFilter = "cancelled";
            } else {
                currentStatusFilter = "all";
            }
            loadOrders();
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadOrders();
    }

    private void loadOrders() {
        if (binding == null) return;
        final int requestSeq = ++loadRequestSeq;
        if (!binding.swipeRefresh.isRefreshing()) {
            binding.shimmerOrders.setVisibility(View.VISIBLE);
            binding.rvAdminOrders.setVisibility(View.GONE);
        }
        binding.progressBar.setVisibility(View.GONE);
        binding.tvEmptyOrders.setVisibility(View.GONE);

        orderAdminRepository.getAllOrdersForAdmin(currentStatusFilter,
                new ResultCallback<List<Order>>() {
                    @Override
                    public void onSuccess(List<Order> data) {
                        if (isFinishing() || isDestroyed() || binding == null
                                || requestSeq != loadRequestSeq) return;
                        binding.progressBar.setVisibility(View.GONE);
                        binding.swipeRefresh.setRefreshing(false);
                        adapter.setOrders(data);
                        boolean empty = data == null || data.isEmpty();
                        if (empty) {
                            binding.shimmerOrders.setVisibility(View.GONE);
                            binding.rvAdminOrders.setVisibility(View.GONE);
                            MotionKit.crossFade(null, binding.tvEmptyOrders, 200L);
                        } else {
                            binding.tvEmptyOrders.setVisibility(View.GONE);
                            MotionKit.crossFade(binding.shimmerOrders, binding.rvAdminOrders, 220L);
                            MotionKit.runStaggeredEntrance(binding.rvAdminOrders);
                        }
                    }

                    @Override
                    public void onError(String errorMessage) {
                        if (isFinishing() || isDestroyed() || binding == null
                                || requestSeq != loadRequestSeq) return;
                        binding.shimmerOrders.setVisibility(View.GONE);
                        binding.progressBar.setVisibility(View.GONE);
                        binding.swipeRefresh.setRefreshing(false);
                        binding.rvAdminOrders.setVisibility(View.VISIBLE);
                        Toast.makeText(AdminOrderListActivity.this, errorMessage, Toast.LENGTH_SHORT).show();
                    }
                });
    }
}
