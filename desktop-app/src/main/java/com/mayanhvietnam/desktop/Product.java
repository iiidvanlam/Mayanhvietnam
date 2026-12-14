package com.mayanhvietnam.desktop;

import com.google.gson.annotations.SerializedName;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class Product {
    public long id;
    public String sku = "";
    public String name = "";
    public String slug = "";
    @SerializedName("category_id") public long categoryId;
    @SerializedName("brand_id") public long brandId;
    @SerializedName("product_type") public String productType = "camera";
    @SerializedName("sub_type") public String subType = "";
    @SerializedName("official_price") public long officialPrice;
    @SerializedName("original_price") public long originalPrice;
    @SerializedName("import_price") public long importPrice;
    @SerializedName("cash_discount") public long cashDiscount;
    @SerializedName("stock_quantity") public int stockQuantity;
    @SerializedName("warranty_months") public int warrantyMonths = 12;
    @SerializedName("is_featured") public boolean featured;
    @SerializedName("is_flash_sale") public boolean flashSale;
    @SerializedName("promo_badge") public String promoBadge = "";
    @SerializedName("promo_end_at") public String promoEndAt;
    @SerializedName("promo_gifts") public List<String> promoGifts = new ArrayList<>();
    @SerializedName("highlight_specs") public List<String> highlightSpecs = new ArrayList<>();
    @SerializedName("specs_json") public Map<String, String> specsJson = new LinkedHashMap<>();
    @SerializedName("in_the_box") public List<String> inTheBox = new ArrayList<>();
    @SerializedName("used_count") public int usedCount;
    @SerializedName("min_used_price") public long minUsedPrice;
    public String description = "";
    @SerializedName("thumbnail_url") public String thumbnailUrl = "";
    @SerializedName("gallery_urls") public List<String> galleryUrls = new ArrayList<>();
    @SerializedName("video_review_url") public String videoReviewUrl = "";
    @SerializedName("is_active") public boolean active = true;
    public Brand brand;
    public Category category;

    public String brandName() { return brand == null ? "" : brand.name(); }
    public String categoryName() { return category == null ? "" : category.name(); }
    public long effectivePrice() { return Math.max(officialPrice - cashDiscount, 0); }
    public long effectiveImportPrice() { return importPrice > 0 ? Math.max(importPrice - cashDiscount, 0) : 0; }
    public boolean hasImportPrice() { return importPrice > 0 && importPrice != officialPrice; }

    public List<String> allImages() {
        Set<String> urls = new LinkedHashSet<>();
        if (thumbnailUrl != null && !thumbnailUrl.isBlank()) urls.add(thumbnailUrl.trim());
        if (galleryUrls != null) {
            for (String u : galleryUrls) {
                if (u != null && !u.isBlank()) urls.add(u.trim());
            }
        }
        return new ArrayList<>(urls);
    }
}
