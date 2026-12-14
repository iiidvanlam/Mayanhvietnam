package com.mayanhvietnam.desktop;

import com.google.gson.annotations.SerializedName;

/** Biến thể sản phẩm: màu sắc hoặc gói Combo Kit (bảng MySQL product_variants). */
public final class ProductVariant {
    public long id;
    @SerializedName("product_id") public long productId;
    public String label = "Mặc định";
    @SerializedName("color_hex") public String colorHex = "#151414";
    @SerializedName("price_override") public long priceOverride;
    @SerializedName("stock_quantity") public int stockQuantity = 5;
    @SerializedName("thumbnail_url") public String thumbnailUrl = "";
    @SerializedName("sort_order") public int sortOrder;

    @Override
    public String toString() {
        return label;
    }
}
