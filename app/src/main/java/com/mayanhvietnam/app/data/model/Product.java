package com.mayanhvietnam.app.data.model;

import com.google.gson.annotations.SerializedName;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class Product implements Serializable {
    @SerializedName("id")
    private Long id;

    @SerializedName("sku")
    private String sku;

    @SerializedName("name")
    private String name;

    @SerializedName("slug")
    private String slug;

    @SerializedName("category_id")
    private long categoryId;

    @SerializedName("brand_id")
    private long brandId;

    @SerializedName("product_type")
    private String productType; // 'camera', 'lens', 'accessory'

    @SerializedName("sub_type")
    private String subType;

    @SerializedName("official_price")
    private long officialPrice;

    @SerializedName("original_price")
    private long originalPrice;

    @SerializedName("import_price")
    private long importPrice;

    @SerializedName("cash_discount")
    private long cashDiscount;

    @SerializedName("stock_quantity")
    private int stockQuantity;

    @SerializedName("warranty_months")
    private int warrantyMonths = 12;

    @SerializedName("is_featured")
    private boolean isFeatured;

    @SerializedName("is_flash_sale")
    private boolean isFlashSale;

    @SerializedName("promo_badge")
    private String promoBadge; // 'HOT', 'QUÀ', ''

    @SerializedName("promo_end_at")
    private String promoEndAt;

    @SerializedName("promo_gifts")
    private List<String> promoGifts;

    @SerializedName("highlight_specs")
    private List<String> highlightSpecs;

    @SerializedName("specs_json")
    private Map<String, String> specsJson;

    @SerializedName("in_the_box")
    private List<String> inTheBox;

    @SerializedName("description")
    private String description;

    @SerializedName("thumbnail_url")
    private String thumbnailUrl;

    @SerializedName("gallery_urls")
    private List<String> galleryUrls;

    @SerializedName("used_count")
    private int usedCount;

    @SerializedName("min_used_price")
    private long minUsedPrice;

    @SerializedName("source_url")
    private String sourceUrl;

    @SerializedName("video_review_url")
    private String videoReviewUrl;

    @SerializedName("is_active")
    private Boolean isActive = true;

    @SerializedName("brands")
    private Brand brand;

    @SerializedName("categories")
    private Category category;

    public Product() {}

    public long getId() { return id != null ? id : 0L; }
    public void setId(Long id) { this.id = id; }

    public String getSku() { return sku != null ? sku : ""; }
    public void setSku(String sku) { this.sku = sku; }

    public String getName() { return name != null ? name : ""; }
    public void setName(String name) { this.name = name; }

    public String getSlug() { return slug != null ? slug : ""; }
    public void setSlug(String slug) { this.slug = slug; }

    public long getCategoryId() { return categoryId; }
    public void setCategoryId(long categoryId) { this.categoryId = categoryId; }

    public long getBrandId() { return brandId; }
    public void setBrandId(long brandId) { this.brandId = brandId; }

    public String getProductType() { return productType != null ? productType : "camera"; }
    public void setProductType(String productType) { this.productType = productType; }

    public String getSubType() { return subType != null ? subType : ""; }
    public void setSubType(String subType) { this.subType = subType; }

    public long getOfficialPrice() { return officialPrice; }
    public void setOfficialPrice(long officialPrice) { this.officialPrice = officialPrice; }

    public long getOriginalPrice() { return originalPrice; }
    public void setOriginalPrice(long originalPrice) { this.originalPrice = originalPrice; }

    public long getImportPrice() { return importPrice; }
    public void setImportPrice(long importPrice) { this.importPrice = importPrice; }

    public long getCashDiscount() { return cashDiscount; }
    public void setCashDiscount(long cashDiscount) { this.cashDiscount = cashDiscount; }

    public long getFinalOfficialPrice() {
        return Math.max(0L, officialPrice - Math.max(0L, cashDiscount));
    }

    public long getFinalImportPrice() {
        if (importPrice <= 0L) return 0L;
        return Math.max(0L, importPrice - Math.max(0L, cashDiscount));
    }

    public int getStockQuantity() { return stockQuantity; }
    public void setStockQuantity(int stockQuantity) { this.stockQuantity = stockQuantity; }

    public int getWarrantyMonths() { return warrantyMonths; }
    public void setWarrantyMonths(int warrantyMonths) { this.warrantyMonths = warrantyMonths; }

    public boolean isFeatured() { return isFeatured; }
    public void setFeatured(boolean featured) { isFeatured = featured; }

    public boolean isFlashSale() { return isFlashSale; }
    public void setFlashSale(boolean flashSale) { isFlashSale = flashSale; }

    public String getPromoBadge() { return promoBadge != null ? promoBadge : ""; }
    public void setPromoBadge(String promoBadge) { this.promoBadge = promoBadge; }

    public String getPromoEndAt() { return promoEndAt; }
    public void setPromoEndAt(String promoEndAt) { this.promoEndAt = promoEndAt; }

    public List<String> getPromoGifts() {
        return promoGifts != null ? promoGifts : new ArrayList<>();
    }
    public void setPromoGifts(List<String> promoGifts) { this.promoGifts = promoGifts; }

    public String getFirstGiftSummary() {
        List<String> gifts = getPromoGifts();
        if (gifts.isEmpty()) return "";
        if (gifts.size() == 1) return gifts.get(0);
        return gifts.get(0) + " (+ " + (gifts.size() - 1) + " quà khác)";
    }

    public List<String> getHighlightSpecs() {
        return highlightSpecs != null ? highlightSpecs : new ArrayList<>();
    }
    public void setHighlightSpecs(List<String> highlightSpecs) { this.highlightSpecs = highlightSpecs; }

    public Map<String, String> getSpecsJson() {
        return specsJson != null ? specsJson : new LinkedHashMap<>();
    }
    public void setSpecsJson(Map<String, String> specsJson) { this.specsJson = specsJson; }

    public List<String> getInTheBox() {
        return inTheBox != null ? inTheBox : new ArrayList<>();
    }
    public void setInTheBox(List<String> inTheBox) { this.inTheBox = inTheBox; }

    public String getDescription() { return description != null ? description : ""; }
    public void setDescription(String description) { this.description = description; }

    public String getThumbnailUrl() { return thumbnailUrl != null ? thumbnailUrl : ""; }
    public void setThumbnailUrl(String thumbnailUrl) { this.thumbnailUrl = thumbnailUrl; }

    public List<String> getGalleryUrls() {
        if (galleryUrls != null && !galleryUrls.isEmpty()) {
            return galleryUrls;
        }
        List<String> fallback = new ArrayList<>();
        if (thumbnailUrl != null && !thumbnailUrl.isEmpty()) {
            fallback.add(thumbnailUrl);
        }
        return fallback;
    }
    public void setGalleryUrls(List<String> galleryUrls) { this.galleryUrls = galleryUrls; }

    public int getUsedCount() { return usedCount; }
    public void setUsedCount(int usedCount) { this.usedCount = usedCount; }

    public long getMinUsedPrice() { return minUsedPrice; }
    public void setMinUsedPrice(long minUsedPrice) { this.minUsedPrice = minUsedPrice; }

    public String getSourceUrl() { return sourceUrl != null ? sourceUrl : ""; }
    public void setSourceUrl(String sourceUrl) { this.sourceUrl = sourceUrl; }

    public String getVideoReviewUrl() { return videoReviewUrl != null ? videoReviewUrl : ""; }
    public void setVideoReviewUrl(String videoReviewUrl) { this.videoReviewUrl = videoReviewUrl; }

    public boolean isActive() { return isActive == null || isActive; }
    public void setActive(Boolean active) { isActive = active; }

    public Brand getBrand() { return brand; }
    public void setBrand(Brand brand) { this.brand = brand; }

    public Category getCategory() { return category; }
    public void setCategory(Category category) { this.category = category; }

    public String getBrandName() {
        return brand != null ? brand.getName() : "";
    }
}
