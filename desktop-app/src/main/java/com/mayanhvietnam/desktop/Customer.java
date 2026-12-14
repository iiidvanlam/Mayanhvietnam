package com.mayanhvietnam.desktop;

/** Tài khoản khách hàng, nhân viên và quản trị viên (bảng MySQL users). */
public final class Customer {
    public String id;
    public String email = "";
    public String fullName = "";
    public String phone = "";
    public String salutation = "Anh";
    public String defaultAddress = "";
    public String role = "customer";
    public String createdAt;

    // Số liệu tổng hợp từ bảng orders, chỉ dùng để hiển thị (không lưu vào database).
    public transient int orderCount;
    public transient long totalSpent;
    public transient java.util.List<Order> orders = new java.util.ArrayList<>();
}
