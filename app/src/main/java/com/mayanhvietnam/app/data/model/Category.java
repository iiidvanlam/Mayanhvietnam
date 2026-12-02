package com.mayanhvietnam.app.data.model;

import com.google.gson.annotations.SerializedName;
import java.io.Serializable;

public class Category implements Serializable {
    @SerializedName("id")
    private long id;

    @SerializedName("parent_id")
    private Long parentId;

    @SerializedName("name")
    private String name;

    @SerializedName("slug")
    private String slug;

    @SerializedName("icon_name")
    private String iconName;

    @SerializedName("description")
    private String description;

    @SerializedName("sort_order")
    private int sortOrder;

    @SerializedName("image_url")
    private String imageUrl;

    public Category() {}

    public Category(long id, Long parentId, String name, String slug, String iconName) {
        this.id = id;
        this.parentId = parentId;
        this.name = name;
        this.slug = slug;
        this.iconName = iconName;
    }

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }

    public Long getParentId() { return parentId; }
    public void setParentId(Long parentId) { this.parentId = parentId; }

    public String getName() { return name != null ? name : ""; }
    public void setName(String name) { this.name = name; }

    public String getSlug() { return slug != null ? slug : ""; }
    public void setSlug(String slug) { this.slug = slug; }

    public String getIconName() { return iconName != null ? iconName : "camera"; }
    public void setIconName(String iconName) { this.iconName = iconName; }

    public String getDescription() { return description != null ? description : ""; }
    public void setDescription(String description) { this.description = description; }

    public int getSortOrder() { return sortOrder; }
    public void setSortOrder(int sortOrder) { this.sortOrder = sortOrder; }

    public String getImageUrl() { return imageUrl != null ? imageUrl : ""; }
    public void setImageUrl(String imageUrl) { this.imageUrl = imageUrl; }

    @Override
    public String toString() {
        return getName();
    }
}
