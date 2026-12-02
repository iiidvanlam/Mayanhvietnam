package com.mayanhvietnam.app.data.model;

import com.google.gson.annotations.SerializedName;
import java.io.Serializable;

public class Branch implements Serializable {
    @SerializedName("id")
    private long id;

    @SerializedName("name")
    private String name;

    @SerializedName("city")
    private String city;

    @SerializedName("address")
    private String address;

    @SerializedName("phone")
    private String phone;

    @SerializedName("zalo_phone")
    private String zaloPhone;

    @SerializedName("opening_hours")
    private String openingHours;

    @SerializedName("maps_url")
    private String mapsUrl;

    public Branch() {}

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }

    public String getName() { return name != null ? name : ""; }
    public void setName(String name) { this.name = name; }

    public String getCity() { return city != null ? city : ""; }
    public void setCity(String city) { this.city = city; }

    public String getAddress() { return address != null ? address : ""; }
    public void setAddress(String address) { this.address = address; }

    public String getPhone() {
        return (phone != null && !phone.trim().isEmpty()) ? phone.trim() : "0900000001";
    }
    public void setPhone(String phone) { this.phone = phone; }

    public String getZaloPhone() {
        return (zaloPhone != null && !zaloPhone.isEmpty()) ? zaloPhone : getPhone();
    }
    public void setZaloPhone(String zaloPhone) { this.zaloPhone = zaloPhone; }

    public String getOpeningHours() { return openingHours != null ? openingHours : "08:00 - 20:00"; }
    public void setOpeningHours(String openingHours) { this.openingHours = openingHours; }

    public String getMapsUrl() { return mapsUrl != null ? mapsUrl : ""; }
    public void setMapsUrl(String mapsUrl) { this.mapsUrl = mapsUrl; }

    @Override
    public String toString() {
        return getName();
    }
}
