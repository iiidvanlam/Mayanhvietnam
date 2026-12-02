package com.mayanhvietnam.app.ui.admin;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import com.bumptech.glide.Glide;
import com.mayanhvietnam.app.R;
import com.mayanhvietnam.app.data.local.SessionManager;
import com.mayanhvietnam.app.data.model.Brand;
import com.mayanhvietnam.app.data.model.Category;
import com.mayanhvietnam.app.data.model.Product;
import com.mayanhvietnam.app.data.remote.ResultCallback;
import com.mayanhvietnam.app.data.repository.OrderAdminRepository;
import com.mayanhvietnam.app.data.repository.ProductRepository;
import com.mayanhvietnam.app.databinding.ActivityAdminProductFormBinding;
import com.mayanhvietnam.app.ui.animation.MotionKit;
import com.mayanhvietnam.app.ui.common.EdgeToEdgeHelper;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class AdminProductFormActivity extends AppCompatActivity {

    private static final int MAX_IMAGE_DIMENSION_PX = 1600;
    private static final int MAX_STOCK_QUANTITY = 100_000;
    private static final int MAX_WARRANTY_MONTHS = 120;
    private static final String[] PRODUCT_TYPES = {
            "camera", "lens", "video_camera", "action_camera", "flycam", "studio", "accessory"
    };
    private static final String[] PRODUCT_TYPE_LABELS = {
            "Máy ảnh (camera)",
            "Ống kính (lens)",
            "Máy quay phim (video_camera)",
            "Action Camera (action_camera)",
            "Flycam / Drone (flycam)",
            "Thiết bị Studio & Gimbal (studio)",
            "Phụ kiện (accessory)"
    };

    private ActivityAdminProductFormBinding binding;
    private ProductRepository productRepository;
    private OrderAdminRepository orderAdminRepository;

    private final List<Category> categoryList = new ArrayList<>();
    private final List<Brand> brandList = new ArrayList<>();
    private final ExecutorService imageExecutor = Executors.newSingleThreadExecutor();
    private boolean categoriesLoaded = false;
    private boolean brandsLoaded = false;
    private Product editingProduct;

    private final ActivityResultLauncher<String> imagePickerLauncher =
            registerForActivityResult(new ActivityResultContracts.GetContent(), this::handlePickedImageUri);

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        MotionKit.applyActivitySlideEnter(this);
        if (!SessionManager.getInstance(this).isAdmin()) {
            Toast.makeText(this, "Không có quyền Admin.", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        binding = ActivityAdminProductFormBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        EdgeToEdgeHelper.enable(this, false, true);
        EdgeToEdgeHelper.applyHeaderInsets(binding.layoutToolbar);
        EdgeToEdgeHelper.applyScrollableAboveBottomBarInsets(binding.scrollForm);
        EdgeToEdgeHelper.applyBottomBarInsets(binding.layoutBottomActions);

        productRepository = new ProductRepository(this);
        orderAdminRepository = new OrderAdminRepository(this);

        if (getIntent() != null && getIntent().hasExtra(AdminProductListActivity.EXTRA_EDIT_PRODUCT)) {
            editingProduct = androidx.core.content.IntentCompat.getSerializableExtra(
                    getIntent(), AdminProductListActivity.EXTRA_EDIT_PRODUCT, Product.class);
        }

        ArrayAdapter<String> typeAdapter = new ArrayAdapter<>(
                this, android.R.layout.simple_spinner_dropdown_item, PRODUCT_TYPE_LABELS);
        binding.spinnerProductType.setAdapter(typeAdapter);

        MotionKit.attachSpringPress(binding.btnPickUploadImage, binding.btnSaveProduct);
        binding.btnBack.setOnClickListener(v -> MotionKit.finishWithSlide(this));
        binding.btnPickUploadImage.setOnClickListener(v -> imagePickerLauncher.launch("image/*"));
        binding.btnSaveProduct.setOnClickListener(v -> submitProductForm());

        if (editingProduct != null) {
            binding.tvFormTitle.setText(R.string.admin_edit_product);
            populateEditingFields(editingProduct);
        } else {
            binding.tvFormTitle.setText(R.string.admin_add_product);
        }

        loadCategoriesAndBrands();
    }

    @Override
    protected void onDestroy() {
        imageExecutor.shutdownNow();
        super.onDestroy();
    }

    private void populateEditingFields(Product p) {
        binding.etName.setText(p.getName());
        binding.etSku.setText(p.getSku());
        binding.etSubType.setText(p.getSubType());
        binding.etOfficialPrice.setText(String.valueOf(p.getOfficialPrice()));
        binding.etOriginalPrice.setText(String.valueOf(p.getOriginalPrice()));
        binding.etImportPrice.setText(String.valueOf(p.getImportPrice()));
        binding.etCashDiscount.setText(String.valueOf(p.getCashDiscount()));
        binding.etStockQuantity.setText(String.valueOf(p.getStockQuantity()));
        binding.etWarrantyMonths.setText(String.valueOf(p.getWarrantyMonths()));
        binding.cbFeatured.setChecked(p.isFeatured());
        binding.cbFlashSale.setChecked(p.isFlashSale());
        binding.etPromoBadge.setText(p.getPromoBadge());
        binding.etThumbnailUrl.setText(p.getThumbnailUrl());
        binding.etDescription.setText(p.getDescription());

        int typeIdx = Arrays.asList(PRODUCT_TYPES).indexOf(p.getProductType());
        if (typeIdx >= 0) {
            binding.spinnerProductType.setSelection(typeIdx);
        }

        if (!p.getHighlightSpecs().isEmpty()) {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < p.getHighlightSpecs().size(); i++) {
                if (i > 0) sb.append("\n");
                sb.append(p.getHighlightSpecs().get(i));
            }
            binding.etHighlightSpecs.setText(sb.toString());
        }

        if (!p.getPromoGifts().isEmpty()) {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < p.getPromoGifts().size(); i++) {
                if (i > 0) sb.append("\n");
                sb.append(p.getPromoGifts().get(i));
            }
            binding.etPromoGifts.setText(sb.toString());
        }

        if (!p.getThumbnailUrl().isEmpty()) {
            Glide.with(this)
                    .load(p.getThumbnailUrl())
                    .placeholder(R.drawable.ic_image_placeholder)
                    .into(binding.ivPreview);
        }
    }

    private void loadCategoriesAndBrands() {
        categoriesLoaded = false;
        brandsLoaded = false;
        productRepository.getCategories(new ResultCallback<List<Category>>() {
            @Override
            public void onSuccess(List<Category> data) {
                if (isFinishing() || isDestroyed() || binding == null) return;
                categoriesLoaded = true;
                categoryList.clear();
                if (data != null) categoryList.addAll(data);
                ArrayAdapter<Category> catAdapter = new ArrayAdapter<>(
                        AdminProductFormActivity.this,
                        android.R.layout.simple_spinner_dropdown_item,
                        categoryList
                );
                binding.spinnerCategory.setAdapter(catAdapter);
                if (editingProduct != null) {
                    for (int i = 0; i < categoryList.size(); i++) {
                        if (categoryList.get(i).getId() == editingProduct.getCategoryId()) {
                            binding.spinnerCategory.setSelection(i);
                            break;
                        }
                    }
                }
            }

            @Override
            public void onError(String errorMessage) {
                if (isFinishing() || isDestroyed()) return;
                Toast.makeText(AdminProductFormActivity.this,
                        "Không tải được danh mục: " + errorMessage, Toast.LENGTH_LONG).show();
            }
        });

        productRepository.getBrands(new ResultCallback<List<Brand>>() {
            @Override
            public void onSuccess(List<Brand> data) {
                if (isFinishing() || isDestroyed() || binding == null) return;
                brandsLoaded = true;
                brandList.clear();
                if (data != null) brandList.addAll(data);
                ArrayAdapter<Brand> brandAdapter = new ArrayAdapter<>(
                        AdminProductFormActivity.this,
                        android.R.layout.simple_spinner_dropdown_item,
                        brandList
                );
                binding.spinnerBrand.setAdapter(brandAdapter);
                if (editingProduct != null) {
                    for (int i = 0; i < brandList.size(); i++) {
                        if (brandList.get(i).getId() == editingProduct.getBrandId()) {
                            binding.spinnerBrand.setSelection(i);
                            break;
                        }
                    }
                }
            }

            @Override
            public void onError(String errorMessage) {
                if (isFinishing() || isDestroyed()) return;
                Toast.makeText(AdminProductFormActivity.this,
                        "Không tải được thương hiệu: " + errorMessage, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void handlePickedImageUri(@Nullable Uri uri) {
        if (uri == null || binding == null) return;
        binding.btnPickUploadImage.setEnabled(false);
        binding.btnPickUploadImage.setText("Đang xử lý ảnh…");

        imageExecutor.execute(() -> {
            try {
                byte[] imageBytes = decodeAndCompressImage(uri);
                if (imageBytes == null || imageBytes.length == 0) {
                    throw new IllegalStateException("Dữ liệu ảnh trống");
                }
                String fileName = "prod_" + System.currentTimeMillis() + ".jpg";
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed() || binding == null) return;
                    binding.btnPickUploadImage.setText("Đang tải ảnh lên…");
                    orderAdminRepository.uploadImageToStorage(fileName, imageBytes, "image/jpeg",
                            new ResultCallback<String>() {
                                @Override
                                public void onSuccess(String publicUrl) {
                                    if (isFinishing() || isDestroyed() || binding == null) return;
                                    binding.btnPickUploadImage.setEnabled(true);
                                    binding.btnPickUploadImage.setText("Chọn ảnh & Tải lên Storage");
                                    binding.etThumbnailUrl.setText(publicUrl);
                                    Glide.with(AdminProductFormActivity.this)
                                            .load(publicUrl)
                                            .placeholder(R.drawable.ic_image_placeholder)
                                            .into(binding.ivPreview);
                                    Toast.makeText(AdminProductFormActivity.this,
                                            "Đã tải ảnh lên Supabase Storage!", Toast.LENGTH_SHORT).show();
                                }

                                @Override
                                public void onError(String errorMessage) {
                                    if (isFinishing() || isDestroyed() || binding == null) return;
                                    binding.btnPickUploadImage.setEnabled(true);
                                    binding.btnPickUploadImage.setText("Chọn ảnh & Tải lên Storage");
                                    Toast.makeText(AdminProductFormActivity.this,
                                            errorMessage, Toast.LENGTH_LONG).show();
                                }
                            });
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed() || binding == null) return;
                    binding.btnPickUploadImage.setEnabled(true);
                    binding.btnPickUploadImage.setText("Chọn ảnh & Tải lên Storage");
                    Toast.makeText(AdminProductFormActivity.this,
                            "Không đọc được file ảnh: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
            }
        });
    }

    @Nullable
    private byte[] decodeAndCompressImage(Uri uri) throws Exception {
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        try (InputStream is = getContentResolver().openInputStream(uri)) {
            if (is == null) return null;
            BitmapFactory.decodeStream(is, null, bounds);
        }

        int sampleSize = 1;
        int maxSide = Math.max(bounds.outWidth, bounds.outHeight);
        while (maxSide / sampleSize > MAX_IMAGE_DIMENSION_PX * 2) {
            sampleSize *= 2;
        }

        BitmapFactory.Options decodeOpts = new BitmapFactory.Options();
        decodeOpts.inSampleSize = sampleSize;
        Bitmap decoded;
        try (InputStream is = getContentResolver().openInputStream(uri)) {
            if (is == null) return null;
            decoded = BitmapFactory.decodeStream(is, null, decodeOpts);
        }
        if (decoded == null) {
            return null;
        }

        Bitmap finalBitmap = decoded;
        int w = decoded.getWidth();
        int h = decoded.getHeight();
        if (w > MAX_IMAGE_DIMENSION_PX || h > MAX_IMAGE_DIMENSION_PX) {
            float scale = Math.min(
                    (float) MAX_IMAGE_DIMENSION_PX / (float) w,
                    (float) MAX_IMAGE_DIMENSION_PX / (float) h
            );
            int targetW = Math.max(1, Math.round(w * scale));
            int targetH = Math.max(1, Math.round(h * scale));
            finalBitmap = Bitmap.createScaledBitmap(decoded, targetW, targetH, true);
            if (finalBitmap != decoded) {
                decoded.recycle();
            }
        }

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try {
            finalBitmap.compress(Bitmap.CompressFormat.JPEG, 85, out);
            return out.toByteArray();
        } finally {
            finalBitmap.recycle();
        }
    }

    private void submitProductForm() {
        String name = binding.etName.getText().toString().trim();
        String sku = binding.etSku.getText().toString().trim().toUpperCase(Locale.US);

        if (name.isEmpty() || sku.isEmpty()) {
            Toast.makeText(this, "Vui lòng nhập Tên sản phẩm và Mã SKU.", Toast.LENGTH_SHORT).show();
            return;
        }

        if (!categoriesLoaded || !brandsLoaded || categoryList.isEmpty() || brandList.isEmpty()) {
            Toast.makeText(this,
                    "Đang tải danh mục/thương hiệu. Vui lòng chờ hoàn tất rồi lưu lại.",
                    Toast.LENGTH_LONG).show();
            loadCategoriesAndBrands();
            return;
        }

        Object selCat = binding.spinnerCategory.getSelectedItem();
        Object selBrand = binding.spinnerBrand.getSelectedItem();
        if (!(selCat instanceof Category) || !(selBrand instanceof Brand)) {
            Toast.makeText(this, "Vui lòng chọn Danh mục và Thương hiệu.", Toast.LENGTH_SHORT).show();
            return;
        }
        long categoryId = ((Category) selCat).getId();
        long brandId = ((Brand) selBrand).getId();

        String productType = PRODUCT_TYPES[Math.max(0, binding.spinnerProductType.getSelectedItemPosition())];
        String subType = binding.etSubType.getText().toString().trim();

        long officialPrice = parseLongSafe(binding.etOfficialPrice.getText().toString(), 0L);
        long originalPrice = parseLongSafe(binding.etOriginalPrice.getText().toString(), officialPrice);
        long importPrice = parseLongSafe(binding.etImportPrice.getText().toString(), 0L);
        long cashDiscount = parseLongSafe(binding.etCashDiscount.getText().toString(), 0L);
        long rawStock = parseLongSafe(binding.etStockQuantity.getText().toString(), 1L);
        long rawWarranty = parseLongSafe(binding.etWarrantyMonths.getText().toString(), 12L);
        int stockQuantity = (int) Math.max(0L, Math.min(MAX_STOCK_QUANTITY, rawStock));
        int warrantyMonths = (int) Math.max(0L, Math.min(MAX_WARRANTY_MONTHS, rawWarranty));

        String promoBadge = binding.etPromoBadge.getText().toString().trim().toUpperCase(Locale.US);
        String thumbnailUrl = binding.etThumbnailUrl.getText().toString().trim();
        String description = binding.etDescription.getText().toString().trim();

        List<String> highlightSpecs = splitLines(binding.etHighlightSpecs.getText().toString());
        List<String> promoGifts = splitLines(binding.etPromoGifts.getText().toString());

        LinkedHashSet<String> gallerySet = new LinkedHashSet<>();
        if (!thumbnailUrl.isEmpty()) {
            gallerySet.add(thumbnailUrl);
        }
        if (editingProduct != null) {
            for (String existingUrl : editingProduct.getGalleryUrls()) {
                if (existingUrl != null && !existingUrl.trim().isEmpty()) {
                    gallerySet.add(existingUrl.trim());
                }
            }
        }
        List<String> galleryUrls = new ArrayList<>(gallerySet);

        Map<String, Object> payload = new HashMap<>();
        payload.put("name", name);
        payload.put("sku", sku);
        if (editingProduct == null) {
            payload.put("slug", buildSlug(name) + "-" + (System.currentTimeMillis() % 10000));
        }
        payload.put("category_id", categoryId);
        payload.put("brand_id", brandId);
        payload.put("product_type", productType);
        payload.put("sub_type", subType);
        payload.put("official_price", officialPrice);
        payload.put("original_price", originalPrice);
        payload.put("import_price", importPrice);
        payload.put("cash_discount", cashDiscount);
        payload.put("stock_quantity", stockQuantity);
        payload.put("warranty_months", warrantyMonths);
        payload.put("is_featured", binding.cbFeatured.isChecked());
        payload.put("is_flash_sale", binding.cbFlashSale.isChecked());
        payload.put("promo_badge", promoBadge);
        payload.put("thumbnail_url", thumbnailUrl);
        payload.put("gallery_urls", galleryUrls);
        payload.put("highlight_specs", highlightSpecs);
        payload.put("promo_gifts", promoGifts);
        payload.put("description", description);
        payload.put("is_active", editingProduct == null || editingProduct.isActive());

        binding.btnSaveProduct.setEnabled(false);
        binding.btnSaveProduct.setText("Đang lưu…");

        Long existingId = editingProduct != null ? editingProduct.getId() : null;
        orderAdminRepository.saveProduct(existingId, payload, new ResultCallback<Product>() {
            @Override
            public void onSuccess(Product data) {
                if (isFinishing() || isDestroyed() || binding == null) return;
                Toast.makeText(AdminProductFormActivity.this,
                        editingProduct != null ? "Đã cập nhật sản phẩm!" : "Đã thêm sản phẩm mới!",
                        Toast.LENGTH_SHORT).show();
                finish();
            }

            @Override
            public void onError(String errorMessage) {
                if (isFinishing() || isDestroyed() || binding == null) return;
                binding.btnSaveProduct.setEnabled(true);
                binding.btnSaveProduct.setText("Lưu sản phẩm lên Supabase");
                Toast.makeText(AdminProductFormActivity.this, errorMessage, Toast.LENGTH_LONG).show();
            }
        });
    }

    private static long parseLongSafe(String raw, long defaultVal) {
        if (raw == null) return defaultVal;
        String digits = raw.replaceAll("[^0-9]", "");
        if (digits.isEmpty()) return defaultVal;
        try {
            return Long.parseLong(digits);
        } catch (NumberFormatException e) {
            return defaultVal;
        }
    }

    private static List<String> splitLines(String text) {
        List<String> list = new ArrayList<>();
        if (text == null || text.trim().isEmpty()) return list;
        for (String line : text.split("\\r?\\n")) {
            String trimmed = line.trim();
            if (!trimmed.isEmpty()) {
                list.add(trimmed);
            }
        }
        return list;
    }

    private static String buildSlug(String input) {
        String normalized = Normalizer.normalize(input, Normalizer.Form.NFD)
                .replaceAll("\\p{InCombiningDiacriticalMarks}+", "")
                .replace('đ', 'd').replace('Đ', 'D')
                .toLowerCase(Locale.US)
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("(^-|-$)", "");
        return normalized.isEmpty() ? "san-pham" : normalized;
    }
}
