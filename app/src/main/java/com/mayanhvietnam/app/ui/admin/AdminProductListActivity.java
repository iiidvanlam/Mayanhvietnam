package com.mayanhvietnam.app.ui.admin;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.Toast;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.mayanhvietnam.app.R;
import com.mayanhvietnam.app.data.local.SessionManager;
import com.mayanhvietnam.app.data.model.Product;
import com.mayanhvietnam.app.data.remote.ResultCallback;
import com.mayanhvietnam.app.data.repository.OrderAdminRepository;
import com.mayanhvietnam.app.databinding.ActivityAdminProductListBinding;
import com.mayanhvietnam.app.ui.animation.MotionKit;
import com.mayanhvietnam.app.ui.common.EdgeToEdgeHelper;
import com.mayanhvietnam.app.ui.common.NavConstants;
import java.util.List;

public class AdminProductListActivity extends AppCompatActivity {

    public static final String EXTRA_EDIT_PRODUCT = "extra_edit_product";
    private static final long SEARCH_DEBOUNCE_MS = 350L;

    private ActivityAdminProductListBinding binding;
    private OrderAdminRepository orderAdminRepository;
    private AdminProductAdapter adapter;
    private String currentQuery = "";
    private int loadRequestSeq = 0;
    private final Handler searchHandler = new Handler(Looper.getMainLooper());
    private Runnable pendingSearchRunnable;
    private AdminUsedUnitDialog activeUsedUnitDialog;
    private AlertDialog activeConfirmDialog;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        MotionKit.applyActivitySlideEnter(this);
        if (!SessionManager.getInstance(this).isAdmin()) {
            Toast.makeText(this, "Không có quyền Admin.", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        binding = ActivityAdminProductListBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        EdgeToEdgeHelper.enable(this, false, true);
        EdgeToEdgeHelper.applyHeaderInsets(binding.layoutToolbar);
        EdgeToEdgeHelper.applyScrollableInsets(binding.rvAdminProducts);

        orderAdminRepository = new OrderAdminRepository(this);

        binding.btnBack.setOnClickListener(v -> MotionKit.finishWithSlide(this));
        MotionKit.attachSpringPress(binding.btnAddProduct);
        binding.btnAddProduct.setOnClickListener(v ->
                MotionKit.startActivityWithSlide(this, new Intent(this, AdminProductFormActivity.class)));

        adapter = new AdminProductAdapter(new AdminProductAdapter.OnAdminProductActionListener() {
            @Override
            public void onEditProduct(Product product) {
                Intent intent = new Intent(AdminProductListActivity.this, AdminProductFormActivity.class);
                intent.putExtra(EXTRA_EDIT_PRODUCT, product);
                intent.putExtra(NavConstants.EXTRA_PRODUCT_ID, product.getId());
                MotionKit.startActivityWithSlide(AdminProductListActivity.this, intent);
            }

            @Override
            public void onManageUsedUnits(Product product) {
                if (activeUsedUnitDialog != null) {
                    activeUsedUnitDialog.dismiss();
                }
                activeUsedUnitDialog = new AdminUsedUnitDialog(
                        AdminProductListActivity.this,
                        product,
                        () -> loadProducts(currentQuery)
                );
                activeUsedUnitDialog.show();
            }

            @Override
            public void onToggleProductActive(Product product) {
                confirmToggleActive(product);
            }
        });

        binding.rvAdminProducts.setLayoutManager(new LinearLayoutManager(this));
        binding.rvAdminProducts.setAdapter(adapter);

        binding.swipeRefresh.setColorSchemeResources(R.color.brand_orange);
        binding.swipeRefresh.setOnRefreshListener(() -> loadProducts(currentQuery));

        binding.etSearchAdminProduct.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                cancelPendingSearch();
                currentQuery = binding.etSearchAdminProduct.getText().toString().trim();
                loadProducts(currentQuery);
                return true;
            }
            return false;
        });

        binding.etSearchAdminProduct.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {}

            @Override
            public void afterTextChanged(Editable s) {
                final String nextQuery = s != null ? s.toString().trim() : "";
                if (nextQuery.equals(currentQuery)) return;
                cancelPendingSearch();
                pendingSearchRunnable = () -> {
                    if (isFinishing() || isDestroyed() || binding == null) return;
                    currentQuery = nextQuery;
                    loadProducts(currentQuery);
                };
                searchHandler.postDelayed(pendingSearchRunnable, SEARCH_DEBOUNCE_MS);
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadProducts(currentQuery);
    }

    @Override
    protected void onDestroy() {
        cancelPendingSearch();
        if (activeUsedUnitDialog != null) {
            activeUsedUnitDialog.dismiss();
            activeUsedUnitDialog = null;
        }
        if (activeConfirmDialog != null) {
            if (activeConfirmDialog.isShowing()) {
                activeConfirmDialog.dismiss();
            }
            activeConfirmDialog = null;
        }
        super.onDestroy();
    }

    private void cancelPendingSearch() {
        if (pendingSearchRunnable != null) {
            searchHandler.removeCallbacks(pendingSearchRunnable);
            pendingSearchRunnable = null;
        }
    }

    private void loadProducts(String query) {
        if (binding == null) return;
        final int requestSeq = ++loadRequestSeq;
        if (!binding.swipeRefresh.isRefreshing()) {
            binding.shimmerProducts.setVisibility(View.VISIBLE);
            binding.rvAdminProducts.setVisibility(View.GONE);
        }
        binding.progressBar.setVisibility(View.GONE);
        binding.tvEmpty.setVisibility(View.GONE);

        orderAdminRepository.getAllProductsForAdmin(query, new ResultCallback<List<Product>>() {
            @Override
            public void onSuccess(List<Product> data) {
                if (isFinishing() || isDestroyed() || binding == null
                        || requestSeq != loadRequestSeq) return;
                binding.progressBar.setVisibility(View.GONE);
                binding.swipeRefresh.setRefreshing(false);
                adapter.setProducts(data);
                boolean empty = data == null || data.isEmpty();
                if (empty) {
                    binding.shimmerProducts.setVisibility(View.GONE);
                    binding.rvAdminProducts.setVisibility(View.GONE);
                    MotionKit.crossFade(null, binding.tvEmpty, 200L);
                } else {
                    binding.tvEmpty.setVisibility(View.GONE);
                    MotionKit.crossFade(binding.shimmerProducts, binding.rvAdminProducts, 220L);
                    MotionKit.runStaggeredEntrance(binding.rvAdminProducts);
                }
            }

            @Override
            public void onError(String errorMessage) {
                if (isFinishing() || isDestroyed() || binding == null
                        || requestSeq != loadRequestSeq) return;
                binding.shimmerProducts.setVisibility(View.GONE);
                binding.progressBar.setVisibility(View.GONE);
                binding.swipeRefresh.setRefreshing(false);
                binding.rvAdminProducts.setVisibility(View.VISIBLE);
                Toast.makeText(AdminProductListActivity.this, errorMessage, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void confirmToggleActive(Product product) {
        if (isFinishing() || isDestroyed()) return;
        if (activeConfirmDialog != null && activeConfirmDialog.isShowing()) {
            activeConfirmDialog.dismiss();
        }
        boolean nextActive = !product.isActive();
        String title = nextActive ? "Mở bán lại sản phẩm" : "Ẩn sản phẩm khỏi cửa hàng";
        String msg = (nextActive ? "Mở bán lại \"" : "Ẩn sản phẩm \"")
                + product.getName() + "\"?";

        activeConfirmDialog = new MaterialAlertDialogBuilder(this)
                .setTitle(title)
                .setMessage(msg)
                .setNegativeButton("Hủy", null)
                .setPositiveButton("Xác nhận", (d, w) ->
                        orderAdminRepository.setProductActive(product.getId(), nextActive,
                                new ResultCallback<Boolean>() {
                                    @Override
                                    public void onSuccess(Boolean data) {
                                        if (isFinishing() || isDestroyed()) return;
                                        Toast.makeText(AdminProductListActivity.this,
                                                nextActive ? "Đã mở bán sản phẩm" : "Đã ẩn sản phẩm",
                                                Toast.LENGTH_SHORT).show();
                                        loadProducts(currentQuery);
                                    }

                                    @Override
                                    public void onError(String errorMessage) {
                                        if (isFinishing() || isDestroyed()) return;
                                        Toast.makeText(AdminProductListActivity.this,
                                                errorMessage, Toast.LENGTH_SHORT).show();
                                    }
                                }))
                .create();
        activeConfirmDialog.setOnDismissListener(d -> {
            if (activeConfirmDialog == d) {
                activeConfirmDialog = null;
            }
        });
        activeConfirmDialog.show();
    }
}
