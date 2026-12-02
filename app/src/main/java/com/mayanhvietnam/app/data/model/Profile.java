package com.mayanhvietnam.app.data.model;

import com.google.gson.annotations.SerializedName;
import java.io.Serializable;

public class Profile implements Serializable {
    @SerializedName("id")
    private String id;

    @SerializedName("email")
    private String email;

    @SerializedName("full_name")
    private String fullName;

    @SerializedName("phone")
    private String phone;

    @SerializedName("salutation")
    private String salutation = "Anh";

    @SerializedName("default_address")
    private String defaultAddress;

    @SerializedName("role")
    private String role = "customer";

    public Profile() {}

    public String getId() { return id != null ? id : ""; }
    public void setId(String id) { this.id = id; }

    public String getEmail() { return email != null ? email : ""; }
    public void setEmail(String email) { this.email = email; }

    public String getFullName() { return fullName != null ? fullName : ""; }
    public void setFullName(String fullName) { this.fullName = fullName; }

    public String getPhone() { return phone != null ? phone : ""; }
    public void setPhone(String phone) { this.phone = phone; }

    public String getSalutation() { return salutation != null ? salutation : "Anh"; }
    public void setSalutation(String salutation) { this.salutation = salutation; }

    public String getDefaultAddress() { return defaultAddress != null ? defaultAddress : ""; }
    public void setDefaultAddress(String defaultAddress) { this.defaultAddress = defaultAddress; }

    public String getRole() { return role != null ? role : "customer"; }
    public void setRole(String role) { this.role = role; }

    public boolean isAdmin() {
        return "admin".equalsIgnoreCase(getRole());
    }
}
