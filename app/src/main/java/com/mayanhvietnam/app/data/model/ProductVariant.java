package com.mayanhvietnam.app.data.model;

import com.google.gson.annotations.SerializedName;
import java.io.Serializable;

public class ProductVariant implements Serializable {
    @SerializedName("id")
    private long id;

    @SerializedName("product_id")
    private long productId;

    @SerializedName("label")
    private String label;

    @SerializedName("color_hex")
    private String colorHex;

    @SerializedName("price_override")
    private long priceOverride;

    @SerializedName("stock_quantity")
    private int stockQuantity;

    @SerializedName("thumbnail_url")
    private String thumbnailUrl;

    @SerializedName("sort_order")
    private int sortOrder;

    public ProductVariant() {}

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }

    public long getProductId() { return productId; }
    public void setProductId(long productId) { this.productId = productId; }

    public String getLabel() { return label != null ? label : "Mặc định"; }
    public void setLabel(String label) { this.label = label; }

    public String getColorHex() { return colorHex != null ? colorHex : "#151414"; }
    public void setColorHex(String colorHex) { this.colorHex = colorHex; }

    public long getPriceOverride() { return priceOverride; }
    public void setPriceOverride(long priceOverride) { this.priceOverride = priceOverride; }

    public int getStockQuantity() { return stockQuantity; }
    public void setStockQuantity(int stockQuantity) { this.stockQuantity = stockQuantity; }

    public String getThumbnailUrl() { return thumbnailUrl != null ? thumbnailUrl : ""; }
    public void setThumbnailUrl(String thumbnailUrl) { this.thumbnailUrl = thumbnailUrl; }

    public int getSortOrder() { return sortOrder; }
    public void setSortOrder(int sortOrder) { this.sortOrder = sortOrder; }
}
