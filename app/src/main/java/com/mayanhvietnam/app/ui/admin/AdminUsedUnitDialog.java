package com.mayanhvietnam.app.ui.admin;

import android.app.Activity;
import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Toast;
import androidx.recyclerview.widget.LinearLayoutManager;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.mayanhvietnam.app.R;
import com.mayanhvietnam.app.data.model.Branch;
import com.mayanhvietnam.app.data.model.Product;
import com.mayanhvietnam.app.data.model.UsedUnit;
import com.mayanhvietnam.app.data.remote.ResultCallback;
import com.mayanhvietnam.app.data.repository.OrderAdminRepository;
import com.mayanhvietnam.app.data.repository.ProductRepository;
import com.mayanhvietnam.app.databinding.DialogAdminUsedUnitsBinding;
import com.mayanhvietnam.app.ui.animation.MotionKit;
import com.mayanhvietnam.app.ui.common.EdgeToEdgeHelper;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class AdminUsedUnitDialog {

    public interface OnUsedUnitsChangedListener {
        void onUsedUnitsChanged();
    }

    private final Context context;
    private final Product product;
    private final OnUsedUnitsChangedListener listener;
    private final OrderAdminRepository orderAdminRepository;
    private final ProductRepository productRepository;
    private final List<Branch> branches = new ArrayList<>();
    private DialogAdminUsedUnitsBinding binding;
    private BottomSheetDialog dialog;
    private AdminUsedUnitAdapter adapter;

    public AdminUsedUnitDialog(Context context, Product product, OnUsedUnitsChangedListener listener) {
        this.context = context;
        this.product = product;
        this.listener = listener;
        this.orderAdminRepository = new OrderAdminRepository(context);
        this.productRepository = new ProductRepository(context);
    }

    public void show() {
        if (isHostDestroyed()) return;
        dismiss();
        dialog = new BottomSheetDialog(context);
        binding = DialogAdminUsedUnitsBinding.inflate(LayoutInflater.from(context));
        dialog.setContentView(binding.getRoot());
        EdgeToEdgeHelper.applyDialogInsets(dialog, binding.getRoot(), binding.getRoot());
        dialog.setOnDismissListener(d -> {
            binding = null;
            if (dialog == d) {
                dialog = null;
            }
        });

        binding.tvDialogProductTitle.setText("Máy cũ: " + product.getName());

        String[] grades = context.getResources().getStringArray(R.array.used_condition_grades);
        ArrayAdapter<String> gradeAdapter = new ArrayAdapter<>(
                context, android.R.layout.simple_spinner_dropdown_item, grades);
        binding.spinnerConditionGrade.setAdapter(gradeAdapter);

        adapter = new AdminUsedUnitAdapter(unit -> toggleUnitAvailability(unit));
        binding.rvAdminUsedUnits.setLayoutManager(new LinearLayoutManager(context));
        binding.rvAdminUsedUnits.setAdapter(adapter);

        MotionKit.attachSpringPress(binding.btnCloseDialog, binding.btnAddUsedUnit);
        binding.btnCloseDialog.setOnClickListener(v -> dismiss());
        binding.btnAddUsedUnit.setOnClickListener(v -> addNewUsedUnit());

        dialog.show();
        loadBranches();
        loadUsedUnits();
    }

    public void dismiss() {
        if (dialog != null) {
            if (dialog.isShowing()) {
                dialog.dismiss();
            }
            dialog = null;
        }
        binding = null;
    }

    private boolean isHostDestroyed() {
        if (context instanceof Activity) {
            Activity activity = (Activity) context;
            return activity.isFinishing() || activity.isDestroyed();
        }
        return false;
    }

    private boolean isDialogActive() {
        return !isHostDestroyed() && dialog != null && dialog.isShowing() && binding != null;
    }

    private void loadBranches() {
        productRepository.getBranches(new ResultCallback<List<Branch>>() {
            @Override
            public void onSuccess(List<Branch> data) {
                if (!isDialogActive()) return;
                branches.clear();
                if (data != null) branches.addAll(data);
                ArrayAdapter<Branch> branchAdapter = new ArrayAdapter<>(
                        context, android.R.layout.simple_spinner_dropdown_item, branches);
                binding.spinnerBranch.setAdapter(branchAdapter);
            }

            @Override
            public void onError(String errorMessage) {
                if (!isDialogActive()) return;
                Toast.makeText(context,
                        "Không tải được danh sách chi nhánh: " + errorMessage,
                        Toast.LENGTH_LONG).show();
            }
        });
    }

    private void loadUsedUnits() {
        orderAdminRepository.getAllUsedUnitsForProduct(product.getId(),
                new ResultCallback<List<UsedUnit>>() {
                    @Override
                    public void onSuccess(List<UsedUnit> data) {
                        if (!isDialogActive()) return;
                        adapter.setItems(data);
                        boolean empty = (data == null || data.isEmpty());
                        binding.tvEmptyUsed.setVisibility(empty ? View.VISIBLE : View.GONE);
                        binding.rvAdminUsedUnits.setVisibility(empty ? View.GONE : View.VISIBLE);
                    }

                    @Override
                    public void onError(String errorMessage) {
                        if (!isDialogActive()) return;
                        Toast.makeText(context, errorMessage, Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void toggleUnitAvailability(UsedUnit unit) {
        if (!isDialogActive()) return;
        boolean nextAvail = !unit.isAvailable();
        Map<String, Object> updates = new HashMap<>();
        updates.put("is_available", nextAvail);

        orderAdminRepository.updateUsedUnit(unit.getId(), updates, new ResultCallback<UsedUnit>() {
            @Override
            public void onSuccess(UsedUnit data) {
                if (isHostDestroyed()) return;
                Toast.makeText(context,
                        nextAvail ? "Đã mở bán lại máy cũ" : "Đã đánh dấu máy cũ đã bán",
                        Toast.LENGTH_SHORT).show();
                if (isDialogActive()) {
                    loadUsedUnits();
                }
                if (listener != null) listener.onUsedUnitsChanged();
            }

            @Override
            public void onError(String errorMessage) {
                if (isHostDestroyed()) return;
                Toast.makeText(context, errorMessage, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void addNewUsedUnit() {
        if (!isDialogActive()) return;
        String priceRaw = binding.etUsedPrice.getText().toString().replaceAll("[^0-9]", "");
        if (priceRaw.isEmpty()) {
            Toast.makeText(context, "Vui lòng nhập giá bán máy cũ.", Toast.LENGTH_SHORT).show();
            return;
        }
        long price;
        try {
            price = Long.parseLong(priceRaw);
        } catch (NumberFormatException e) {
            Toast.makeText(context, "Giá bán máy cũ không hợp lệ.", Toast.LENGTH_SHORT).show();
            return;
        }
        if (price <= 0L) {
            Toast.makeText(context, "Giá bán máy cũ phải lớn hơn 0đ.", Toast.LENGTH_SHORT).show();
            return;
        }

        String warrantyRaw = binding.etUsedWarranty.getText().toString().replaceAll("[^0-9]", "");
        int warrantyMonths = 6;
        if (!warrantyRaw.isEmpty()) {
            try {
                warrantyMonths = Integer.parseInt(warrantyRaw);
            } catch (NumberFormatException e) {
                Toast.makeText(context, "Thời gian bảo hành không hợp lệ.", Toast.LENGTH_SHORT).show();
                return;
            }
        }
        if (warrantyMonths < 0 || warrantyMonths > 120) {
            Toast.makeText(context, "Thời gian bảo hành phải từ 0 đến 120 tháng.", Toast.LENGTH_SHORT).show();
            return;
        }

        Object selBranch = binding.spinnerBranch.getSelectedItem();
        if (branches.isEmpty() || !(selBranch instanceof Branch)) {
            Toast.makeText(context,
                    "Đang tải danh sách chi nhánh, vui lòng thử lại sau giây lát.",
                    Toast.LENGTH_SHORT).show();
            loadBranches();
            return;
        }
        long branchId = ((Branch) selBranch).getId();

        String grade = "Like new";
        Object selGrade = binding.spinnerConditionGrade.getSelectedItem();
        if (selGrade != null) {
            grade = selGrade.toString();
        }

        String shutter = binding.etUsedShutterSerial.getText().toString().trim();
        if (shutter.isEmpty()) {
            shutter = "Ngoại hình đẹp, hoạt động hoàn hảo";
        }

        String accessories = binding.etUsedAccessories.getText().toString().trim();
        if (accessories.isEmpty()) {
            accessories = "Pin zin, sạc zin, dây đeo";
        }

        Map<String, Object> payload = new HashMap<>();
        payload.put("product_id", product.getId());
        payload.put("branch_id", branchId);
        payload.put("condition_grade", grade);
        payload.put("serial_number", "SN" + (System.currentTimeMillis() % 1000000));
        payload.put("shutter_count", shutter);
        payload.put("price", price);
        payload.put("warranty_months", warrantyMonths);
        payload.put("test_days", 15);
        payload.put("included_accessories", accessories);
        payload.put("is_available", true);

        binding.btnAddUsedUnit.setEnabled(false);
        orderAdminRepository.addUsedUnit(payload, new ResultCallback<UsedUnit>() {
            @Override
            public void onSuccess(UsedUnit data) {
                if (isHostDestroyed()) return;
                if (isDialogActive()) {
                    binding.btnAddUsedUnit.setEnabled(true);
                    binding.etUsedPrice.setText("");
                    binding.etUsedShutterSerial.setText("");
                    loadUsedUnits();
                }
                Toast.makeText(context, "Đã thêm máy cũ vào kho!", Toast.LENGTH_SHORT).show();
                if (listener != null) listener.onUsedUnitsChanged();
            }

            @Override
            public void onError(String errorMessage) {
                if (isHostDestroyed()) return;
                if (isDialogActive()) {
                    binding.btnAddUsedUnit.setEnabled(true);
                }
                Toast.makeText(context, errorMessage, Toast.LENGTH_LONG).show();
            }
        });
    }
}
