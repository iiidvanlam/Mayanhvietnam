package com.mayanhvietnam.desktop;

/** Chi nhánh cửa hàng (bảng MySQL branches). */
public final class Branch {
    public long id;
    public String name = "";
    public String city = "";
    public String address = "";
    public String phone = "";
    public String zaloPhone = "";
    public String openingHours = "08:00 - 20:00 (Thứ 2 - Chủ Nhật)";
    public String mapsUrl = "";
    public int sortOrder;
    public boolean isActive = true;
}
