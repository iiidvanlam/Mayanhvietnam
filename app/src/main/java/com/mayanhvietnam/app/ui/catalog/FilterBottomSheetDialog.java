package com.mayanhvietnam.app.ui.catalog;

import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import com.google.android.material.chip.Chip;
import com.mayanhvietnam.app.R;
import com.mayanhvietnam.app.data.model.Brand;
import com.mayanhvietnam.app.databinding.BottomSheetFilterBinding;
import com.mayanhvietnam.app.ui.animation.MotionKit;
import com.mayanhvietnam.app.ui.common.EdgeToEdgeHelper;
import com.mayanhvietnam.app.util.CurrencyFormatter;
import com.mayanhvietnam.app.util.FilterQueryBuilder;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

public class FilterBottomSheetDialog extends BottomSheetDialogFragment {

    public static final String REQUEST_KEY = "filter_bottom_sheet_result";
    public static final String RESULT_STATE = "result_filter_state";
    private static final String ARG_STATE = "arg_filter_state";
    private static final String[][] SUB_TYPE_OPTIONS = new String[][]{
            {"Mirrorless", "Mirrorless"},
            {"DSLR", "DSLR"},
            {"Compact", "Compact"},
            {"Film", "Film & Instax"},
            {"Zoom", "Ống kính Zoom"},
            {"Prime", "Ống kính Prime"},
            {"Cinema", "Ống kính Cinema"},
            {"Mount", "Ngàm chuyển (Mount)"},
            {"Camcorder", "Máy quay phim"},
            {"ActionCam", "Action Camera"},
            {"Flycam", "Flycam / Drone"},
            {"Gimbal", "Gimbal chống rung"},
            {"StudioLight", "Đèn Studio / LED"},
            {"Flash", "Đèn Flash"},
            {"Microphone", "Micro thu âm"},
            {"SDCard", "Thẻ nhớ (SDCard)"},
            {"Battery", "Pin & Sạc"},
            {"Tripod", "Chân máy (Tripod)"},
            {"Bag", "Túi / Balo"},
            {"Filter", "Kính lọc (Filter)"},
            {"Cage", "SmallRig / Cage"},
            {"DryCabinet", "Tủ chống ẩm"}
    };

    public static class FilterState implements Serializable {
        public float minMillion = 0f;
        public float maxMillion = 100f;
        public String conditionMode = FilterQueryBuilder.CONDITION_ALL;
        public ArrayList<Long> selectedBrandIds = new ArrayList<>();
        public String subType = null;
        public ArrayList<Brand> availableBrands = new ArrayList<>();
    }

    public interface OnFilterAppliedListener {
        void onFilterApplied(FilterState state);
    }

    private BottomSheetFilterBinding binding;
    private FilterState initialState;
    private OnFilterAppliedListener listener;

    public static FilterBottomSheetDialog newInstance(FilterState state) {
        FilterBottomSheetDialog dialog = new FilterBottomSheetDialog();
        Bundle args = new Bundle();
        args.putSerializable(ARG_STATE, state);
        dialog.setArguments(args);
        return dialog;
    }

    public void setOnFilterAppliedListener(OnFilterAppliedListener listener) {
        this.listener = listener;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = BottomSheetFilterBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        if (getArguments() != null) {
            initialState = androidx.core.os.BundleCompat.getSerializable(
                    getArguments(), ARG_STATE, FilterState.class);
        }
        if (initialState == null) {
            initialState = new FilterState();
        }

        binding.btnCloseSheet.setOnClickListener(v -> dismiss());

        setupPriceSlider();
        setupConditionChips();
        setupBrandChips();
        setupSubTypeChips();
        applyStateToUi(initialState);

        binding.btnReset.setOnClickListener(v -> {
            FilterState reset = new FilterState();
            reset.availableBrands = initialState.availableBrands;
            applyStateToUi(reset);
        });

        MotionKit.attachSpringPress(binding.btnReset, binding.btnApply);

        binding.btnApply.setOnClickListener(v -> {
            FilterState result = collectCurrentState();
            Bundle resultBundle = new Bundle();
            resultBundle.putSerializable(RESULT_STATE, result);
            getParentFragmentManager().setFragmentResult(REQUEST_KEY, resultBundle);
            if (listener != null) {
                listener.onFilterApplied(result);
            }
            dismiss();
        });
    }

    @Override
    public void onStart() {
        super.onStart();
        if (binding != null) {
            EdgeToEdgeHelper.applyDialogInsets(
                    getDialog(), binding.getRoot(), binding.layoutFilterBottomActions);
        }
    }

    @Override
    public void onDestroyView() {
        binding = null;
        super.onDestroyView();
    }

    private void setupPriceSlider() {
        binding.sliderPrice.addOnChangeListener((slider, value, fromUser) -> {
            List<Float> vals = slider.getValues();
            if (vals.size() >= 2) {
                binding.tvPriceRangeValue.setText(
                        CurrencyFormatter.formatMillionsRange(vals.get(0), vals.get(1)));
            }
        });
    }

    private void setupConditionChips() {
        styleFilterChip(binding.chipCondAll);
        styleFilterChip(binding.chipCondNew);
        styleFilterChip(binding.chipCondUsed);
    }

    private void setupBrandChips() {
        binding.chipGroupFilterBrands.removeAllViews();
        if (initialState.availableBrands == null) return;
        for (Brand brand : initialState.availableBrands) {
            Chip chip = createFilterChip(brand.getName());
            chip.setTag(brand.getId());
            binding.chipGroupFilterBrands.addView(chip);
        }
    }

    private void setupSubTypeChips() {
        binding.chipGroupSubType.removeAllViews();
        for (String[] pair : SUB_TYPE_OPTIONS) {
            Chip chip = createFilterChip(pair[1]);
            chip.setTag(pair[0]);
            binding.chipGroupSubType.addView(chip);
        }
    }

    private Chip createFilterChip(String label) {
        Chip chip = new Chip(requireContext());
        chip.setText(label);
        chip.setCheckable(true);
        chip.setClickable(true);
        styleFilterChip(chip);
        return chip;
    }

    private void styleFilterChip(Chip chip) {
        int[][] states = new int[][]{
                new int[]{android.R.attr.state_checked},
                new int[]{}
        };
        int[] bgColors = new int[]{
                ContextCompat.getColor(requireContext(), R.color.chip_selected_bg),
                ContextCompat.getColor(requireContext(), R.color.chip_unselected_bg)
        };
        int[] textColors = new int[]{
                ContextCompat.getColor(requireContext(), R.color.brand_orange_dark),
                ContextCompat.getColor(requireContext(), R.color.text_primary)
        };
        int[] strokeColors = new int[]{
                ContextCompat.getColor(requireContext(), R.color.brand_orange),
                ContextCompat.getColor(requireContext(), R.color.divider)
        };
        chip.setChipBackgroundColor(new ColorStateList(states, bgColors));
        chip.setTextColor(new ColorStateList(states, textColors));
        chip.setChipStrokeColor(new ColorStateList(states, strokeColors));
        chip.setChipStrokeWidth(getResources().getDimension(R.dimen.stroke_width_thin));
    }

    private void applyStateToUi(FilterState state) {
        float min = Math.max(0f, Math.min(100f, state.minMillion));
        float max = Math.max(min, Math.min(100f, state.maxMillion));
        binding.sliderPrice.setValues(min, max);
        binding.tvPriceRangeValue.setText(CurrencyFormatter.formatMillionsRange(min, max));

        if (FilterQueryBuilder.CONDITION_NEW_ONLY.equalsIgnoreCase(state.conditionMode)) {
            binding.chipCondNew.setChecked(true);
        } else if (FilterQueryBuilder.CONDITION_USED_ONLY.equalsIgnoreCase(state.conditionMode)) {
            binding.chipCondUsed.setChecked(true);
        } else {
            binding.chipCondAll.setChecked(true);
        }

        for (int i = 0; i < binding.chipGroupFilterBrands.getChildCount(); i++) {
            View child = binding.chipGroupFilterBrands.getChildAt(i);
            if (child instanceof Chip) {
                Chip chip = (Chip) child;
                Object tag = chip.getTag();
                boolean selected = tag instanceof Long && state.selectedBrandIds != null
                        && state.selectedBrandIds.contains((Long) tag);
                chip.setChecked(selected);
            }
        }

        for (int i = 0; i < binding.chipGroupSubType.getChildCount(); i++) {
            View child = binding.chipGroupSubType.getChildAt(i);
            if (child instanceof Chip) {
                Chip chip = (Chip) child;
                Object tag = chip.getTag();
                boolean selected = tag instanceof String && state.subType != null
                        && state.subType.equals(tag);
                chip.setChecked(selected);
            }
        }
    }

    private FilterState collectCurrentState() {
        FilterState out = new FilterState();
        out.availableBrands = initialState.availableBrands != null
                ? initialState.availableBrands
                : new ArrayList<>();

        List<Float> sliderVals = binding.sliderPrice.getValues();
        if (sliderVals.size() >= 2) {
            out.minMillion = sliderVals.get(0);
            out.maxMillion = sliderVals.get(1);
        }

        int condId = binding.chipGroupCondition.getCheckedChipId();
        if (condId == R.id.chip_cond_new) {
            out.conditionMode = FilterQueryBuilder.CONDITION_NEW_ONLY;
        } else if (condId == R.id.chip_cond_used) {
            out.conditionMode = FilterQueryBuilder.CONDITION_USED_ONLY;
        } else {
            out.conditionMode = FilterQueryBuilder.CONDITION_ALL;
        }

        out.selectedBrandIds = new ArrayList<>();
        for (int i = 0; i < binding.chipGroupFilterBrands.getChildCount(); i++) {
            View child = binding.chipGroupFilterBrands.getChildAt(i);
            if (child instanceof Chip && ((Chip) child).isChecked()) {
                Object tag = child.getTag();
                if (tag instanceof Long) {
                    out.selectedBrandIds.add((Long) tag);
                }
            }
        }

        out.subType = null;
        int subId = binding.chipGroupSubType.getCheckedChipId();
        if (subId != View.NO_ID) {
            View subView = binding.chipGroupSubType.findViewById(subId);
            if (subView != null && subView.getTag() instanceof String) {
                out.subType = (String) subView.getTag();
            }
        }
        return out;
    }
}
