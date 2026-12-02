package com.mayanhvietnam.app.ui.catalog;

import android.content.res.ColorStateList;
import android.graphics.drawable.TransitionDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.GridLayoutManager;
import com.google.android.material.chip.Chip;
import com.google.android.material.tabs.TabLayout;
import com.mayanhvietnam.app.R;
import com.mayanhvietnam.app.data.model.Brand;
import com.mayanhvietnam.app.data.model.Product;
import com.mayanhvietnam.app.data.remote.ResultCallback;
import com.mayanhvietnam.app.data.repository.ProductRepository;
import com.mayanhvietnam.app.databinding.FragmentCatalogBinding;
import com.mayanhvietnam.app.ui.animation.MotionKit;
import com.mayanhvietnam.app.ui.common.EdgeToEdgeHelper;
import com.mayanhvietnam.app.ui.common.ProductCardAdapter;
import com.mayanhvietnam.app.util.FilterQueryBuilder;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class CatalogFragment extends Fragment {

    private static final long SEARCH_DEBOUNCE_MS = 350L;

    private FragmentCatalogBinding binding;
    private ProductRepository productRepository;
    private ProductCardAdapter productAdapter;

    private final Handler searchHandler = new Handler(Looper.getMainLooper());
    private Runnable pendingSearchRunnable;

    private final ArrayList<Brand> brands = new ArrayList<>();
    private final ArrayList<Long> selectedBrandIds = new ArrayList<>();
    private String selectedProductType = null;
    private String searchKeyword = "";
    private String conditionMode = FilterQueryBuilder.CONDITION_ALL;
    private String selectedSubType = null;
    private float minPriceMillion = 0f;
    private float maxPriceMillion = 100f;
    private int sortMode = FilterQueryBuilder.SORT_DEFAULT;

    private boolean isUpdatingUi = false;
    private int loadRequestSeq = 0;
    private boolean hasPendingExternalFilter = false;
    private String pendingExternalType = null;
    private String pendingExternalKeyword = null;
    private boolean pendingExternalUsedOnly = false;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentCatalogBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        EdgeToEdgeHelper.applyStatusBarSpacerInsets(binding.statusBarSpacer);
        EdgeToEdgeHelper.applyHorizontalCutoutInsets(binding.catalogHeader);
        EdgeToEdgeHelper.applyHorizontalCutoutInsets(binding.scrollBrandChips);
        EdgeToEdgeHelper.applyHorizontalCutoutInsets(binding.layoutSortFilterBar);
        EdgeToEdgeHelper.applyHorizontalCutoutInsets(binding.rvCatalogProducts);
        productRepository = new ProductRepository(requireContext());

        productAdapter = new ProductCardAdapter(false, false);
        binding.rvCatalogProducts.setLayoutManager(new GridLayoutManager(requireContext(), 2));
        binding.rvCatalogProducts.setAdapter(productAdapter);

        setupTabs();
        setupSearchBar();
        setupSortSpinner();
        setupFilterActions();

        binding.appBarCatalog.addOnOffsetChangedListener((appBarLayout, verticalOffset) -> {
            if (binding != null) {
                binding.swipeRefresh.setEnabled(verticalOffset == 0);
            }
        });

        getChildFragmentManager().setFragmentResultListener(
                FilterBottomSheetDialog.REQUEST_KEY,
                getViewLifecycleOwner(),
                (requestKey, bundle) -> {
                    if (!isAdded() || binding == null || bundle == null) return;
                    FilterBottomSheetDialog.FilterState applied =
                            androidx.core.os.BundleCompat.getSerializable(
                                    bundle,
                                    FilterBottomSheetDialog.RESULT_STATE,
                                    FilterBottomSheetDialog.FilterState.class);
                    if (applied != null) {
                        applyFilterSheetResult(applied);
                    }
                }
        );

        binding.swipeRefresh.setColorSchemeResources(R.color.brand_orange);
        binding.swipeRefresh.setOnRefreshListener(this::loadProducts);

        loadBrands();

        if (hasPendingExternalFilter) {
            hasPendingExternalFilter = false;
            applyExternalFilterNow(pendingExternalType, pendingExternalKeyword, pendingExternalUsedOnly);
        } else {
            loadProducts();
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        if (productAdapter != null) {
            productAdapter.notifyDataSetChanged();
        }
    }

    @Override
    public void onHiddenChanged(boolean hidden) {
        super.onHiddenChanged(hidden);
        if (!hidden && productAdapter != null && isAdded() && binding != null) {
            productAdapter.notifyDataSetChanged();
        }
    }

    @Override
    public void onDestroyView() {
        if (pendingSearchRunnable != null) {
            searchHandler.removeCallbacks(pendingSearchRunnable);
            pendingSearchRunnable = null;
        }
        binding = null;
        super.onDestroyView();
    }

    public void applyExternalFilter(String productType, String keyword, boolean usedOnly) {
        if (!isAdded() || binding == null) {
            hasPendingExternalFilter = true;
            pendingExternalType = productType;
            pendingExternalKeyword = keyword;
            pendingExternalUsedOnly = usedOnly;
            return;
        }
        applyExternalFilterNow(productType, keyword, usedOnly);
    }

    private void applyExternalFilterNow(String productType, String keyword, boolean usedOnly) {
        selectedProductType = (productType != null && !productType.trim().isEmpty())
                ? productType.trim()
                : null;
        conditionMode = usedOnly
                ? FilterQueryBuilder.CONDITION_USED_ONLY
                : FilterQueryBuilder.CONDITION_ALL;
        searchKeyword = keyword != null ? keyword.trim() : "";
        selectedBrandIds.clear();
        selectedSubType = null;
        minPriceMillion = 0f;
        maxPriceMillion = 100f;

        if (pendingSearchRunnable != null) {
            searchHandler.removeCallbacks(pendingSearchRunnable);
            pendingSearchRunnable = null;
        }

        isUpdatingUi = true;
        binding.etSearch.setText(searchKeyword);
        binding.btnClearSearch.setVisibility(searchKeyword.isEmpty() ? View.GONE : View.VISIBLE);
        selectMatchingTypeTab();
        syncBrandChipsFromState();
        isUpdatingUi = false;

        loadProducts();
    }

    private void setupTabs() {
        binding.tabProductTypes.addTab(binding.tabProductTypes.newTab().setText(R.string.tab_all));
        binding.tabProductTypes.addTab(binding.tabProductTypes.newTab().setText(R.string.quick_cat_camera));
        binding.tabProductTypes.addTab(binding.tabProductTypes.newTab().setText(R.string.quick_cat_lens));
        binding.tabProductTypes.addTab(binding.tabProductTypes.newTab().setText(R.string.quick_cat_video));
        binding.tabProductTypes.addTab(binding.tabProductTypes.newTab().setText(R.string.quick_cat_action));
        binding.tabProductTypes.addTab(binding.tabProductTypes.newTab().setText(R.string.quick_cat_flycam));
        binding.tabProductTypes.addTab(binding.tabProductTypes.newTab().setText(R.string.quick_cat_studio));
        binding.tabProductTypes.addTab(binding.tabProductTypes.newTab().setText(R.string.quick_cat_accessory));
        binding.tabProductTypes.addTab(binding.tabProductTypes.newTab().setText(R.string.tab_used_goods));

        binding.tabProductTypes.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(TabLayout.Tab tab) {
                if (isUpdatingUi) return;
                switch (tab.getPosition()) {
                    case 1:
                        selectedProductType = "camera";
                        conditionMode = FilterQueryBuilder.CONDITION_ALL;
                        break;
                    case 2:
                        selectedProductType = "lens";
                        conditionMode = FilterQueryBuilder.CONDITION_ALL;
                        break;
                    case 3:
                        selectedProductType = "video_camera";
                        conditionMode = FilterQueryBuilder.CONDITION_ALL;
                        break;
                    case 4:
                        selectedProductType = "action_camera";
                        conditionMode = FilterQueryBuilder.CONDITION_ALL;
                        break;
                    case 5:
                        selectedProductType = "flycam";
                        conditionMode = FilterQueryBuilder.CONDITION_ALL;
                        break;
                    case 6:
                        selectedProductType = "studio";
                        conditionMode = FilterQueryBuilder.CONDITION_ALL;
                        break;
                    case 7:
                        selectedProductType = "accessory";
                        conditionMode = FilterQueryBuilder.CONDITION_ALL;
                        break;
                    case 8:
                        selectedProductType = null;
                        conditionMode = FilterQueryBuilder.CONDITION_USED_ONLY;
                        break;
                    case 0:
                    default:
                        selectedProductType = null;
                        conditionMode = FilterQueryBuilder.CONDITION_ALL;
                        break;
                }
                loadProducts();
            }

            @Override
            public void onTabUnselected(TabLayout.Tab tab) {}

            @Override
            public void onTabReselected(TabLayout.Tab tab) {}
        });
    }

    private void setupSearchBar() {
        binding.etSearch.setOnFocusChangeListener((v, hasFocus) -> {
            if (binding == null) return;
            if (binding.searchBoxContainer.getBackground() instanceof TransitionDrawable) {
                TransitionDrawable td = (TransitionDrawable) binding.searchBoxContainer.getBackground();
                if (hasFocus) {
                    td.startTransition(180);
                } else {
                    td.reverseTransition(180);
                }
            }
        });

        binding.etSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (isUpdatingUi || binding == null) return;
                String current = s != null ? s.toString() : "";
                binding.btnClearSearch.setVisibility(current.trim().isEmpty() ? View.GONE : View.VISIBLE);
                if (pendingSearchRunnable != null) {
                    searchHandler.removeCallbacks(pendingSearchRunnable);
                }
                pendingSearchRunnable = () -> {
                    if (!isAdded() || binding == null) return;
                    searchKeyword = current.trim();
                    loadProducts();
                };
                searchHandler.postDelayed(pendingSearchRunnable, SEARCH_DEBOUNCE_MS);
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });

        binding.etSearch.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                if (pendingSearchRunnable != null) {
                    searchHandler.removeCallbacks(pendingSearchRunnable);
                    pendingSearchRunnable = null;
                }
                searchKeyword = binding.etSearch.getText() != null
                        ? binding.etSearch.getText().toString().trim()
                        : "";
                loadProducts();
                return true;
            }
            return false;
        });

        binding.btnClearSearch.setOnClickListener(v -> {
            if (pendingSearchRunnable != null) {
                searchHandler.removeCallbacks(pendingSearchRunnable);
                pendingSearchRunnable = null;
            }
            isUpdatingUi = true;
            binding.etSearch.setText("");
            binding.btnClearSearch.setVisibility(View.GONE);
            isUpdatingUi = false;
            searchKeyword = "";
            loadProducts();
        });
    }

    private void setupSortSpinner() {
        ArrayAdapter<CharSequence> sortAdapter = ArrayAdapter.createFromResource(
                requireContext(), R.array.catalog_sort_options, android.R.layout.simple_spinner_item);
        sortAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        binding.spinnerSort.setAdapter(sortAdapter);
        binding.spinnerSort.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (sortMode == position) return;
                sortMode = position;
                loadProducts();
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        });
    }

    private void setupFilterActions() {
        MotionKit.attachSpringPress(binding.btnFilter, binding.btnResetFilters);
        binding.btnFilter.setOnClickListener(v -> openFilterBottomSheet());
        binding.btnResetFilters.setOnClickListener(v -> resetAllFilters());
    }

    private void openFilterBottomSheet() {
        FilterBottomSheetDialog.FilterState state = new FilterBottomSheetDialog.FilterState();
        state.minMillion = minPriceMillion;
        state.maxMillion = maxPriceMillion;
        state.conditionMode = conditionMode;
        state.selectedBrandIds = new ArrayList<>(selectedBrandIds);
        state.subType = selectedSubType;
        state.availableBrands = new ArrayList<>(brands);

        FilterBottomSheetDialog sheet = FilterBottomSheetDialog.newInstance(state);
        sheet.show(getChildFragmentManager(), "filter_sheet");
    }

    private void applyFilterSheetResult(@NonNull FilterBottomSheetDialog.FilterState applied) {
        if (!isAdded() || binding == null) return;
        minPriceMillion = applied.minMillion;
        maxPriceMillion = applied.maxMillion;
        conditionMode = applied.conditionMode;
        selectedBrandIds.clear();
        if (applied.selectedBrandIds != null) {
            selectedBrandIds.addAll(applied.selectedBrandIds);
        }
        selectedSubType = applied.subType;

        isUpdatingUi = true;
        if (FilterQueryBuilder.CONDITION_USED_ONLY.equalsIgnoreCase(conditionMode)
                && selectedProductType == null) {
            selectTabPosition(8);
        } else if (!FilterQueryBuilder.CONDITION_USED_ONLY.equalsIgnoreCase(conditionMode)
                && selectedProductType == null) {
            selectTabPosition(0);
        }
        syncBrandChipsFromState();
        isUpdatingUi = false;

        loadProducts();
    }

    private void resetAllFilters() {
        selectedProductType = null;
        searchKeyword = "";
        conditionMode = FilterQueryBuilder.CONDITION_ALL;
        selectedBrandIds.clear();
        selectedSubType = null;
        minPriceMillion = 0f;
        maxPriceMillion = 100f;
        sortMode = FilterQueryBuilder.SORT_DEFAULT;

        isUpdatingUi = true;
        binding.etSearch.setText("");
        binding.btnClearSearch.setVisibility(View.GONE);
        selectTabPosition(0);
        syncBrandChipsFromState();
        binding.spinnerSort.setSelection(0);
        isUpdatingUi = false;

        loadProducts();
    }

    private void loadBrands() {
        productRepository.getBrands(new ResultCallback<List<Brand>>() {
            @Override
            public void onSuccess(List<Brand> data) {
                if (!isAdded() || binding == null) return;
                brands.clear();
                if (data != null) brands.addAll(data);
                renderBrandChips();
            }

            @Override
            public void onError(String errorMessage) {
                // Non-fatal: catalog still works without brand quick chips
            }
        });
    }

    private void renderBrandChips() {
        if (binding == null) return;
        binding.chipGroupBrands.removeAllViews();

        Chip allChip = createQuickChip("Tất cả hãng");
        allChip.setTag(null);
        allChip.setChecked(selectedBrandIds.isEmpty());
        binding.chipGroupBrands.addView(allChip);

        for (Brand brand : brands) {
            Chip chip = createQuickChip(brand.getName());
            chip.setTag(brand.getId());
            chip.setChecked(selectedBrandIds.size() == 1 && selectedBrandIds.contains(brand.getId()));
            binding.chipGroupBrands.addView(chip);
        }

        binding.chipGroupBrands.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (isUpdatingUi) return;
            selectedBrandIds.clear();
            if (checkedIds != null && !checkedIds.isEmpty()) {
                View checkedView = group.findViewById(checkedIds.get(0));
                if (checkedView != null && checkedView.getTag() instanceof Long) {
                    selectedBrandIds.add((Long) checkedView.getTag());
                }
            }
            loadProducts();
        });
    }

    private Chip createQuickChip(String label) {
        Chip chip = new Chip(requireContext());
        chip.setText(label);
        chip.setCheckable(true);
        chip.setClickable(true);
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
        return chip;
    }

    private void syncBrandChipsFromState() {
        if (binding == null || binding.chipGroupBrands.getChildCount() == 0) return;
        Long singleBrandId = selectedBrandIds.size() == 1 ? selectedBrandIds.get(0) : null;
        for (int i = 0; i < binding.chipGroupBrands.getChildCount(); i++) {
            View child = binding.chipGroupBrands.getChildAt(i);
            if (child instanceof Chip) {
                Chip chip = (Chip) child;
                Object tag = chip.getTag();
                if (tag == null) {
                    chip.setChecked(selectedBrandIds.isEmpty());
                } else if (tag instanceof Long) {
                    chip.setChecked(singleBrandId != null && singleBrandId.equals(tag));
                }
            }
        }
    }

    private void selectMatchingTypeTab() {
        if (FilterQueryBuilder.CONDITION_USED_ONLY.equalsIgnoreCase(conditionMode)
                && selectedProductType == null) {
            selectTabPosition(8);
        } else if ("camera".equalsIgnoreCase(selectedProductType)) {
            selectTabPosition(1);
        } else if ("lens".equalsIgnoreCase(selectedProductType)) {
            selectTabPosition(2);
        } else if ("video_camera".equalsIgnoreCase(selectedProductType)) {
            selectTabPosition(3);
        } else if ("action_camera".equalsIgnoreCase(selectedProductType)) {
            selectTabPosition(4);
        } else if ("flycam".equalsIgnoreCase(selectedProductType)) {
            selectTabPosition(5);
        } else if ("studio".equalsIgnoreCase(selectedProductType)) {
            selectTabPosition(6);
        } else if ("accessory".equalsIgnoreCase(selectedProductType)) {
            selectTabPosition(7);
        } else {
            selectTabPosition(0);
        }
    }

    private void selectTabPosition(int position) {
        TabLayout.Tab tab = binding.tabProductTypes.getTabAt(position);
        if (tab != null && !tab.isSelected()) {
            tab.select();
        }
    }

    private void loadProducts() {
        if (binding == null) return;
        final int requestSeq = ++loadRequestSeq;
        if (!binding.swipeRefresh.isRefreshing()) {
            binding.shimmerCatalog.setVisibility(View.VISIBLE);
            binding.rvCatalogProducts.setVisibility(View.GONE);
        }
        binding.layoutEmpty.setVisibility(View.GONE);

        String sanitizedSearch = FilterQueryBuilder.sanitizePostgRestSearch(searchKeyword);
        long minPriceVnd = Math.round(minPriceMillion) * 1_000_000L;
        long maxPriceVnd = Math.round(maxPriceMillion) * 1_000_000L;

        Map<String, String> params = FilterQueryBuilder.buildProductQuery(
                sanitizedSearch,
                selectedProductType,
                null,
                selectedBrandIds.isEmpty() ? null : selectedBrandIds,
                selectedSubType,
                minPriceVnd,
                maxPriceVnd,
                conditionMode,
                sortMode
        );

        productAdapter.setUsedDisplayMode(
                FilterQueryBuilder.CONDITION_USED_ONLY.equalsIgnoreCase(conditionMode));

        productRepository.getProducts(params, new ResultCallback<List<Product>>() {
            @Override
            public void onSuccess(List<Product> data) {
                if (!isAdded() || binding == null || requestSeq != loadRequestSeq) return;
                binding.swipeRefresh.setRefreshing(false);

                List<Product> result = data != null ? data : new ArrayList<>();
                productAdapter.submitList(result);
                binding.tvResultCount.setText(result.size() + " sản phẩm");
                if (result.isEmpty()) {
                    binding.shimmerCatalog.setVisibility(View.GONE);
                    binding.rvCatalogProducts.setVisibility(View.GONE);
                    MotionKit.crossFade(null, binding.layoutEmpty, 200L);
                } else {
                    binding.layoutEmpty.setVisibility(View.GONE);
                    MotionKit.crossFade(binding.shimmerCatalog, binding.rvCatalogProducts, 220L);
                    MotionKit.runStaggeredEntrance(binding.rvCatalogProducts);
                }
            }

            @Override
            public void onError(String errorMessage) {
                if (!isAdded() || binding == null || requestSeq != loadRequestSeq) return;
                binding.shimmerCatalog.setVisibility(View.GONE);
                binding.swipeRefresh.setRefreshing(false);
                Toast.makeText(requireContext(), errorMessage, Toast.LENGTH_SHORT).show();
            }
        });
    }
}
