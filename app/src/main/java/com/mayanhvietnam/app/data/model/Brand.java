package com.mayanhvietnam.app.data.model;

import com.google.gson.annotations.SerializedName;
import java.io.Serializable;

public class Brand implements Serializable {
    @SerializedName("id")
    private long id;

    @SerializedName("name")
    private String name;

    @SerializedName("slug")
    private String slug;

    @SerializedName("logo_url")
    private String logoUrl;

    @SerializedName("country")
    private String country;

    @SerializedName("sort_order")
    private int sortOrder;

    public Brand() {}

    public Brand(long id, String name, String slug) {
        this.id = id;
        this.name = name;
        this.slug = slug;
    }

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }

    public String getName() { return name != null ? name : ""; }
    public void setName(String name) { this.name = name; }

    public String getSlug() { return slug != null ? slug : ""; }
    public void setSlug(String slug) { this.slug = slug; }

    public String getLogoUrl() { return logoUrl != null ? logoUrl : ""; }
    public void setLogoUrl(String logoUrl) { this.logoUrl = logoUrl; }

    public String getCountry() { return country != null ? country : ""; }
    public void setCountry(String country) { this.country = country; }

    public int getSortOrder() { return sortOrder; }
    public void setSortOrder(int sortOrder) { this.sortOrder = sortOrder; }

    @Override
    public String toString() {
        return getName();
    }
}
