package com.mayanhvietnam.desktop;

/** Thông tin phiên làm việc hiện tại: guest (khách vãng lai), customer, staff hoặc admin. */
public record UserSession(
        String userId,
        String email,
        String fullName,
        String phone,
        String salutation,
        String defaultAddress,
        String role) {

    public static UserSession guest() {
        return new UserSession(null, "", "Khách vãng lai", "", "Anh", "", "guest");
    }

    public boolean isAdmin() { return "admin".equals(role); }
    public boolean isStaff() { return "staff".equals(role); }
    public boolean isCustomer() { return "customer".equals(role); }
    public boolean isGuest() { return "guest".equals(role); }
    public boolean isShopper() { return isCustomer() || isGuest(); }
    public boolean isStaffOrAdmin() { return isAdmin() || isStaff(); }

    public String displayName() {
        if (isGuest()) return "Khách vãng lai";
        return fullName != null && !fullName.isBlank() ? fullName : email;
    }

    public UserSession withProfile(Customer profile) {
        return new UserSession(
                userId,
                email,
                profile.fullName,
                profile.phone,
                profile.salutation,
                profile.defaultAddress,
                role);
    }
}
